package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Locale

private class WebViewVoiceBridge(
    private val onSpeak: (text: String, rate: Float, token: Int) -> Unit,
    private val onStop: () -> Unit
) {
    @JavascriptInterface
    fun speak(text: String, rate: Float, token: Int) {
        val safeText = text.trim().take(1000)
        if (safeText.isNotEmpty()) {
            onSpeak(safeText, rate, token)
        }
    }

    @JavascriptInterface
    fun stop() {
        onStop()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebsiteLandingPreviewDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }

    val ttsController = remember {
        object {
            @Volatile
            var tts: TextToSpeech? = null
            @Volatile
            var isReady: Boolean = false
            @Volatile
            var pendingRequest: Triple<String, Float, Int>? = null

            fun speak(text: String, rate: Float, token: Int) {
                mainHandler.post {
                    val engine = tts
                    if (engine == null || !isReady) {
                        pendingRequest = Triple(text, rate, token)
                        return@post
                    }
                    pendingRequest = null
                    engine.setSpeechRate(rate.coerceIn(0.6f, 1.6f))
                    engine.setPitch(1.0f)
                    engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, token.toString())
                }
            }

            fun stop() {
                pendingRequest = null
                mainHandler.post {
                    try {
                        tts?.stop()
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val activeEngine = engine ?: return@TextToSpeech
                val indianResult = activeEngine.setLanguage(Locale.forLanguageTag("en-IN"))
                if (indianResult == TextToSpeech.LANG_MISSING_DATA ||
                    indianResult == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    activeEngine.setLanguage(Locale.US)
                }
                activeEngine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}

                    override fun onDone(utteranceId: String?) {
                        val token = utteranceId?.toIntOrNull() ?: return
                        mainHandler.post {
                            webViewRef?.evaluateJavascript(
                                "if (window.__onRentLedgerVoiceDone) window.__onRentLedgerVoiceDone($token);",
                                null
                            )
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        val token = utteranceId?.toIntOrNull() ?: return
                        mainHandler.post {
                            webViewRef?.evaluateJavascript(
                                "if (window.__onRentLedgerVoiceDone) window.__onRentLedgerVoiceDone($token);",
                                null
                            )
                        }
                    }
                })
                ttsController.tts = activeEngine
                ttsController.isReady = true
                ttsController.pendingRequest?.let { (text, rate, token) ->
                    ttsController.speak(text, rate, token)
                }
            }
        }
        onDispose {
            ttsController.isReady = false
            ttsController.pendingRequest = null
            try {
                engine?.stop()
                engine?.shutdown()
            } catch (_: Exception) {
            }
            ttsController.tts = null
        }
    }

    Dialog(
        onDismissRequest = {
            ttsController.stop()
            onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler {
            val wv = webViewRef
            if (wv != null && wv.canGoBack()) {
                ttsController.stop()
                wv.goBack()
            } else {
                ttsController.stop()
                onDismiss()
            }
        }
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("website_landing_preview_dialog"),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Rent Hisab",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Smart Rent Ledger",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                val wv = webViewRef
                                if (wv != null && wv.canGoBack()) {
                                    ttsController.stop()
                                    wv.goBack()
                                } else {
                                    ttsController.stop()
                                    onDismiss()
                                }
                            },
                            modifier = Modifier.testTag("website_preview_back_button")
                        ) {
                            Icon(
                                imageVector = if (canGoBack) {
                                    Icons.AutoMirrored.Rounded.ArrowBack
                                } else {
                                    Icons.Rounded.Public
                                },
                                contentDescription = if (canGoBack) "Go back" else "Rent Hisab website"
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                ttsController.stop()
                                onDismiss()
                            },
                            modifier = Modifier.testTag("close_website_preview_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close website preview"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        ) { innerPadding ->
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .testTag("website_landing_webview"),
                factory = { viewContext ->
                    WebView(viewContext).apply {
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return true
                                val urlString = uri.toString()
                                if (urlString.startsWith("file:///android_asset/")) {
                                    ttsController.stop()
                                    return false
                                }
                                if (uri.scheme.equals("mailto", ignoreCase = true)) {
                                    try {
                                        val intent = Intent(Intent.ACTION_SENDTO, uri)
                                        viewContext.startActivity(intent)
                                    } catch (_: Exception) {
                                    }
                                    return true
                                }
                                if (uri.scheme.equals("https", ignoreCase = true)) {
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, uri)
                                        viewContext.startActivity(intent)
                                    } catch (_: Exception) {
                                    }
                                    return true
                                }
                                return true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                canGoBack = view?.canGoBack() == true
                            }
                        }
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        @Suppress("DEPRECATION")
                        settings.allowFileAccessFromFileURLs = false
                        @Suppress("DEPRECATION")
                        settings.allowUniversalAccessFromFileURLs = false
                        addJavascriptInterface(
                            WebViewVoiceBridge(
                                onSpeak = { text, rate, token ->
                                    ttsController.speak(text, rate, token)
                                },
                                onStop = {
                                    ttsController.stop()
                                }
                            ),
                            "AndroidVoiceBridge"
                        )
                        loadUrl("file:///android_asset/index.html")
                        webViewRef = this
                    }
                }
            )
        }
    }
}
