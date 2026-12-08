package id.yahida.lms.ui

import android.annotation.SuppressLint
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
import androidx.compose.ui.viewinterop.AndroidView
import java.net.URLEncoder

private fun videoEmbedUrl(raw: String): String {
    val url = raw.trim()
    val youtube = Regex("""(?:youtu\.be/|youtube\.com/(?:watch\?v=|embed/|shorts/|live/))([A-Za-z0-9_-]{11})""")
        .find(url)?.groupValues?.getOrNull(1)
    if (youtube != null) return "https://www.youtube.com/embed/$youtube?playsinline=1&rel=0"
    val drive = Regex("""drive\.google\.com/(?:file/d/|open\?id=)([A-Za-z0-9_-]+)""")
        .find(url)?.groupValues?.getOrNull(1)
    if (drive != null) return "https://drive.google.com/file/d/$drive/preview"
    val safe = URLEncoder.encode(url, "UTF-8")
    return "data:text/html;charset=utf-8," + URLEncoder.encode(
        "<!doctype html><html><meta name='viewport' content='width=device-width,initial-scale=1'><body style='margin:0;background:#000'><video controls playsinline style='width:100%;height:100vh' src='$url'></video></body></html>",
        "UTF-8"
    ).replace("+", "%20")
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NativeVideoViewer(source: String, title: String, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButtonCompat(onClose)
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    webViewClient = WebViewClient()
                    webChromeClient = WebChromeClient()
                    loadUrl(videoEmbedUrl(source))
                }
            },
            update = { view -> if (view.tag != source) { view.tag = source; view.loadUrl(videoEmbedUrl(source)) } }
        )
    }
}

@Composable
private fun TextButtonCompat(onClick: () -> Unit) {
    androidx.compose.material3.TextButton(onClick = onClick) { Text("‹ Kembali") }
}
