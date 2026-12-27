package com.novastream.iptv.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.novastream.iptv.ui.MainViewModel
import com.novastream.iptv.ui.components.FocusableChip
import com.novastream.iptv.ui.i18n.LocalStrings
import com.novastream.iptv.ui.theme.NovaColors
import java.net.URLEncoder

private const val YOUTUBE_MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit = {}
) {
    val strings = LocalStrings.current
    val forcePaused by viewModel.youtubeForcePaused.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    fun loadUrl(url: String) {
        pageError = null
        webViewRef?.loadUrl(url)
    }

    fun performSearch(query: String) {
        if (query.isBlank()) return
        val enc = URLEncoder.encode(query.trim(), "UTF-8")
        loadUrl("https://m.youtube.com/results?search_query=$enc")
    }

    // Automatically pause/mute YouTube immediately when Prayer / Adhan time triggers!
    LaunchedEffect(forcePaused) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (forcePaused) {
            wv.evaluateJavascript(
                "document.querySelectorAll('video, audio').forEach(v => { v.pause(); v.muted = true; });",
                null
            )
            wv.onPause()
        } else {
            wv.onResume()
            wv.evaluateJavascript(
                "document.querySelectorAll('video, audio').forEach(v => { v.muted = false; });",
                null
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                onPause()
                destroy()
            }
            webViewRef = null
        }
    }

    BackHandler(enabled = customFullscreenView != null || webViewRef?.canGoBack() == true) {
        if (customFullscreenView != null) {
            customViewCallback?.onCustomViewHidden()
            customFullscreenView = null
            customViewCallback = null
        } else {
            webViewRef?.goBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.Background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact YouTube Search & Quick Shortcuts Bar (hidden when video is fullscreen)
            if (customFullscreenView == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NovaColors.Surface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = {
                            if (webViewRef?.canGoBack() == true) {
                                webViewRef?.goBack()
                            } else {
                                onNavigateBack()
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.youtubeBack, tint = NovaColors.TextPrimary)
                        }
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(strings.youtubeSearchHint, color = NovaColors.TextSecondary) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = NovaColors.AccentRed) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { performSearch(searchQuery) }),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NovaColors.AccentRed,
                                unfocusedBorderColor = NovaColors.BorderSubtle,
                                focusedContainerColor = NovaColors.SurfaceElevated,
                                unfocusedContainerColor = NovaColors.Background,
                                focusedTextColor = NovaColors.TextPrimary,
                                unfocusedTextColor = NovaColors.TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            pageError = null
                            webViewRef?.reload()
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = strings.youtubeReload, tint = NovaColors.TextPrimary)
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FocusableChip(
                                label = strings.youtubeHome,
                                selected = false,
                                onClick = { loadUrl("https://m.youtube.com") }
                            )
                        }
                        item {
                            FocusableChip(
                                label = strings.youtubeQuran,
                                selected = false,
                                onClick = { performSearch("القرآن الكريم بث مباشر") }
                            )
                        }
                        item {
                            FocusableChip(
                                label = strings.youtubeNews,
                                selected = false,
                                onClick = { performSearch("اخبار مباشر") }
                            )
                        }
                        item {
                            FocusableChip(
                                label = strings.youtubeSports,
                                selected = false,
                                onClick = { performSearch("ملخص مباريات اليوم") }
                            )
                        }
                    }
                }

                if (isLoading && loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = NovaColors.AccentRed,
                        trackColor = NovaColors.Surface
                    )
                }

                if (pageError != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NovaColors.AccentRed.copy(alpha = 0.2f))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = pageError!!,
                            color = NovaColors.AccentRed,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Embedded YouTube WebView with Chrome UA, Cookies, Hardware Accel & intent:// interception
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(android.graphics.Color.BLACK)
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)

                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            builtInZoomControls = false
                            displayZoomControls = false
                            javaScriptCanOpenWindowsAutomatically = false
                            setSupportMultipleWindows(false)
                            cacheMode = WebSettings.LOAD_DEFAULT
                            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            userAgentString = YOUTUBE_MOBILE_UA
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return false
                                val scheme = uri.scheme?.lowercase().orEmpty()
                                // Keep normal web navigation inside the WebView
                                if (scheme == "http" || scheme == "https") {
                                    return false
                                }
                                // Block intent://, vnd.youtube:, market:// redirects that cause ERR_UNKNOWN_URL_SCHEME
                                val fallback = uri.getQueryParameter("browser_fallback_url")
                                if (!fallback.isNullOrBlank() && fallback.startsWith("http")) {
                                    view?.loadUrl(fallback)
                                }
                                return true
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                isLoading = true
                                pageError = null
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    isLoading = false
                                    pageError = error?.description?.toString() ?: "Failed to load YouTube"
                                }
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                                if (newProgress >= 100) isLoading = false
                            }

                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                customFullscreenView = view
                                customViewCallback = callback
                            }

                            override fun onHideCustomView() {
                                customFullscreenView = null
                                customViewCallback = null
                            }
                        }

                        loadUrl("https://m.youtube.com")
                        webViewRef = this
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }

        // Fullscreen HTML5 Video Container
        if (customFullscreenView != null) {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        customFullscreenView?.let { v ->
                            (v.parent as? ViewGroup)?.removeView(v)
                            addView(
                                v,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            )
        }
    }
}
