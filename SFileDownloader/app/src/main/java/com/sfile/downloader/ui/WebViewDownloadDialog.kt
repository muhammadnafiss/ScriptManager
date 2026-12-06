package com.sfile.downloader.ui

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.Message
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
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
import com.sfile.downloader.data.SFileItem
import com.sfile.downloader.data.SFileRepository
import com.sfile.downloader.ui.theme.BgDark
import com.sfile.downloader.ui.theme.PrimaryCyan
import com.sfile.downloader.ui.theme.SurfaceDark
import com.sfile.downloader.ui.theme.SurfaceElevated
import com.sfile.downloader.ui.theme.TextPrimary
import com.sfile.downloader.ui.theme.TextSecondary
import java.io.ByteArrayInputStream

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
    // r1226.sfile.co/redirect/... is SFile's smartlink ad redirect
    return path.startsWith("/redirect/") || (host.startsWith("r") && host.endsWith(".sfile.co"))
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
    onDownloadStarted: (downloadId: Long, fileName: String) -> Unit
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
            color = BgDark
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceDark)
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
                            text = "${item.size} • SFile In-App Downloader",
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
                        text = "Tunggu hitungan mundur SFile lalu ketuk tombol 'Unduh File'. File otomatis disimpan ke Download/${SFileRepository.DOWNLOAD_SUBDIR}/",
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
                                        // Route legitimate SFile download popups (e.g. ?auto=1) into mainWebView,
                                        // while discarding external ad/smartlink popups.
                                        val tempWebView = WebView(ctx).apply {
                                            webViewClient = object : WebViewClient() {
                                                override fun shouldOverrideUrlLoading(
                                                    popupView: WebView?,
                                                    request: WebResourceRequest?
                                                ): Boolean {
                                                    val targetUri = request?.url
                                                    if (targetUri != null &&
                                                        !isBlockedAdHost(targetUri.host) &&
                                                        !isSfileRedirectAd(targetUri) &&
                                                        isAllowedNavigationHost(targetUri.host)
                                                    ) {
                                                        mainWebView.loadUrl(targetUri.toString())
                                                    }
                                                    popupView?.destroy()
                                                    return true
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
                                            // Prevent ad redirects to external websites
                                            return true
                                        }
                                        return false
                                    }
                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        // Smoothly scroll the download button into view for convenience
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
                                    val guessedName = sanitizeFileName(
                                        URLUtil.guessFileName(url, contentDisposition, mimeType)
                                            .ifBlank { "${item.title}.zip" }
                                    )
                                    val downloadId = enqueueSystemDownload(
                                        context = ctx,
                                        url = url,
                                        fileName = guessedName,
                                        userAgent = userAgent ?: SFileRepository.USER_AGENT,
                                        referer = this.url ?: item.url,
                                        mimeType = mimeType
                                    )
                                    if (downloadId != null) {
                                        onDownloadStarted(downloadId, guessedName)
                                    }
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
    val cleaned = raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
    return if (cleaned.isEmpty()) "script_file.zip" else cleaned
}

private fun enqueueSystemDownload(
    context: Context,
    url: String,
    fileName: String,
    userAgent: String,
    referer: String,
    mimeType: String?
): Long? {
    return runCatching {
        val cookies = CookieManager.getInstance().getCookie(url)
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            setTitle(fileName)
            setDescription("Mengunduh script dari SFile...")
            if (!mimeType.isNullOrBlank()) {
                setMimeType(mimeType)
            }
            addRequestHeader("User-Agent", userAgent)
            addRequestHeader("Referer", referer)
            if (!cookies.isNullOrBlank()) {
                addRequestHeader("Cookie", cookies)
            }
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
            setDestinationInExternalPublicDir(
                Environment.DIRECTORY_DOWNLOADS,
                "${SFileRepository.DOWNLOAD_SUBDIR}/$fileName"
            )
        }

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = dm.enqueue(request)
        Toast.makeText(
            context,
            "Mengunduh $fileName ke Download/${SFileRepository.DOWNLOAD_SUBDIR}/",
            Toast.LENGTH_LONG
        ).show()
        id
    }.getOrElse { err ->
        Toast.makeText(
            context,
            "Gagal memulai download: ${err.message}",
            Toast.LENGTH_LONG
        ).show()
        null
    }
}
