package com.example.ui.voxel

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Hardened embedded WebView hosting self-contained Gemini-generated HTML/Three.js voxel scenes.
 * Disables local file/content access and prevents parent ScrollViews from stealing orbit gestures.
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun VoxelWebViewPreview(
    html: String,
    autoRotate: Boolean,
    resetNonce: Int,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedHtml by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(autoRotate, webViewRef) {
        webViewRef?.evaluateJavascript(
            "window.__PIXELDECK__ && window.__PIXELDECK__.setAutoRotate($autoRotate);",
            null
        )
    }

    LaunchedEffect(resetNonce, webViewRef) {
        if (resetNonce > 0) {
            webViewRef?.evaluateJavascript(
                "window.__PIXELDECK__ && window.__PIXELDECK__.resetCamera();",
                null
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(android.graphics.Color.parseColor("#0E1014"))
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    cacheMode = WebSettings.LOAD_DEFAULT
                    builtInZoomControls = false
                    displayZoomControls = false
                }
                setOnTouchListener { v, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                    false
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        view?.evaluateJavascript(
                            "window.__PIXELDECK__ && window.__PIXELDECK__.setAutoRotate($autoRotate);",
                            null
                        )
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                            onError(consoleMessage.message())
                        }
                        return true
                    }
                }
                webViewRef = this
            }
        },
        update = { webView ->
            webViewRef = webView
            if (lastLoadedHtml != html) {
                lastLoadedHtml = html
                onError(null)
                webView.loadDataWithBaseURL(
                    "https://pixeldeck.local/",
                    html,
                    "text/html",
                    "UTF-8",
                    null
                )
            }
        }
    )
}
