import { formatInrNumber } from "./phoneAndTemplate.js";

/**
 * Generates a deterministic, valid PDF 1.4 binary Buffer for a single tenant's monthly rental bill.
 * Zero external native dependencies — executes reliably in Cloud Functions v2 and Node.js unit tests.
 *
 * Security:
 * - Each PDF is generated strictly for a single tenant's bill object and private Storage path
 *   `users/{userId}/bills/{monthKey}/{flatId}.pdf`.
 * - Storage objects are NEVER made public. The raw PDF buffer is uploaded directly to Meta's
 *   authenticated Media API (`POST /{phoneNumberId}/media`) using server-side secrets.
 */
export function buildRentBillPdfFileName(bill) {
  const safeMonth = String(bill.monthKey || "cycle").replace(/[^a-zA-Z0-9_-]/g, "_");
  const safeFlat = String(bill.flatNumber || bill.flatId || "unit").replace(/[^a-zA-Z0-9_-]/g, "_");
  const safeTenant = String(bill.tenantName || "Tenant")
    .trim()
    .replace(/[^a-zA-Z0-9]+/g, "_")
    .replace(/^_+|_+$/g, "")
    .slice(0, 28) || "Tenant";
  return `RentBill_${safeMonth}_${safeFlat}_${safeTenant}.pdf`;
}

export function buildPrivateBillStoragePath(userId, monthKey, flatId) {
  return `users/${userId}/bills/${monthKey}/${flatId}.pdf`;
}

function escapePdfText(input) {
  return String(input || "")
    .replace(/[^\x20-\x7E]/g, " ")
    .replace(/\\/g, "\\\\")
    .replace(/\(/g, "\\(")
    .replace(/\)/g, "\\)");
}

/**
 * Renders a crisp, clean A4 PDF rental bill invoice for the exact tenant.
 */
export function generateRentBillPdfBuffer(bill, ownerUpiId = "") {
  const lines = [
    { text: "MONTHLY RENTAL BILL STATEMENT", size: 16, bold: true, y: 785 },
    { text: `Property: ${bill.propertyName}`, size: 11, bold: false, y: 760 },
    { text: `Billing Month: ${bill.billingMonth}   |   Due Date: ${bill.dueDateLabel}`, size: 10, bold: false, y: 742 },
    { text: `Bill Reference: ${bill.billId || `${bill.monthKey}_${bill.flatId}`}`, size: 9, bold: false, y: 726 },
    { text: "--------------------------------------------------------------------------------", size: 9, bold: false, y: 708 },
    { text: `Tenant Name : ${bill.tenantName}`, size: 11, bold: true, y: 688 },
    { text: `Unit / ID   : ${bill.unitPrefix || "Flat"} ${bill.flatNumber} (Tenant ID: ${bill.flatId})`, size: 10, bold: false, y: 670 },
    { text: `Status      : ${bill.paid ? "PAID" : "UNPAID / DUE"}`, size: 10, bold: false, y: 652 },
    { text: "--------------------------------------------------------------------------------", size: 9, bold: false, y: 634 },
    { text: "ITEMIZED CHARGES (INR)", size: 11, bold: true, y: 614 },
    { text: `Monthly Rent               : INR ${formatInrNumber(bill.monthlyRent)}`, size: 11, bold: false, y: 590 },
    { text: `Electricity Charges        : INR ${formatInrNumber(bill.electricityAmount)}`, size: 11, bold: false, y: 570 },
    { text: `Maintenance (Water/Common) : INR ${formatInrNumber(bill.maintenanceAmount)}`, size: 11, bold: false, y: 550 },
    { text: `Previous Balance           : INR ${formatInrNumber(bill.previousBalance)}`, size: 11, bold: false, y: 530 },
    { text: "--------------------------------------------------------------------------------", size: 9, bold: false, y: 510 },
    { text: `TOTAL AMOUNT PAYABLE       : INR ${formatInrNumber(bill.totalAmount)}`, size: 13, bold: true, y: 486 },
    { text: `Payment Due Date           : ${bill.dueDateLabel}`, size: 10, bold: false, y: 464 },
  ];

  if (ownerUpiId) {
    lines.push({ text: `Owner UPI ID               : ${ownerUpiId}`, size: 10, bold: false, y: 444 });
  }

  lines.push(
    { text: "--------------------------------------------------------------------------------", size: 9, bold: false, y: 416 },
    { text: "Thank you for your timely rent payment.", size: 10, bold: false, y: 394 },
    { text: "Rental Management Team", size: 10, bold: true, y: 376 }
  );

  const streamOps = lines
    .map((line) => {
      const font = line.bold ? "/F2" : "/F1";
      return `BT ${font} ${line.size} Tf 50 ${line.y} Td (${escapePdfText(line.text)}) Tj ET`;
    })
    .join("\n");

  const streamBytes = Buffer.byteLength(streamOps, "utf8");
  const objects = [
    "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
    "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
    "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R /F2 5 0 R >> >> /Contents 6 0 R >>\nendobj\n",
    "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
    "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>\nendobj\n",
    `6 0 obj\n<< /Length ${streamBytes} >>\nstream\n${streamOps}\nendstream\nendobj\n`,
  ];

  let pdf = "%PDF-1.4\n";
  const offsets = [0];
  for (const obj of objects) {
    offsets.push(Buffer.byteLength(pdf, "utf8"));
    pdf += obj;
  }

  const xrefStart = Buffer.byteLength(pdf, "utf8");
  pdf += `xref\n0 ${objects.length + 1}\n`;
  pdf += "0000000000 65535 f \n";
  for (let i = 1; i < offsets.length; i += 1) {
    pdf += `${String(offsets[i]).padStart(10, "0")} 00000 n \n`;
  }
  pdf += `trailer\n<< /Size ${objects.length + 1} /Root 1 0 R >>\nstartxref\n${xrefStart}\n%%EOF\n`;

  return Buffer.from(pdf, "utf8");
}

/**
 * Retrieves an existing private PDF from Firebase Storage if present, or generates
 * and optionally caches it privately (never public!) without regenerating existing bills.
 */
export async function getOrCreatePrivateBillPdf({ storageBucket, storagePath, bill, ownerUpiId = "" }) {
  if (storageBucket && storagePath) {
    try {
      const file = storageBucket.file(storagePath);
      const [exists] = await file.exists();
      if (exists) {
        const [buffer] = await file.download();
        if (buffer && buffer.length > 0) {
          return { buffer, reusedExistingPdf: true };
        }
      }
      const freshBuffer = generateRentBillPdfBuffer(bill, ownerUpiId);
      try {
        await file.save(freshBuffer, {
          contentType: "application/pdf",
          resumable: false,
          public: false,
          metadata: {
            metadata: {
              flatId: String(bill.flatId || ""),
              monthKey: String(bill.monthKey || ""),
            },
          },
        });
      } catch (_storageWriteErr) {
        // Storage bucket may not be provisioned yet; continue returning in-memory PDF buffer
      }
      return { buffer: freshBuffer, reusedExistingPdf: false };
    } catch (_storageErr) {
      // Fallback safely to in-memory PDF generation
    }
  }

  return {
    buffer: generateRentBillPdfBuffer(bill, ownerUpiId),
    reusedExistingPdf: false,
  };
}
