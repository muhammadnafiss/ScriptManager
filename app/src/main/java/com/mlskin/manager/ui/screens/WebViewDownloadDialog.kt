package com.mlskin.manager.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mlskin.manager.data.SFileItem
import com.mlskin.manager.data.SFileRepository
import com.mlskin.manager.ui.theme.BgObsidian
import com.mlskin.manager.ui.theme.PrimaryCyan
import com.mlskin.manager.ui.theme.SurfaceCard
import com.mlskin.manager.ui.theme.SurfaceElevated
import com.mlskin.manager.ui.theme.TextPrimary
import com.mlskin.manager.ui.theme.TextSecondary
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean

private val BLOCKED_AD_HOSTS = listOf(
    "wingsmob.com",
    "grop.net",
    "sowve.com",
    "googlesyndication.com",
    "doubleclick.net",
    "googleadservices.com",
    "popads.net",
    "popcash.net",
    "propellerads.com",
    "adsterra.com",
    "highcpmgate.com",
    "profitablegate.com",
    "exoclick.com",
    "juicyads.com"
)

private fun isBlockedAdHost(host: String?): Boolean {
    if (host.isNullOrBlank()) return false
    val lower = host.lowercase()
    return BLOCKED_AD_HOSTS.any { lower == it || lower.endsWith(".$it") }
}

private fun isSfileRedirectAd(uri: Uri): Boolean {
    val host = uri.host?.lowercase().orEmpty()
    val path = uri.path?.lowercase().orEmpty()
    return path.startsWith("/redirect/") || (host.startsWith("r") && host.endsWith(".sfile.co"))
}

private fun isDirectFileDownloadUrl(uri: Uri): Boolean {
    val host = uri.host?.lowercase().orEmpty()
    val path = uri.path?.lowercase().orEmpty()
    // Direct SFile file server URL (e.g. https://download5026.sfile.co/downloadfile/...)
    return (host.startsWith("download") && host.endsWith(".sfile.co") && path.startsWith("/downloadfile/")) ||
        (path.contains("/download/") && (path.endsWith(".zip") || path.contains(".zip&")))
}

