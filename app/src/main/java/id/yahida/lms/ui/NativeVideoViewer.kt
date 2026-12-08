package id.yahida.lms.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

private data class VideoPage(val baseUrl: String, val html: String)

private fun videoPage(raw: String): VideoPage {
    val url = raw.trim()
    val youtube = Regex("""(?:youtu\.be/|youtube\.com/(?:watch\?(?:.*&)?v=|embed/|shorts/|live/))([A-Za-z0-9_-]{11})""").find(url)?.groupValues?.getOrNull(1)
    val drive = Regex("""drive\.google\.com/(?:file/d/|open\?id=)([A-Za-z0-9_-]+)""").find(url)?.groupValues?.getOrNull(1)
    val vimeo = Regex("""vimeo\.com/(?:video/)?(\d+)""").find(url)?.groupValues?.getOrNull(1)
    val safeUrl = url.replace("&", "&amp;").replace("'", "&#39;").replace("<", "&lt;").replace(">", "&gt;")
    val frame = when {
        youtube != null -> VideoPage("https://www.youtube.com/", "<iframe src='https://www.youtube.com/embed/$youtube?playsinline=1&rel=0&enablejsapi=1&origin=https%3A%2F%2Fwww.youtube.com' referrerpolicy='origin' allow='autoplay; encrypted-media; picture-in-picture; fullscreen' allowfullscreen></iframe>")
        drive != null -> VideoPage("https://drive.google.com/", "<iframe src='https://drive.google.com/file/d/$drive/preview' allow='autoplay' allowfullscreen></iframe>")
        vimeo != null -> VideoPage("https://player.vimeo.com/", "<iframe src='https://player.vimeo.com/video/$vimeo' allow='autoplay; fullscreen; picture-in-picture' allowfullscreen></iframe>")
        else -> VideoPage("https://example.com/", "<video controls playsinline preload='metadata' src='$safeUrl'></video>")
    }
    val html = """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><style>html,body{margin:0;width:100%;height:100%;background:#000}iframe,video{border:0;width:100%;height:100%;object-fit:contain}</style></head><body>${frame.html}</body></html>"""
    return frame.copy(html = html)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NativeVideoViewer(source: String, title: String, onClose: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.TextButton(onClick = onClose) { Text("‹ Kembali") }
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = WebViewClient()
                    webChromeClient = WebChromeClient()
                    val page = videoPage(source)
                    tag = source
                    loadDataWithBaseURL(page.baseUrl, page.html, "text/html", "UTF-8", null)
                }
            },
            update = { view ->
                if (view.tag != source) {
                    view.tag = source
                    val page = videoPage(source)
                    view.loadDataWithBaseURL(page.baseUrl, page.html, "text/html", "UTF-8", null)
                }
            }
        )
        if (source.contains("youtube.com", ignoreCase = true) || source.contains("youtu.be", ignoreCase = true)) {
            androidx.compose.material3.TextButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(source))
                    context.startActivity(intent)
                },
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) { Text("Video tidak tampil? Putar di YouTube") }
        }
    }
}
