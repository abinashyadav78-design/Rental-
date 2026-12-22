package com.example.ui.screens

import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

private data class WalkthroughBeat(
    val label: String,
    val hotspotXFraction: Float,
    val hotspotYFraction: Float,
    val zoomScale: Float,
    val panYFraction: Float,
    val script: String
)

private data class WalkthroughEpisode(
    val id: String,
    val shortTitle: String,
    val title: String,
    val durationLabel: String,
    val assetPath: String,
    val beats: List<WalkthroughBeat>
)

private val RentLedgerWalkthroughEpisodes = listOf(
    WalkthroughEpisode(
        id = "onboarding",
        shortTitle = "Add Property",
        title = "First-Time Add New Property Setup",
        durationLabel = "0:24",
        assetPath = "screenshots/screen_property_setup.png",
        beats = listOf(
            WalkthroughBeat(
                label = "Residential, Commercial or Both",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.43f,
                zoomScale = 1.09f,
                panYFraction = 0.02f,
                script = "When a new landlord logs in for the first time, Rent Hisab opens the Add New Property form first. Simply pick Only Residential for flats, Only Commercial for shops and offices, or Both for mixed buildings."
            ),
            WalkthroughBeat(
                label = "Building Details & Auto DISCOM",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.68f,
                zoomScale = 1.12f,
                panYFraction = -0.09f,
                script = "Enter your property name, building label, locality and city. Rent Hisab automatically detects your state electricity board like TGSPDCL, BESCOM, or MSEDCL, and lets you set your monthly budget, rent target, and UPI ID."
            ),
            WalkthroughBeat(
                label = "Save & Open Dashboard",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.88f,
                zoomScale = 1.10f,
                panYFraction = -0.15f,
                script = "Tap Save Property and Go to Dashboard. Your building is saved to your encrypted cloud vault and Rent Hisab immediately redirects you to your personalized Owner Dashboard."
            )
        )
    ),
    WalkthroughEpisode(
        id = "dashboard",
        shortTitle = "Dashboard",
        title = "Live Owner Dashboard & Silent UPI Sync",
        durationLabel = "0:24",
        assetPath = "screenshots/screen_dashboard.png",
        beats = listOf(
            WalkthroughBeat(
                label = "Net Balance & Top-Bar ₹ Plans",
                hotspotXFraction = 0.68f,
                hotspotYFraction = 0.08f,
                zoomScale = 1.07f,
                panYFraction = 0.03f,
                script = "Welcome to Rent Hisab — Smart Rent Ledger. Use the top bar to switch properties, tap the Rupee icon beside the notifications bell anytime to view Subscription Plans, and see Net Balance In-Hand, margin, collected rent, and expenses at a glance."
            ),
            WalkthroughBeat(
                label = "Silent UPI Auto-Sync",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.54f,
                zoomScale = 1.12f,
                panYFraction = -0.05f,
                script = "Track your live rent target progress across all residential flats and commercial shops. Whenever a tenant pays via UPI, silent background auto-sync marks them Paid automatically without cluttering your notifications."
            ),
            WalkthroughBeat(
                label = "Add Tenant & Tap-to-Open Cards",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.75f,
                zoomScale = 1.11f,
                panYFraction = -0.14f,
                script = "Use one-tap Quick Actions to add expenses, tap the dark-green Add Tenant card to onboard a flat or shop, or record rent. Urgent Collections, Recent Cash Flow, and Maintenance start neatly closed—just tap any section to open it."
            )
        )
    ),
    WalkthroughEpisode(
        id = "tenants",
        shortTitle = "Tenants & KYC",
        title = "Residential & Commercial Tenants + KYC Vault",
        durationLabel = "0:24",
        assetPath = "screenshots/screen_tenants.png",
        beats = listOf(
            WalkthroughBeat(
                label = "Residential & Commercial",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.26f,
                zoomScale = 1.08f,
                panYFraction = 0.04f,
                script = "In the Tenants tab, Rent Hisab adapts automatically to your property mode, displaying only Residential flats, only Commercial shops, or both side by side."
            ),
            WalkthroughBeat(
                label = "KYC & >250U Meter Alerts",
                hotspotXFraction = 0.54f,
                hotspotYFraction = 0.50f,
                zoomScale = 1.12f,
                panYFraction = -0.04f,
                script = "Monitor total rent, collected funds, and pending dues at a glance. Every tenant card shows KYC verification badges and alerts you automatically if electricity consumption crosses your two-hundred-fifty unit threshold."
            ),
            WalkthroughBeat(
                label = "₹50 Stamp Agreement PDFs",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.69f,
                zoomScale = 1.08f,
                panYFraction = -0.10f,
                script = "Tap Add New Flat or Tenant to onboard residents, store Aadhaar photos in your cloud vault, and generate ready-to-print fifty-rupee bond-paper rental agreement PDFs in one tap."
            )
        )
    ),
    WalkthroughEpisode(
        id = "bills",
        shortTitle = "Bills & DISCOM",
        title = "Monthly Bills, DISCOM Tariffs & WhatsApp/SMS",
        durationLabel = "0:24",
        assetPath = "screenshots/screen_bills.png",
        beats = listOf(
            WalkthroughBeat(
                label = "Auto-Generate Schedule",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.28f,
                zoomScale = 1.08f,
                panYFraction = 0.04f,
                script = "The Monthly Bills screen automates your entire billing cycle. Create new monthly bills in one tap or schedule automatic bill generation on the first of every month."
            ),
            WalkthroughBeat(
                label = "DISCOM & Common Split",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.48f,
                zoomScale = 1.13f,
                panYFraction = -0.03f,
                script = "Configure All-India electricity board tariffs like TGSPDCL, BESCOM, or MSEDCL, and automatically split common lift and corridor electricity bills strictly across residential flats."
            ),
            WalkthroughBeat(
                label = "Live Bill Message Preview",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.78f,
                zoomScale = 1.11f,
                panYFraction = -0.15f,
                script = "Before sharing, review the itemized Bill Message Preview for any flat or shop, then dispatch via WhatsApp or SMS with automated overdue reminders after the fifth."
            )
        )
    ),
    WalkthroughEpisode(
        id = "overview",
        shortTitle = "Overview",
        title = "Multi-Month Financial Overview & CA PDFs",
        durationLabel = "0:22",
        assetPath = "screenshots/screen_overview.png",
        beats = listOf(
            WalkthroughBeat(
                label = "3M Net Operating Income",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.27f,
                zoomScale = 1.08f,
                panYFraction = 0.04f,
                script = "Switch to Financial Overview to measure your true Net Operating Income across one month, three months, six months, or all-time property history."
            ),
            WalkthroughBeat(
                label = "Income vs Expenses Chart",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.60f,
                zoomScale = 1.12f,
                panYFraction = -0.08f,
                script = "Compare monthly rental inflows against property expenses side by side in crisp interactive bar charts so you can spot seasonal costs and protect your operating margin."
            ),
            WalkthroughBeat(
                label = "CA-Ready PDF Export",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.84f,
                zoomScale = 1.10f,
                panYFraction = -0.14f,
                script = "Select any month to inspect reconciled cash flow totals, and export an audit-ready Owner Financial PDF statement for effortless tax and CA filing."
            )
        )
    ),
    WalkthroughEpisode(
        id = "expenses",
        shortTitle = "Expenses & AI",
        title = "Expense Ledger & Gemini AI Receipt Scanner",
        durationLabel = "0:22",
        assetPath = "screenshots/screen_expenses.png",
        beats = listOf(
            WalkthroughBeat(
                label = "Monthly Budget Guardrails",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.36f,
                zoomScale = 1.08f,
                panYFraction = 0.03f,
                script = "The Expense Ledger tracks every property disbursement against your monthly budget, neatly categorized into Utilities, Maintenance, Staff Salaries, and Miscellaneous."
            ),
            WalkthroughBeat(
                label = "Gemini AI Auto-Scan",
                hotspotXFraction = 0.64f,
                hotspotYFraction = 0.61f,
                zoomScale = 1.13f,
                panYFraction = -0.07f,
                script = "Skip manual typing with Gemini AI Auto-Scan. Simply pick or capture a photo of any vendor bill, and Rent Hisab extracts the vendor name, date, and amount automatically."
            ),
            WalkthroughBeat(
                label = "PDF & Excel CA Reports",
                hotspotXFraction = 0.58f,
                hotspotYFraction = 0.73f,
                zoomScale = 1.10f,
                panYFraction = -0.12f,
                script = "Export verified expense slips in PDF or Excel format for your Chartered Accountant in one tap, with every receipt safely archived in your cloud vault."
            )
        )
    ),
    WalkthroughEpisode(
        id = "repairs",
        shortTitle = "Repairs",
        title = "Maintenance & Repairs Ticketing",
        durationLabel = "0:20",
        assetPath = "screenshots/screen_repairs.png",
        beats = listOf(
            WalkthroughBeat(
                label = "Active Repairs Overview",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.26f,
                zoomScale = 1.08f,
                panYFraction = 0.04f,
                script = "Switch to the Repairs tab to track every open, in-progress, and resolved maintenance issue across your flats and shops, complete with estimated repair budgets."
            ),
            WalkthroughBeat(
                label = "Trade & Vendor Tracking",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.56f,
                zoomScale = 1.11f,
                panYFraction = -0.05f,
                script = "Filter tickets by Plumbing, Electrical, or Appliance trades, assign trusted local technicians, and keep full accountability on logged dates and vendor costs."
            ),
            WalkthroughBeat(
                label = "One-Tap Resolution",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.76f,
                zoomScale = 1.10f,
                panYFraction = -0.13f,
                script = "Once repairs are complete, tap Mark Resolved to close the ticket and maintain a permanent maintenance history linked to every unit."
            )
        )
    ),
    WalkthroughEpisode(
        id = "vault",
        shortTitle = "Vault & AutoPay",
        title = "Sovereign Cloud Vault, Login & Auto-Debit",
        durationLabel = "0:22",
        assetPath = "screenshots/screen_auth.png",
        beats = listOf(
            WalkthroughBeat(
                label = "256-Bit Cloud Vault",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.36f,
                zoomScale = 1.08f,
                panYFraction = 0.03f,
                script = "Your entire portfolio is protected inside Rent Hisab's Sovereign Cloud Vault with two-hundred-fifty-six-bit encryption and real-time cloud backup from Day One."
            ),
            WalkthroughBeat(
                label = "Google & Phone OTP",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.79f,
                zoomScale = 1.12f,
                panYFraction = -0.12f,
                script = "Sign in securely using Google or six-digit Phone OTP. If you ever switch phones, all properties, tenants, agreements, bills, and receipts restore automatically."
            ),
            WalkthroughBeat(
                label = "30-Day Trial • From ₹100",
                hotspotXFraction = 0.50f,
                hotspotYFraction = 0.56f,
                zoomScale = 1.06f,
                panYFraction = -0.04f,
                script = "Every new landlord gets thirty full days completely free, followed by seamless Auto-Debit plans starting at just one hundred rupees per month via Razorpay UPI AutoPay."
            )
        )
    )
)