private fun mergeCookies(targetUrl: String): String? {
    val cm = CookieManager.getInstance()
    val c1 = cm.getCookie(targetUrl).orEmpty()
    val c2 = cm.getCookie("https://sfile.co").orEmpty()
    val merged = LinkedHashMap<String, String>()
    listOf(c2, c1).forEach { raw ->
        raw.split(";").forEach { part ->
            val trimmed = part.trim()
            val eq = trimmed.indexOf('=')
            if (eq > 0) {
                merged[trimmed.substring(0, eq).trim()] = trimmed
            }
        }
    }
    return merged.values.joinToString("; ").ifBlank { null }
}
private fun isAllowedNavigationHost(host: String?): Boolean {
    if (host.isNullOrBlank()) return false
    val lower = host.lowercase()
    return lower == "sfile.co" ||
        lower.endsWith(".sfile.co") ||
        lower == "sfile.mobi" ||
        lower.endsWith(".sfile.mobi") ||
        lower.contains("cloudflare.com")
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewDownloadDialog(
    item: SFileItem,
    onDismiss: () -> Unit,
    onStartDirectDownload: (
        url: String,
        fileName: String,
        userAgent: String,
        referer: String,
        cookies: String?
    ) -> Unit
) {
    val context = LocalContext.current
    var loadProgress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = BgObsidian
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceCard)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup",
                            tint = TextPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.size} • SFile Direct Downloader",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = { webViewRef?.reload() }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Muat ulang",
                            tint = TextSecondary
                        )
                    }
                    IconButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInBrowser,
                            contentDescription = "Buka di Browser",
                            tint = PrimaryCyan
                        )
                    }
                }

                if (loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = PrimaryCyan,
                        trackColor = SurfaceElevated
                    )
                }

                // Helper banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = PrimaryCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Tunggu hitungan mundur SFile lalu ketuk 'Unduh File'. Unduhan langsung berjalan cepat di tab Unduhan.",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }

                // WebView
                Box(modifier = Modifier.weight(1f)) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val downloadTriggered = AtomicBoolean(false)
                            WebView(ctx).apply {
                                webViewRef = this
                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    builtInZoomControls = false
                                    setSupportMultipleWindows(true)
                                    javaScriptCanOpenWindowsAutomatically = true
                                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    userAgentString = SFileRepository.USER_AGENT
                                }

                                val mainWebView = this

                                fun routePopupUrl(popupView: WebView?, rawUrl: String?, handled: AtomicBoolean) {
                                    if (rawUrl.isNullOrBlank()) return
                                    if (!handled.compareAndSet(false, true)) return
                                    val targetUri = runCatching { Uri.parse(rawUrl) }.getOrNull()
                                    if (targetUri != null &&
                                        !isBlockedAdHost(targetUri.host) &&
                                        !isSfileRedirectAd(targetUri) &&
                                        isAllowedNavigationHost(targetUri.host)
                                    ) {
                                        mainWebView.post {
                                            mainWebView.loadUrl(rawUrl)
                                        }
                                    }
                                    popupView?.post {
                                        popupView.stopLoading()
                                        popupView.destroy()
                                    }
                                }

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress
                                    }

                                    override fun onCreateWindow(
                                        view: WebView?,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: Message?
                                    ): Boolean {
                                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                        val handled = AtomicBoolean(false)
                                        // Android WebView fires onPageStarted (not always shouldOverrideUrlLoading)
                                        // for initial window.open() loads, so intercept both!
                                        val tempWebView = WebView(ctx).apply {
                                            webViewClient = object : WebViewClient() {
                                                override fun shouldOverrideUrlLoading(
                                                    popupView: WebView?,
                                                    request: WebResourceRequest?
                                                ): Boolean {
                                                    routePopupUrl(popupView, request?.url?.toString(), handled)
                                                    return true
                                                }

                                                override fun onPageStarted(
                                                    popupView: WebView?,
                                                    url: String?,
                                                    favicon: Bitmap?
                                                ) {
                                                    routePopupUrl(popupView, url, handled)
                                                }
                                            }
                                        }
                                        transport.webView = tempWebView
                                        resultMsg.sendToTarget()
                                        return true
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun shouldInterceptRequest(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): WebResourceResponse? {
                                        val host = request?.url?.host
                                        if (isBlockedAdHost(host)) {
                                            return WebResourceResponse(
                                                "text/plain",
                                                "utf-8",
                                                ByteArrayInputStream(ByteArray(0))
                                            )
                                        }
                                        return super.shouldInterceptRequest(view, request)
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val uri = request?.url ?: return false
                                        val host = uri.host
                                        if (isBlockedAdHost(host) || isSfileRedirectAd(uri)) {
                                            return true
                                        }
                                        if (!isAllowedNavigationHost(host)) {
                                            return true
                                        }
                                        // Intercept direct file download URL BEFORE WebView opens a competing socket!
                                        if (isDirectFileDownloadUrl(uri)) {
                                            if (downloadTriggered.compareAndSet(false, true)) {
                                                val rawUrl = uri.toString()
                                                val guessedName = sanitizeFileName(
                                                    URLUtil.guessFileName(rawUrl, null, "application/zip")
                                                        .ifBlank { "${item.title}.zip" }
                                                )
                                                val finalName = if (!guessedName.contains('.')) "$guessedName.zip" else guessedName
                                                onStartDirectDownload(
                                                    rawUrl,
                                                    finalName,
                                                    SFileRepository.USER_AGENT,
                                                    view?.url ?: item.url,
                                                    mergeCookies(rawUrl)
                                                )
                                            }
                                            return true
                                        }
                                        return false
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        view?.evaluateJavascript(
                                            """
                                            (function() {
                                                var el = document.getElementById('download') || document.querySelector('a[href*="/download/"]');
                                                if (el && el.scrollIntoView) {
                                                    el.scrollIntoView({ behavior: 'smooth', block: 'center' });
                                                }
                                            })();
                                            """.trimIndent(),
                                            null
                                        )
                                    }
                                }

                                setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                                    if (!downloadTriggered.compareAndSet(false, true)) return@setDownloadListener
                                    // Immediately release WebView's socket so SFile's per-token connection slot is free
                                    this.stopLoading()
                                    val guessedName = sanitizeFileName(
                                        URLUtil.guessFileName(url, contentDisposition, mimeType)
                                            .ifBlank { "${item.title}.zip" }
                                    )
                                    val finalName = if (!guessedName.contains('.')) "$guessedName.zip" else guessedName
                                    onStartDirectDownload(
                                        url,
                                        finalName,
                                        userAgent ?: SFileRepository.USER_AGENT,
                                        this.url ?: item.url,
                                        mergeCookies(url)
                                    )
                                }

                                loadUrl(item.url)
                            }
                        }
                    )
                }
            }
        }
    }
}

private fun sanitizeFileName(raw: String): String {
    val withoutQuery = raw
        .substringBefore('?')
        .substringBefore('&')
    val cleaned = withoutQuery
        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        .trim()
    return if (cleaned.isEmpty()) "script_file.zip" else cleaned
}
