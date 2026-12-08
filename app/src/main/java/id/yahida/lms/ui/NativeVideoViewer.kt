package id.yahida.lms.ui

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.net.URLEncoder

private const val APP_REFERRER = "https://lmsyahida.netlify.app/"

private fun youtubeVideoId(raw: String): String? {
    val patterns = listOf(
        Regex("""youtu\.be/([A-Za-z0-9_-]{11})"""),
        Regex("""youtube\.com/(?:watch\?(?:.*&)?v=|embed/|shorts/|live/)([A-Za-z0-9_-]{11})""")
    )
    return patterns.firstNotNullOfOrNull { it.find(raw.trim())?.groupValues?.getOrNull(1) }
}

private fun loadVideo(webView: WebView, source: String) {
    val url = source.trim()
    val videoId = youtubeVideoId(url)
    if (videoId != null) {
        // YouTube's documented WebView method: send an explicit HTTP Referer
        // identifying this Android application on the top-level player request.
        val embed = "https://www.youtube.com/embed/$videoId?rel=0&playsinline=1&enablejsapi=1&origin=" +
            URLEncoder.encode("https://lmsyahida.netlify.app", "UTF-8")
        val html = """
            <!doctype html><html><head>
            <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
            <style>html,body{margin:0;width:100%;height:100%;background:#000;overflow:hidden} iframe{position:absolute;inset:0;width:100%;height:100%;border:0}</style>
            </head><body><iframe src="$embed" title="Video materi" referrerpolicy="strict-origin-when-cross-origin"
            allow="accelerometer;autoplay;encrypted-media;gyroscope;picture-in-picture;fullscreen" allowfullscreen></iframe></body></html>
        """.trimIndent()
        webView.loadDataWithBaseURL(APP_REFERRER, html, "text/html", "UTF-8", null)
        return
    }

    val driveId = Regex("""drive\.google\.com/(?:file/d/|open\?id=)([A-Za-z0-9_-]+)""").find(url)?.groupValues?.getOrNull(1)
    val vimeoId = Regex("""vimeo\.com/(?:video/)?(\d+)""").find(url)?.groupValues?.getOrNull(1)
    val mediaUrl = when {
        driveId != null -> "https://drive.google.com/file/d/$driveId/preview"
        vimeoId != null -> "https://player.vimeo.com/video/$vimeoId"
        else -> url
    }
    webView.loadUrl(mediaUrl)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NativeVideoViewer(source: String, title: String, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.material3.TextButton(onClick = onClose) { Text("‹ Kembali") }
            Text(
                title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1
            )
        }
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    // Keep WebView on its default hardware-composited path; forcing a hardware layer can detach video overlay surfaces on some devices.
                    setLayerType(android.view.View.LAYER_TYPE_NONE, null)
                    overScrollMode = View.OVER_SCROLL_NEVER
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.javaScriptCanOpenWindowsAutomatically = true
                    settings.loadsImagesAutomatically = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = WebViewClient()
                    webChromeClient = WebChromeClient()
                    tag = source
                    loadVideo(this, source)
                }
            },
            update = { view ->
                if (view.tag != source) {
                    view.tag = source
                    loadVideo(view, source)
                }
            }
        )
    }
}