private val PlaybackSpeeds = listOf(0.9f, 1.0f, 1.15f, 1.3f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppWalkthroughVideoDialog(
    onDismiss: () -> Unit,
    initialEpisodeIndex: Int = 0
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var episodeIndex by remember {
        mutableIntStateOf(initialEpisodeIndex.coerceIn(0, RentLedgerWalkthroughEpisodes.lastIndex))
    }
    var beatIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var autoPlayAll by remember { mutableStateOf(true) }
    var speedIndex by remember { mutableIntStateOf(1) }
    var speechToken by remember { mutableIntStateOf(0) }
    var isSpeakingNow by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var ttsCompletedToken by remember { mutableIntStateOf(-1) }
    var walkthroughComplete by remember { mutableStateOf(false) }

    val ttsRef = remember { mutableStateOf<TextToSpeech?>(null) }
    val playlistState = rememberLazyListState()

    val currentEpisode = RentLedgerWalkthroughEpisodes[episodeIndex]
    val currentBeat = currentEpisode.beats[beatIndex]
    val currentSpeed = PlaybackSpeeds[speedIndex]

    val totalBeats = remember { RentLedgerWalkthroughEpisodes.sumOf { it.beats.size } }
    val completedBeats = remember(episodeIndex, beatIndex) {
        RentLedgerWalkthroughEpisodes.take(episodeIndex).sumOf { it.beats.size } + beatIndex + 1
    }
    val progressFraction = (completedBeats.toFloat() / totalBeats.toFloat()).coerceIn(0f, 1f)

    // Load real app screenshots asynchronously from assets/screenshots/
    val screenshotsMap by produceState<Map<String, ImageBitmap>>(initialValue = emptyMap(), context) {
        val loaded = withContext(Dispatchers.IO) {
            buildMap {
                RentLedgerWalkthroughEpisodes.forEach { ep ->
                    try {
                        context.assets.open(ep.assetPath).use { stream ->
                            BitmapFactory.decodeStream(stream)?.asImageBitmap()?.let { bmp ->
                                put(ep.assetPath, bmp)
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        }
        value = loaded
    }

    // Initialize native Android TextToSpeech
    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val active = engine ?: return@TextToSpeech
                val inRes = active.setLanguage(Locale.forLanguageTag("en-IN"))
                if (inRes == TextToSpeech.LANG_MISSING_DATA ||
                    inRes == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    active.setLanguage(Locale.US)
                }
                active.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post { isSpeakingNow = true }
                    }

                    override fun onDone(utteranceId: String?) {
                        val doneToken = utteranceId?.toIntOrNull() ?: return
                        mainHandler.post {
                            isSpeakingNow = false
                            ttsCompletedToken = doneToken
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        val errToken = utteranceId?.toIntOrNull() ?: return
                        mainHandler.post {
                            isSpeakingNow = false
                            ttsCompletedToken = errToken
                        }
                    }
                })
                ttsRef.value = active
                ttsReady = true
            }
        }
        onDispose {
            try {
                engine?.stop()
                engine?.shutdown()
            } catch (_: Exception) {
            }
            ttsRef.value = null
            ttsReady = false
        }
    }

    fun stopSpeech() {
        try {
            ttsRef.value?.stop()
        } catch (_: Exception) {
        }
        isSpeakingNow = false
    }

    fun advanceBeatOrEpisode() {
        if (!isPlaying) return
        val ep = RentLedgerWalkthroughEpisodes[episodeIndex]
        if (beatIndex + 1 < ep.beats.size) {
            beatIndex += 1
            return
        }
        if (autoPlayAll && episodeIndex + 1 < RentLedgerWalkthroughEpisodes.size) {
            episodeIndex += 1
            beatIndex = 0
            return
        }
        isPlaying = false
        walkthroughComplete = true
        stopSpeech()
    }

    LaunchedEffect(episodeIndex) {
        playlistState.animateScrollToItem(episodeIndex)
    }

    // Trigger spoken narration + timed fallback whenever active beat/play state changes
    LaunchedEffect(isPlaying, episodeIndex, beatIndex, isMuted, currentSpeed, ttsReady) {
        stopSpeech()
        if (!isPlaying) return@LaunchedEffect
        walkthroughComplete = false

        val token = speechToken + 1
        speechToken = token
        val wordCount = currentBeat.script.split(Regex("\\s+")).size
        val estimatedMs = ((wordCount / 2.5f) * 1000f / currentSpeed).roundToInt().coerceAtLeast(4200).toLong()

        val engine = ttsRef.value
        if (!isMuted && ttsReady && engine != null) {
            engine.setSpeechRate(currentSpeed)
            engine.setPitch(1.0f)
            val result = engine.speak(
                currentBeat.script,
                TextToSpeech.QUEUE_FLUSH,
                null,
                token.toString()
            )
            if (result == TextToSpeech.SUCCESS) {
                // Safety timeout in case TTS engine stalls on an emulator without voice packs
                delay(estimatedMs + 6500L)
                if (isPlaying && speechToken == token) {
                    advanceBeatOrEpisode()
                }
                return@LaunchedEffect
            }
        }

        // Muted or TTS unavailable: smooth timed captions progression
        delay(estimatedMs)
        if (isPlaying && speechToken == token) {
            advanceBeatOrEpisode()
        }
    }

    // Advance smoothly right after native TTS finishes speaking the current beat
    LaunchedEffect(ttsCompletedToken) {
        if (ttsCompletedToken > 0 && ttsCompletedToken == speechToken && isPlaying) {
            delay(450L)
            if (ttsCompletedToken == speechToken && isPlaying) {
                advanceBeatOrEpisode()
            }
        }
    }

    val darkCinemaBg = Color(0xFF061611)
    val darkCardBg = Color(0xFF0B251D)
    val darkBorder = Color(0xFF1A4638)
    val mintAccent = Color(0xFF4BE0A8)
    val mintSoft = Color(0xFFCCF5E1)

    Dialog(
        onDismissRequest = {
            stopSpeech()
            onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler {
            stopSpeech()
            onDismiss()
        }
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("app_walkthrough_video_dialog"),
            containerColor = darkCinemaBg,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Rent Hisab Video Tour",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Smart Rent Ledger • 8 Screens",
                                style = MaterialTheme.typography.bodySmall,
                                color = mintSoft.copy(alpha = 0.85f)
                            )
                        }
                    },
                    navigationIcon = {
                        Icon(
                            imageVector = Icons.Rounded.SmartDisplay,
                            contentDescription = "Narrated video walkthrough",
                            tint = mintAccent,
                            modifier = Modifier
                                .padding(start = 16.dp, end = 8.dp)
                                .size(24.dp)
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                stopSpeech()
                                onDismiss()
                            },
                            modifier = Modifier.testTag("close_walkthrough_video_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close video walkthrough",
                                tint = Color.White
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF04100C),
                        titleContentColor = Color.White
                    )
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Cinema Stage Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = darkCardBg,
                    border = BorderStroke(1.dp, darkBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Episode badge + Voice Waveform Status
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = mintAccent.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, mintAccent.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "EPISODE 0${episodeIndex + 1} / 0${RentLedgerWalkthroughEpisodes.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = mintSoft,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }

                            VoiceWaveformPill(
                                isSpeaking = isPlaying && !isMuted && (isSpeakingNow || ttsReady),
                                label = when {
                                    walkthroughComplete -> "Tour Complete"
                                    !isPlaying -> "Paused"
                                    isMuted -> "Captions Only"
                                    else -> "Voice-Over Active"
                                }
                            )
                        }

                        // Animated Phone Stage with Real Screenshot + Ken Burns + Pulsing Spotlight
                        WalkthroughPhoneStage(
                            bitmap = screenshotsMap[currentEpisode.assetPath],
                            contentDescription = currentEpisode.title,
                            beat = currentBeat,
                            modifier = Modifier
                                .widthIn(max = 260.dp)
                                .fillMaxWidth(0.76f)
                                .aspectRatio(9f / 16.5f)
                        )

                        // Title & Interactive Beat Selector Pills
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = currentEpisode.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                currentEpisode.beats.forEachIndexed { idx, beat ->
                                    val selected = idx == beatIndex
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                beatIndex = idx
                                                isPlaying = true
                                            }
                                            .testTag("walkthrough_beat_pill_$idx"),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) mintAccent.copy(alpha = 0.22f) else Color(0xFF071B15),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) mintAccent else darkBorder
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${idx + 1}. ${beat.label}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) Color.White else mintSoft.copy(alpha = 0.72f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // Synchronized Live Captions Box
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF061611),
                                border = BorderStroke(1.dp, darkBorder)
                            ) {
                                AnimatedContent(
                                    targetState = currentBeat.script,
                                    label = "caption_transition"
                                ) { caption ->
                                    Text(
                                        text = caption,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFEAF7F1),
                                        modifier = Modifier
                                            .padding(12.dp)
                                            .testTag("walkthrough_caption_text")
                                    )
                                }
                            }
                        }

                        // Progress Bar
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            LinearProgressIndicator(
                                progress = { progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = mintAccent,
                                trackColor = Color.White.copy(alpha = 0.14f)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Scene $completedBeats of $totalBeats",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = mintSoft.copy(alpha = 0.7f)
                                )
                                Text(
                                    text = "Duration ${currentEpisode.durationLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = mintSoft.copy(alpha = 0.7f)
                                )
                            }
                        }

                        // Transport & Voice Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        episodeIndex = (episodeIndex - 1 + RentLedgerWalkthroughEpisodes.size) %
                                            RentLedgerWalkthroughEpisodes.size
                                        beatIndex = 0
                                        isPlaying = true
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("walkthrough_prev_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipPrevious,
                                        contentDescription = "Previous screen walkthrough",
                                        tint = Color.White
                                    )
                                }

                                FilledIconButton(
                                    onClick = {
                                        if (walkthroughComplete) {
                                            episodeIndex = 0
                                            beatIndex = 0
                                            walkthroughComplete = false
                                            isPlaying = true
                                        } else {
                                            isPlaying = !isPlaying
                                        }
                                    },
                                    modifier = Modifier
                                        .size(52.dp)
                                        .testTag("walkthrough_play_pause_button"),
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = mintAccent,
                                        contentColor = Color(0xFF042219)
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause walkthrough" else "Play walkthrough",
                                        modifier = Modifier.size(28.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        episodeIndex = (episodeIndex + 1) % RentLedgerWalkthroughEpisodes.size
                                        beatIndex = 0
                                        isPlaying = true
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("walkthrough_next_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = "Next screen walkthrough",
                                        tint = Color.White
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = { isMuted = !isMuted },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("walkthrough_mute_button")
                                ) {
                                    Icon(
                                        imageVector = if (isMuted) {
                                            Icons.AutoMirrored.Rounded.VolumeOff
                                        } else {
                                            Icons.AutoMirrored.Rounded.VolumeUp
                                        },
                                        contentDescription = if (isMuted) "Unmute voice-over" else "Mute voice-over",
                                        tint = if (isMuted) Color(0xFFFBBF24) else mintSoft
                                    )
                                }

                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            speedIndex = (speedIndex + 1) % PlaybackSpeeds.size
                                        }
                                        .testTag("walkthrough_speed_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF071B15),
                                    border = BorderStroke(1.dp, darkBorder)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${currentSpeed}x",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = mintSoft
                                        )
                                    }
                                }
                            }
                        }

                        // Auto-play toggle row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Auto-Play All 8 Screen Walkthroughs",
                                style = MaterialTheme.typography.labelMedium,
                                color = mintSoft.copy(alpha = 0.85f)
                            )
                            Switch(
                                checked = autoPlayAll,
                                onCheckedChange = { autoPlayAll = it },
                                modifier = Modifier.testTag("walkthrough_autoplay_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF042219),
                                    checkedTrackColor = mintAccent,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = darkBorder
                                )
                            )
                        }
                    }
                }

                // 8-Episode Clickable Playlist Strip
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "All 8 Screen Walkthrough Episodes",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = mintSoft,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    LazyRow(
                        state = playlistState,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                    ) {
                        itemsIndexed(RentLedgerWalkthroughEpisodes) { idx, ep ->
                            val selected = idx == episodeIndex
                            val thumb = screenshotsMap[ep.assetPath]
                            Surface(
                                modifier = Modifier
                                    .width(108.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        episodeIndex = idx
                                        beatIndex = 0
                                        isPlaying = true
                                    }
                                    .testTag("walkthrough_episode_card_${ep.id}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) Color(0xFF123B2F) else darkCardBg,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) mintAccent else darkBorder
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(110.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(Color(0xFF04100C))
                                    ) {
                                        if (thumb != null) {
                                            Image(
                                                bitmap = thumb,
                                                contentDescription = ep.title,
                                                contentScale = ContentScale.Crop,
                                                alignment = Alignment.TopCenter,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp),
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.Black.copy(alpha = 0.74f)
                                        ) {
                                            Text(
                                                text = "▶ ${ep.durationLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "0${idx + 1}. ${ep.shortTitle}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else mintSoft.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalkthroughPhoneStage(
    bitmap: ImageBitmap?,
    contentDescription: String,
    beat: WalkthroughBeat,
    modifier: Modifier = Modifier
) {
    val animatedScale by animateFloatAsState(
        targetValue = beat.zoomScale,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "ken_burns_scale"
    )
    val animatedPanY by animateFloatAsState(
        targetValue = beat.panYFraction,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "ken_burns_pan"
    )
    val animatedHotspotX by animateFloatAsState(
        targetValue = beat.hotspotXFraction,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "hotspot_x"
    )
    val animatedHotspotY by animateFloatAsState(
        targetValue = beat.hotspotYFraction,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "hotspot_y"
    )

    val pulseTransition = rememberInfiniteTransition(label = "hotspot_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF040D0A))
            .border(
                width = 4.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF235C49), Color(0xFF0D2B22))
                ),
                shape = RoundedCornerShape(28.dp)
            )
            .padding(5.dp)
    ) {
        val stageWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val stageHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF091B15))
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = animatedScale
                            scaleY = animatedScale
                            translationY = stageHeightPx * animatedPanY
                        }
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Loading screen...",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCCF5E1)
                    )
                }
            }

            // Subtle dark vignette at bottom for legibility
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.28f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                        )
                    )
            )

            // Pulsing Emerald Spotlight Callout anchored to beat coordinates
            Row(
                modifier = Modifier
                    .offset {
                        val xPx = (stageWidthPx * animatedHotspotX - stageWidthPx * 0.36f)
                            .roundToInt()
                            .coerceIn(8, (stageWidthPx * 0.28f).roundToInt().coerceAtLeast(8))
                        val yPx = (stageHeightPx * animatedHotspotY - 24f)
                            .roundToInt()
                            .coerceIn(16, (stageHeightPx - 80f).roundToInt().coerceAtLeast(16))
                        IntOffset(xPx, yPx)
                    }
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xE6042A20))
                    .border(1.5.dp, Color(0xFF4BE0A8), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        }
                        .clip(CircleShape)
                        .background(Color(0xFF4BE0A8))
                )
                Text(
                    text = beat.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun VoiceWaveformPill(
    isSpeaking: Boolean,
    label: String
) {
    val transition = rememberInfiniteTransition(label = "voice_bars")
    val bar1 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "bar1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(360), RepeatMode.Reverse),
        label = "bar2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(480), RepeatMode.Reverse),
        label = "bar3"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.height(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            listOf(bar1, bar2, bar3).forEach { fraction ->
                val heightDp = if (isSpeaking) (4f + 10f * fraction).dp else 4.dp
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(heightDp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isSpeaking) Color(0xFF4BE0A8) else Color(0xFF5D8A7B))
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFCCF5E1)
        )
    }
}
