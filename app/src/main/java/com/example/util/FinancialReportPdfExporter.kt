package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.graphics.toColorInt
import com.example.data.model.ExpenseEntry
import com.example.data.model.FlatStatus
import com.example.notifications.RentDueCalculator
import com.example.ui.RentLedgerDashboardData
import com.example.ui.components.formatInr
import com.example.ui.screens.FinancialOverviewAggregator
import com.example.ui.screens.FinancialOverviewPeriod
import com.example.ui.screens.FinancialOverviewSnapshot
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

object FinancialReportPdfExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_H * 2f)
    private const val FOOTER_LIMIT_Y = PAGE_HEIGHT - 56f

    private val COLOR_PRIMARY_DARK = "#004231".toColorInt()
    private const val COLOR_PRIMARY_HEX = "#005F47"
    private val COLOR_PRIMARY = COLOR_PRIMARY_HEX.toColorInt()
    private val COLOR_MINT_BG = "#EAFAF4".toColorInt()
    private val COLOR_CARD_BG = "#F7F9FB".toColorInt()
    private val COLOR_SURFACE_BORDER = "#D6E3DC".toColorInt()
    private val COLOR_TEXT_DARK = "#0B1C30".toColorInt()
    private val COLOR_TEXT_MUTED = "#4A5954".toColorInt()
    private val COLOR_WHITE = Color.WHITE
    private val COLOR_WHITE_MUTED = "#D4EDE4".toColorInt()
    private val COLOR_ERROR = "#BA1A1A".toColorInt()
    private val COLOR_ERROR_BG = "#FDEDED".toColorInt()

    fun suggestedFileName(
        propertyName: String,
        period: FinancialOverviewPeriod,
        cycleMonth: String
    ): String {
        val safeProp = propertyName
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "Property" }
        val safePeriod = period.label
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
        val safeCycle = cycleMonth
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "Report" }
        return "Owner_Financial_Summary_${safeProp}_${safePeriod}_${safeCycle}.pdf"
    }

    fun generateCachedPdfFile(
        context: Context,
        data: RentLedgerDashboardData,
        snapshot: FinancialOverviewSnapshot,
        period: FinancialOverviewPeriod,
        ownerName: String? = null,
        ownerEmail: String? = null,
        generatedAtMillis: Long = System.currentTimeMillis()
    ): File? {
        return try {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val fileName = suggestedFileName(
                propertyName = data.activeProperty.name,
                period = period,
                cycleMonth = data.activeProperty.cycleMonth
            )
            val file = File(exportsDir, fileName)
            val ok = FileOutputStream(file).use { out ->
                writePdfToStream(
                    outputStream = out,
                    data = data,
                    snapshot = snapshot,
                    period = period,
                    ownerName = ownerName,
                    ownerEmail = ownerEmail,
                    generatedAtMillis = generatedAtMillis
                )
            }
            if (ok && file.exists() && file.length() > 0L) file else null
        } catch (_: Exception) {
            null
        }
    }

    fun savePdfToUri(
        context: Context,
        targetUri: Uri,
        data: RentLedgerDashboardData,
        snapshot: FinancialOverviewSnapshot,
        period: FinancialOverviewPeriod,
        ownerName: String? = null,
        ownerEmail: String? = null,
        generatedAtMillis: Long = System.currentTimeMillis()
    ): Boolean {
        return try {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                writePdfToStream(
                    outputStream = out,
                    data = data,
                    snapshot = snapshot,
                    period = period,
                    ownerName = ownerName,
                    ownerEmail = ownerEmail,
                    generatedAtMillis = generatedAtMillis
                )
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    fun sharePdfReport(
        context: Context,
        data: RentLedgerDashboardData,
        snapshot: FinancialOverviewSnapshot,
        period: FinancialOverviewPeriod,
        ownerName: String? = null,
        ownerEmail: String? = null
    ): Boolean {
        val file = generateCachedPdfFile(
            context = context,
            data = data,
            snapshot = snapshot,
            period = period,
            ownerName = ownerName,
            ownerEmail = ownerEmail
        ) ?: return false

        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "${data.activeProperty.name} - Owner Financial Summary (${period.label})"
                )
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Attached is the Owner Financial Summary PDF report for ${data.activeProperty.name} (${period.label} window, active cycle ${data.activeProperty.cycleMonth}).\n" +
                        "Rental Income: ${formatInr(snapshot.totalIncome)} | Expenses: ${formatInr(snapshot.totalExpenses)} | Net Operating Income: ${formatInr(snapshot.netCashFlow)}"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Owner Financial Report (PDF)"))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openPdfPreview(
        context: Context,
        data: RentLedgerDashboardData,
        snapshot: FinancialOverviewSnapshot,
        period: FinancialOverviewPeriod,
        ownerName: String? = null,
        ownerEmail: String? = null
    ): Boolean {
        val file = generateCachedPdfFile(
            context = context,
            data = data,
            snapshot = snapshot,
            period = period,
            ownerName = ownerName,
            ownerEmail = ownerEmail
        ) ?: return false

        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(viewIntent, "Open Financial Summary PDF"))
            true
        } catch (_: Exception) {
            sharePdfReport(context, data, snapshot, period, ownerName, ownerEmail)
        }
    }

    fun writePdfToStream(
        outputStream: OutputStream,
        data: RentLedgerDashboardData,
        snapshot: FinancialOverviewSnapshot,
        period: FinancialOverviewPeriod,
        ownerName: String? = null,
        ownerEmail: String? = null,
        generatedAtMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (writeWithAndroidPdfDocument(
                outputStream = outputStream,
                data = data,
                snapshot = snapshot,
                period = period,
                ownerName = ownerName,
                ownerEmail = ownerEmail,
                generatedAtMillis = generatedAtMillis
            )
        ) {
            return true
        }
        return writeFallbackPdf14(
            outputStream = outputStream,
            data = data,
            snapshot = snapshot,
            period = period,
            ownerName = ownerName,
            ownerEmail = ownerEmail,
            generatedAtMillis = generatedAtMillis
        )
    }

    private fun writeWithAndroidPdfDocument(
        outputStream: OutputStream,
        data: RentLedgerDashboardData,
        snapshot: FinancialOverviewSnapshot,
        period: FinancialOverviewPeriod,
        ownerName: String?,
        ownerEmail: String?,
        generatedAtMillis: Long
    ): Boolean {
        var pdf: PdfDocument? = null
        return try {
            pdf = PdfDocument()
            val renderer = PdfPageWriter(pdf)
            renderReport(
                writer = renderer,
                data = data,
                snapshot = snapshot,
                period = period,
                ownerName = ownerName,
                ownerEmail = ownerEmail,
                generatedAtMillis = generatedAtMillis
            )
            renderer.finishCurrentPage()
            pdf.writeTo(outputStream)
            true
        } catch (_: Throwable) {
            false
        } finally {
            try {
                pdf?.close()
            } catch (_: Throwable) {
            }
        }
    }

    private fun writeFallbackPdf14(
        outputStream: OutputStream,
        data: RentLedgerDashboardData,
        snapshot: FinancialOverviewSnapshot,
        period: FinancialOverviewPeriod,
        ownerName: String?,
        ownerEmail: String?,
        generatedAtMillis: Long
    ): Boolean {
        return try {
            val generatedDateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
                .format(Date(generatedAtMillis))
            val ownerLine = listOfNotNull(
                ownerName?.takeIf { it.isNotBlank() },
                ownerEmail?.takeIf { it.isNotBlank() }
            ).joinToString(" | ").ifBlank { "Property Owner" }
            val occupiedDeposits = data.flats
                .filter { it.flatStatusEnum != FlatStatus.VACANT }
                .sumOf { it.depositHeld }

            val lines = buildList {
                add("RENTLEDGER - OWNER FINANCIAL SUMMARY")
                add("Property: ${data.activeProperty.name} (${data.activeProperty.address})")
                add("Owner: $ownerLine | Scope: ${period.label} | Active Cycle: ${data.activeProperty.cycleMonth}")
                add("Generated: $generatedDateStr")
                add("----------------------------------------------------------------------")
                add("EXECUTIVE SUMMARY")
                add("Net Operating Income: INR ${snapshot.netCashFlow} (${snapshot.marginPercent}% margin)")
                add("Total Rental Income:  INR ${snapshot.totalIncome}")
                add("Total Expenses:       INR ${snapshot.totalExpenses}")
                add("Portfolio Standing:   ${data.occupiedCount} Occ / ${data.vacantCount} Vac | Pending INR ${data.pendingRentTotal} | Deposits INR $occupiedDeposits")
                add("----------------------------------------------------------------------")
                add("MONTH-BY-MONTH STATEMENT")
                snapshot.points.forEach { pt ->
                    add("${pt.monthLabel.padEnd(10)} | In: INR ${pt.rentalIncome} | Out: INR ${pt.propertyExpenses} | Net: INR ${pt.netCashFlow}")
                }
                add("----------------------------------------------------------------------")
                add("EXPENSE CATEGORY BREAKDOWN")
                if (snapshot.totalExpenses == 0L) {
                    add("No property expenses logged in this timeframe.")
                } else {
                    snapshot.categoryBreakdown.forEach { cat ->
                        add("${cat.category.label.padEnd(14)} | INR ${cat.totalAmount} (${cat.sharePercent}%)")
                    }
                }
                add("----------------------------------------------------------------------")
                add("UNIT & RENT STANDING")
                if (data.flats.isEmpty()) {
                    add("No units configured for this property yet.")
                } else {
                    data.flats.forEach { flat ->
                        add("Unit ${flat.flatNumber} | ${flat.tenantName.ifBlank { "Vacant" }} | Rent INR ${flat.monthlyRent} | Pending INR ${flat.pendingAmount} | ${flat.flatStatusEnum.label}")
                    }
                }
            }

            val linesPerPage = 46
            val pageChunks = lines.chunked(linesPerPage).ifEmpty { listOf(listOf("Empty Report")) }

            // Build valid PDF 1.4 byte stream with Helvetica font
            val objects = mutableListOf<String>()
            val pageObjectNumbers = mutableListOf<Int>()
            val fontObjectNumber = 3
            var nextObjNum = 4

            val pagePairs = pageChunks.map { chunk ->
                val contentObjNum = nextObjNum++
                val pageObjNum = nextObjNum++
                pageObjectNumbers.add(pageObjNum)
                Triple(chunk, contentObjNum, pageObjNum)
            }

            objects.add("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
            val kidsRefs = pageObjectNumbers.joinToString(" ") { "$it 0 R" }
            objects.add("2 0 obj\n<< /Type /Pages /Kids [ $kidsRefs ] /Count ${pageObjectNumbers.size} >>\nendobj\n")
            objects.add("3 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n")

            pagePairs.forEach { (chunk, contentObjNum, pageObjNum) ->
                val streamContent = buildString {
                    append("BT\n/F1 10 Tf\n36 800 Td\n15 TL\n")
                    chunk.forEachIndexed { idx, line ->
                        val safe = escapePdfText(line)
                        if (idx == 0) append("($safe) Tj\n")
                        else append("T* ($safe) Tj\n")
                    }
                    append("ET\n")
                }
                val streamBytes = streamContent.toByteArray(Charsets.US_ASCII)
                objects.add(
                    "$contentObjNum 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n$streamContent\nendstream\nendobj\n"
                )
                objects.add(
                    "$pageObjNum 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 $fontObjectNumber 0 R >> >> /Contents $contentObjNum 0 R >>\nendobj\n"
                )
            }

            val pdfOut = StringBuilder("%PDF-1.4\n")
            val offsets = mutableListOf(0)
            objects.forEach { objStr ->
                offsets.add(pdfOut.length)
                pdfOut.append(objStr)
            }
            val xrefStart = pdfOut.length
            pdfOut.append("xref\n0 ${offsets.size}\n0000000000 65535 f \n")
            for (i in 1 until offsets.size) {
                pdfOut.append(String.format(Locale.ENGLISH, "%010d 00000 n \n", offsets[i]))
            }
            pdfOut.append("trailer\n<< /Size ${offsets.size} /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
            outputStream.write(pdfOut.toString().toByteArray(Charsets.US_ASCII))
            outputStream.flush()
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun escapePdfText(input: String): String = buildString {
        input.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '(' -> append("\\(")
                ')' -> append("\\)")
                '\u20B9' -> append("INR ")
                in '\u0020'..'\u007E' -> append(ch)
                else -> append(' ')
            }
        }
    }

    private fun renderReport(
        writer: PdfPageWriter,
        data: RentLedgerDashboardData,
        snapshot: FinancialOverviewSnapshot,
        period: FinancialOverviewPeriod,
        ownerName: String?,
        ownerEmail: String?,
        generatedAtMillis: Long
    ) {
        val generatedDateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
            .format(Date(generatedAtMillis))
        val scopeLabel = when (period) {
            FinancialOverviewPeriod.CURRENT_MONTH -> "Active Cycle (${data.activeProperty.cycleMonth})"
            FinancialOverviewPeriod.THREE_MONTHS -> "Last 3 Months"
            FinancialOverviewPeriod.SIX_MONTHS -> "Last 6 Months"
            FinancialOverviewPeriod.ALL_MONTHS -> "All Recorded Cycles"
        }
        val ownerLine = listOfNotNull(
            ownerName?.takeIf { it.isNotBlank() },
            ownerEmail?.takeIf { it.isNotBlank() }
        ).joinToString(" • ").ifBlank { "Property Owner" }

        // 1. Top Emerald Branding Banner
        writer.drawHeaderBanner(
            propertyName = data.activeProperty.name,
            propertyAddress = data.activeProperty.address,
            ownerLine = ownerLine,
            scopeLabel = scopeLabel,
            activeCycle = data.activeProperty.cycleMonth,
            generatedAt = generatedDateStr
        )

        // 2. Executive Financial Summary KPI Row
        val occupiedDeposits = data.flats
            .filter { it.flatStatusEnum != FlatStatus.VACANT }
            .sumOf { it.depositHeld }
        writer.drawSectionTitle("Executive Financial Summary ($scopeLabel)")
        writer.drawKpiGrid(
            netCashFlow = snapshot.netCashFlow,
            marginPercent = snapshot.marginPercent,
            totalIncome = snapshot.totalIncome,
            totalExpenses = snapshot.totalExpenses,
            paidFlatsCount = data.paidFlatsCount,
            occupiedCount = data.occupiedCount,
            vacantCount = data.vacantCount,
            pendingRentTotal = data.pendingRentTotal,
            depositsHeld = occupiedDeposits
        )

        // 3. Visual Monthly Cash-Flow Bar Chart
        writer.ensureSpace(152f)
        writer.drawSectionTitle("Monthly Rental Income vs Property Expenses")
        writer.drawMonthlyBarChart(snapshot)

        // 4. Month-by-Month Statement Table
        writer.ensureSpace(90f)
        writer.drawSectionTitle("Month-by-Month Statement")
        writer.drawMonthlyTableHeader()
        snapshot.points.forEachIndexed { idx, pt ->
            writer.ensureSpace(22f) {
                writer.drawMonthlyTableHeader()
            }
            writer.drawMonthlyTableRow(
                monthLabel = pt.monthLabel,
                income = pt.rentalIncome,
                expenses = pt.propertyExpenses,
                net = pt.netCashFlow,
                ratioPct = pt.expenseRatioPercent,
                shaded = idx % 2 == 1
            )
        }
        val totalExpenseRatio = if (snapshot.totalIncome > 0L) {
            ((snapshot.totalExpenses * 100L) / snapshot.totalIncome).toInt()
        } else 0
        writer.drawMonthlyTableTotalsRow(
            income = snapshot.totalIncome,
            expenses = snapshot.totalExpenses,
            net = snapshot.netCashFlow,
            ratioPct = totalExpenseRatio
        )

        // 5. Expense Category Breakdown
        writer.ensureSpace(120f)
        writer.drawSectionTitle("Expense Category Breakdown ($scopeLabel)")
        writer.drawCategoryBreakdown(snapshot)

        // 6. Unit & Rent Standing (Owner Records)
        writer.ensureSpace(80f)
        writer.drawSectionTitle("Unit & Rent Standing (${data.activeProperty.cycleMonth})")
        if (data.flats.isEmpty()) {
            writer.drawMutedNote("No units configured for this property yet.")
        } else {
            writer.drawFlatsTableHeader()
            data.flats.forEachIndexed { idx, flat ->
                writer.ensureSpace(22f) {
                    writer.drawFlatsTableHeader()
                }
                val dueDay = RentDueCalculator.parseRentDueDay(flat.nextDueLabel)
                val dueStr = if (flat.flatStatusEnum == FlatStatus.VACANT) "-" else "${RentDueCalculator.formatDayOrdinal(dueDay)}/mo"
                writer.drawFlatsTableRow(
                    unit = flat.flatNumber,
                    tenant = flat.tenantName.ifBlank { "Vacant" },
                    dueDay = dueStr,
                    rent = flat.monthlyRent,
                    pending = flat.pendingAmount,
                    deposit = flat.depositHeld,
                    status = flat.flatStatusEnum.label,
                    shaded = idx % 2 == 1
                )
            }
        }

        // 7. Scoped Expense Ledger Highlights
        val includedMonths = snapshot.points.map { it.monthLabel }.toSet()
        val scopedExpenses: List<ExpenseEntry> = data.allPropertyExpenses
            .filter { exp ->
                val cycle = exp.cycleMonth.ifBlank { data.activeProperty.cycleMonth }
                cycle in includedMonths
            }
            .sortedByDescending { it.sortOrderMillis }
            .take(30)

        writer.ensureSpace(75f)
        writer.drawSectionTitle("Recorded Property Expenses (${scopedExpenses.size} entries)")
        if (scopedExpenses.isEmpty()) {
            writer.drawMutedNote("No expenses recorded in this reporting window.")
        } else {
            writer.drawExpenseTableHeader()
            scopedExpenses.forEachIndexed { idx, exp ->
                writer.ensureSpace(22f) {
                    writer.drawExpenseTableHeader()
                }
                writer.drawExpenseTableRow(
                    dateOrCycle = exp.dateLabel.ifBlank { exp.cycleMonth },
                    category = exp.categoryEnum.label,
                    description = if (exp.vendorName.isNotBlank()) "${exp.title} (${exp.vendorName})" else exp.title,
                    mode = exp.paymentMode,
                    amount = exp.amount,
                    shaded = idx % 2 == 1
                )
            }
        }
    }

    private class PdfPageWriter(private val pdf: PdfDocument) {
        private var pageNumber = 1
        private var page: PdfDocument.Page = pdf.startPage(
            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        )
        private var canvas: Canvas = page.canvas
        private var y: Float = 32f

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = COLOR_SURFACE_BORDER
        }
        private val bannerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WHITE
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val bannerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WHITE_MUTED
            textSize = 9.5f
        }
        private val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_PRIMARY_DARK
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val labelBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val labelRightBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 9f
        }
        private val bodyRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 9f
            textAlign = Paint.Align.RIGHT
        }
        private val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 8.5f
        }
        private val kpiValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        fun ensureSpace(neededHeight: Float, onNewPage: (() -> Unit)? = null) {
            if (y + neededHeight > FOOTER_LIMIT_Y) {
                startNewPage()
                onNewPage?.invoke()
            }
        }

        private fun startNewPage() {
            drawPageFooter()
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            canvas = page.canvas
            y = 38f
        }

        fun finishCurrentPage() {
            drawPageFooter()
            pdf.finishPage(page)
        }

        private fun drawPageFooter() {
            val footerLineY = PAGE_HEIGHT - 40f
            canvas.drawLine(MARGIN_H, footerLineY, PAGE_WIDTH - MARGIN_H, footerLineY, strokePaint)
            canvas.drawText(
                "RentLedger Owner Records • Financial Summary Statement",
                MARGIN_H,
                PAGE_HEIGHT - 24f,
                mutedPaint
            )
            val rightFooter = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("Page $pageNumber", PAGE_WIDTH - MARGIN_H, PAGE_HEIGHT - 24f, rightFooter)
        }

        fun drawHeaderBanner(
            propertyName: String,
            propertyAddress: String,
            ownerLine: String,
            scopeLabel: String,
            activeCycle: String,
            generatedAt: String
        ) {
            val rect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 74f)
            fillPaint.color = COLOR_PRIMARY_DARK
            canvas.drawRoundRect(rect, 10f, 10f, fillPaint)

            canvas.drawText("RENTLEDGER • OWNER FINANCIAL SUMMARY", MARGIN_H + 14f, y + 22f, bannerTitlePaint)
            canvas.drawText(
                "${propertyName.take(38)}  •  ${propertyAddress.take(44)}",
                MARGIN_H + 14f,
                y + 39f,
                bannerSubPaint
            )
            canvas.drawText(
                "Owner: ${ownerLine.take(44)}   |   Scope: $scopeLabel ($activeCycle)",
                MARGIN_H + 14f,
                y + 54f,
                bannerSubPaint
            )
            val rightMeta = Paint(bannerSubPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("Generated $generatedAt", PAGE_WIDTH - MARGIN_H - 14f, y + 22f, rightMeta)
            y += 90f
        }

        fun drawSectionTitle(title: String) {
            canvas.drawText(title, MARGIN_H, y, sectionPaint)
            y += 6f
            canvas.drawLine(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y, strokePaint)
            y += 12f
        }

        fun drawKpiGrid(
            netCashFlow: Long,
            marginPercent: Int,
            totalIncome: Long,
            totalExpenses: Long,
            paidFlatsCount: Int,
            occupiedCount: Int,
            vacantCount: Int,
            pendingRentTotal: Long,
            depositsHeld: Long
        ) {
            val gap = 8f
            val cardW = (CONTENT_WIDTH - gap * 3f) / 4f
            val cardH = 58f
            val top = y

            drawKpiCard(
                left = MARGIN_H,
                top = top,
                width = cardW,
                height = cardH,
                bgColor = if (netCashFlow >= 0L) COLOR_MINT_BG else COLOR_ERROR_BG,
                title = "Net Operating Income",
                value = formatInr(netCashFlow),
                valueColor = if (netCashFlow >= 0L) COLOR_PRIMARY_DARK else COLOR_ERROR,
                subtitle = "$marginPercent% operating margin"
            )
            drawKpiCard(
                left = MARGIN_H + (cardW + gap),
                top = top,
                width = cardW,
                height = cardH,
                bgColor = COLOR_CARD_BG,
                title = "Total Rental Income",
                value = formatInr(totalIncome),
                valueColor = COLOR_PRIMARY,
                subtitle = "$paidFlatsCount/$occupiedCount active paid"
            )
            drawKpiCard(
                left = MARGIN_H + (cardW + gap) * 2f,
                top = top,
                width = cardW,
                height = cardH,
                bgColor = COLOR_CARD_BG,
                title = "Total Expenses",
                value = formatInr(totalExpenses),
                valueColor = COLOR_ERROR,
                subtitle = "Pending rent ${formatInr(pendingRentTotal)}"
            )
            drawKpiCard(
                left = MARGIN_H + (cardW + gap) * 3f,
                top = top,
                width = cardW,
                height = cardH,
                bgColor = COLOR_CARD_BG,
                title = "Portfolio Standing",
                value = "$occupiedCount Occ / $vacantCount Vac",
                valueColor = COLOR_TEXT_DARK,
                subtitle = "Deposits ${formatInr(depositsHeld)}"
            )

            y += cardH + 16f
        }

        private fun drawKpiCard(
            left: Float,
            top: Float,
            width: Float,
            height: Float,
            bgColor: Int,
            title: String,
            value: String,
            valueColor: Int,
            subtitle: String
        ) {
            val rect = RectF(left, top, left + width, top + height)
            fillPaint.color = bgColor
            canvas.drawRoundRect(rect, 8f, 8f, fillPaint)
            canvas.drawRoundRect(rect, 8f, 8f, strokePaint)

            canvas.drawText(title, left + 8f, top + 14f, mutedPaint)
            val valPaint = Paint(kpiValuePaint).apply {
                color = valueColor
                textSize = if (value.length > 12) 10.5f else 12.2f
            }
            canvas.drawText(value, left + 8f, top + 34f, valPaint)
            canvas.drawText(subtitle.take(24), left + 8f, top + 49f, mutedPaint)
        }

        fun drawMonthlyBarChart(snapshot: FinancialOverviewSnapshot) {
            val boxH = 118f
            val boxRect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + boxH)
            fillPaint.color = COLOR_CARD_BG
            canvas.drawRoundRect(boxRect, 8f, 8f, fillPaint)
            canvas.drawRoundRect(boxRect, 8f, 8f, strokePaint)

            // Legend inside top-right of chart card
            val legendY = y + 14f
            fillPaint.color = COLOR_PRIMARY
            canvas.drawCircle(PAGE_WIDTH - MARGIN_H - 165f, legendY - 3f, 3.5f, fillPaint)
            canvas.drawText("Rental Income", PAGE_WIDTH - MARGIN_H - 158f, legendY, mutedPaint)
            fillPaint.color = COLOR_ERROR
            canvas.drawCircle(PAGE_WIDTH - MARGIN_H - 85f, legendY - 3f, 3.5f, fillPaint)
            canvas.drawText("Expenses", PAGE_WIDTH - MARGIN_H - 78f, legendY, mutedPaint)

            val chartLeft = MARGIN_H + 46f
            val chartRight = PAGE_WIDTH - MARGIN_H - 14f
            val chartTop = y + 24f
            val chartBottom = y + boxH - 22f
            val chartH = chartBottom - chartTop

            val maxVal = max(
                1L,
                snapshot.points.maxOfOrNull { max(it.rentalIncome, it.propertyExpenses) } ?: 1L
            )

            // Gridlines
            val yAxisPaint = Paint(mutedPaint).apply {
                textAlign = Paint.Align.RIGHT
                textSize = 7.5f
            }
            for (step in 0..2) {
                val frac = step / 2f
                val lineY = chartBottom - (chartH * frac)
                canvas.drawLine(chartLeft, lineY, chartRight, lineY, strokePaint)
                val labelVal = (maxVal * frac).toDouble()
                canvas.drawText(
                    FinancialOverviewAggregator.formatCompactInrAxis(labelVal),
                    chartLeft - 5f,
                    lineY + 3f,
                    yAxisPaint
                )
            }

            val pts = snapshot.points
            if (pts.isNotEmpty()) {
                val slotWidth = (chartRight - chartLeft) / pts.size.toFloat()
                val barWidth = (slotWidth * 0.28f).coerceIn(5f, 16f)
                val barGap = 3f
                val monthLabelPaint = Paint(mutedPaint).apply {
                    textAlign = Paint.Align.CENTER
                    textSize = 8f
                }

                pts.forEachIndexed { idx, pt ->
                    val centerX = chartLeft + slotWidth * (idx + 0.5f)
                    val incomeH = ((pt.rentalIncome.toFloat() / maxVal.toFloat()) * chartH)
                        .coerceIn(if (pt.rentalIncome > 0L) 2f else 0f, chartH)
                    val expenseH = ((pt.propertyExpenses.toFloat() / maxVal.toFloat()) * chartH)
                        .coerceIn(if (pt.propertyExpenses > 0L) 2f else 0f, chartH)

                    fillPaint.color = COLOR_PRIMARY
                    canvas.drawRect(
                        centerX - barGap / 2f - barWidth,
                        chartBottom - incomeH,
                        centerX - barGap / 2f,
                        chartBottom,
                        fillPaint
                    )
                    fillPaint.color = COLOR_ERROR
                    canvas.drawRect(
                        centerX + barGap / 2f,
                        chartBottom - expenseH,
                        centerX + barGap / 2f + barWidth,
                        chartBottom,
                        fillPaint
                    )
                    canvas.drawText(pt.shortLabel, centerX, chartBottom + 13f, monthLabelPaint)
                }
            }

            y += boxH + 16f
        }

        fun drawMonthlyTableHeader() {
            fillPaint.color = COLOR_MINT_BG
            canvas.drawRect(MARGIN_H, y - 10f, PAGE_WIDTH - MARGIN_H, y + 7f, fillPaint)
            canvas.drawText("Month", MARGIN_H + 6f, y + 2f, labelBoldPaint)
            canvas.drawText("Rental Income", MARGIN_H + 215f, y + 2f, labelRightBoldPaint)
            canvas.drawText("Expenses", MARGIN_H + 325f, y + 2f, labelRightBoldPaint)
            canvas.drawText("Net Cash Flow", MARGIN_H + 445f, y + 2f, labelRightBoldPaint)
            canvas.drawText("Exp %", PAGE_WIDTH - MARGIN_H - 6f, y + 2f, labelRightBoldPaint)
            y += 16f
        }

        fun drawMonthlyTableRow(
            monthLabel: String,
            income: Long,
            expenses: Long,
            net: Long,
            ratioPct: Int,
            shaded: Boolean
        ) {
            if (shaded) {
                fillPaint.color = COLOR_CARD_BG
                canvas.drawRect(MARGIN_H, y - 10f, PAGE_WIDTH - MARGIN_H, y + 6f, fillPaint)
            }
            canvas.drawText(monthLabel, MARGIN_H + 6f, y + 1f, bodyPaint)
            val incomePaint = Paint(bodyRightPaint).apply { color = COLOR_PRIMARY }
            val expensePaint = Paint(bodyRightPaint).apply { color = COLOR_ERROR }
            val netPaint = Paint(bodyRightPaint).apply {
                color = if (net >= 0L) COLOR_TEXT_DARK else COLOR_ERROR
            }
            canvas.drawText(formatInr(income), MARGIN_H + 215f, y + 1f, incomePaint)
            canvas.drawText(formatInr(expenses), MARGIN_H + 325f, y + 1f, expensePaint)
            canvas.drawText(formatInr(net, showPlus = net > 0L), MARGIN_H + 445f, y + 1f, netPaint)
            canvas.drawText(if (income > 0L) "$ratioPct%" else "-", PAGE_WIDTH - MARGIN_H - 6f, y + 1f, bodyRightPaint)
            y += 17f
        }

        fun drawMonthlyTableTotalsRow(
            income: Long,
            expenses: Long,
            net: Long,
            ratioPct: Int
        ) {
            canvas.drawLine(MARGIN_H, y - 9f, PAGE_WIDTH - MARGIN_H, y - 9f, strokePaint)
            fillPaint.color = COLOR_MINT_BG
            canvas.drawRect(MARGIN_H, y - 8f, PAGE_WIDTH - MARGIN_H, y + 9f, fillPaint)
            canvas.drawText("Total", MARGIN_H + 6f, y + 4f, labelBoldPaint)
            canvas.drawText(formatInr(income), MARGIN_H + 215f, y + 4f, labelRightBoldPaint)
            canvas.drawText(formatInr(expenses), MARGIN_H + 325f, y + 4f, labelRightBoldPaint)
            canvas.drawText(formatInr(net, showPlus = net > 0L), MARGIN_H + 445f, y + 4f, labelRightBoldPaint)
            canvas.drawText(if (income > 0L) "$ratioPct%" else "-", PAGE_WIDTH - MARGIN_H - 6f, y + 4f, labelRightBoldPaint)
            y += 24f
        }

        fun drawCategoryBreakdown(snapshot: FinancialOverviewSnapshot) {
            if (snapshot.totalExpenses == 0L) {
                drawMutedNote("No property expenses logged in this timeframe.")
                return
            }
            snapshot.categoryBreakdown.forEach { cat ->
                writerEnsureRowSpace(22f)
                canvas.drawText(cat.category.label, MARGIN_H + 6f, y, bodyPaint)
                canvas.drawText(
                    "${formatInr(cat.totalAmount)} (${cat.sharePercent}%)",
                    PAGE_WIDTH - MARGIN_H - 6f,
                    y,
                    bodyRightPaint
                )
                val barTop = y + 5f
                val barMaxW = CONTENT_WIDTH - 12f
                fillPaint.color = COLOR_CARD_BG
                canvas.drawRoundRect(
                    RectF(MARGIN_H + 6f, barTop, MARGIN_H + 6f + barMaxW, barTop + 5f),
                    2.5f,
                    2.5f,
                    fillPaint
                )
                if (cat.sharePercent > 0) {
                    val fillW = (barMaxW * (cat.sharePercent / 100f)).coerceIn(4f, barMaxW)
                    fillPaint.color = COLOR_PRIMARY
                    canvas.drawRoundRect(
                        RectF(MARGIN_H + 6f, barTop, MARGIN_H + 6f + fillW, barTop + 5f),
                        2.5f,
                        2.5f,
                        fillPaint
                    )
                }
                y += 20f
            }
            y += 6f
        }

        private fun writerEnsureRowSpace(height: Float) {
            if (y + height > FOOTER_LIMIT_Y) {
                startNewPage()
            }
        }

        fun drawFlatsTableHeader() {
            fillPaint.color = COLOR_MINT_BG
            canvas.drawRect(MARGIN_H, y - 10f, PAGE_WIDTH - MARGIN_H, y + 7f, fillPaint)
            canvas.drawText("Unit", MARGIN_H + 6f, y + 2f, labelBoldPaint)
            canvas.drawText("Tenant", MARGIN_H + 62f, y + 2f, labelBoldPaint)
            canvas.drawText("Due", MARGIN_H + 200f, y + 2f, labelBoldPaint)
            canvas.drawText("Rent", MARGIN_H + 305f, y + 2f, labelRightBoldPaint)
            canvas.drawText("Pending", MARGIN_H + 385f, y + 2f, labelRightBoldPaint)
            canvas.drawText("Deposit", MARGIN_H + 462f, y + 2f, labelRightBoldPaint)
            canvas.drawText("Status", PAGE_WIDTH - MARGIN_H - 6f, y + 2f, labelRightBoldPaint)
            y += 16f
        }

        fun drawFlatsTableRow(
            unit: String,
            tenant: String,
            dueDay: String,
            rent: Long,
            pending: Long,
            deposit: Long,
            status: String,
            shaded: Boolean
        ) {
            if (shaded) {
                fillPaint.color = COLOR_CARD_BG
                canvas.drawRect(MARGIN_H, y - 10f, PAGE_WIDTH - MARGIN_H, y + 6f, fillPaint)
            }
            canvas.drawText(unit.take(8), MARGIN_H + 6f, y + 1f, bodyPaint)
            canvas.drawText(tenant.take(22), MARGIN_H + 62f, y + 1f, bodyPaint)
            canvas.drawText(dueDay.take(10), MARGIN_H + 200f, y + 1f, bodyPaint)
            canvas.drawText(formatInr(rent), MARGIN_H + 305f, y + 1f, bodyRightPaint)
            val pendPaint = Paint(bodyRightPaint).apply {
                color = if (pending > 0L) COLOR_ERROR else COLOR_TEXT_MUTED
            }
            canvas.drawText(formatInr(pending), MARGIN_H + 385f, y + 1f, pendPaint)
            canvas.drawText(formatInr(deposit), MARGIN_H + 462f, y + 1f, bodyRightPaint)
            canvas.drawText(status.take(10), PAGE_WIDTH - MARGIN_H - 6f, y + 1f, bodyRightPaint)
            y += 17f
        }

        fun drawExpenseTableHeader() {
            fillPaint.color = COLOR_MINT_BG
            canvas.drawRect(MARGIN_H, y - 10f, PAGE_WIDTH - MARGIN_H, y + 7f, fillPaint)
            canvas.drawText("Date", MARGIN_H + 6f, y + 2f, labelBoldPaint)
            canvas.drawText("Category", MARGIN_H + 85f, y + 2f, labelBoldPaint)
            canvas.drawText("Title / Vendor", MARGIN_H + 175f, y + 2f, labelBoldPaint)
            canvas.drawText("Mode", MARGIN_H + 395f, y + 2f, labelBoldPaint)
            canvas.drawText("Amount", PAGE_WIDTH - MARGIN_H - 6f, y + 2f, labelRightBoldPaint)
            y += 16f
        }

        fun drawExpenseTableRow(
            dateOrCycle: String,
            category: String,
            description: String,
            mode: String,
            amount: Long,
            shaded: Boolean
        ) {
            if (shaded) {
                fillPaint.color = COLOR_CARD_BG
                canvas.drawRect(MARGIN_H, y - 10f, PAGE_WIDTH - MARGIN_H, y + 6f, fillPaint)
            }
            canvas.drawText(dateOrCycle.take(13), MARGIN_H + 6f, y + 1f, bodyPaint)
            canvas.drawText(category.take(14), MARGIN_H + 85f, y + 1f, bodyPaint)
            canvas.drawText(description.take(36), MARGIN_H + 175f, y + 1f, bodyPaint)
            canvas.drawText(mode.take(14), MARGIN_H + 395f, y + 1f, bodyPaint)
            canvas.drawText(formatInr(amount), PAGE_WIDTH - MARGIN_H - 6f, y + 1f, bodyRightPaint)
            y += 17f
        }

        fun drawMutedNote(text: String) {
            canvas.drawText(text, MARGIN_H + 4f, y, mutedPaint)
            y += 20f
        }
    }
}
