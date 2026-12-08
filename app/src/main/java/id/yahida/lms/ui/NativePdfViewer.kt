package id.yahida.lms.ui

import android.graphics.Bitmap
import android.webkit.WebView
import android.webkit.WebViewClient
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun NativePdfViewer(source: String, title: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val driveId = remember(source) {
        Regex("""drive\.google\.com/(?:file/d/|open\?id=)([A-Za-z0-9_-]+)""")
            .find(source)?.groupValues?.getOrNull(1)
    }
    var renderer by remember(source) { mutableStateOf<PdfRenderer?>(null) }
    var descriptor by remember(source) { mutableStateOf<ParcelFileDescriptor?>(null) }
    var error by remember(source) { mutableStateOf<String?>(null) }
    var loading by remember(source) { mutableStateOf(true) }
    var page by remember(source) { mutableIntStateOf(0) }
    var bitmap by remember(source) { mutableStateOf<Bitmap?>(null) }
    val count = renderer?.pageCount ?: 0

    LaunchedEffect(source) {
        if (driveId != null) { loading = false; return@LaunchedEffect }
        try {
            val local = withContext(Dispatchers.IO) {
                val out = File(context.cacheDir, "yahida-${source.hashCode()}.pdf")
                if (!out.exists() || out.length() == 0L) {
                    if (source.startsWith("data:application/pdf;base64,")) {
                        out.writeBytes(Base64.decode(source.substringAfter("base64,"), Base64.DEFAULT))
                    } else {
                        require(source.startsWith("https://") || source.startsWith("http://")) { "Alamat PDF tidak valid." }
                        val connection = (URL(source).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 15000
                            readTimeout = 25000
                            instanceFollowRedirects = true
                        }
                        try {
                            connection.connect()
                            require(connection.responseCode in 200..299) { "PDF tidak dapat diunduh (HTTP ${connection.responseCode})." }
                            connection.inputStream.use { input -> out.outputStream().use { output -> input.copyTo(output) } }
                        } finally { connection.disconnect() }
                    }
                }
                require(out.length() > 5) { "Berkas PDF kosong atau rusak." }
                out
            }
            val pfd = withContext(Dispatchers.IO) { ParcelFileDescriptor.open(local, ParcelFileDescriptor.MODE_READ_ONLY) }
            val pdf = withContext(Dispatchers.IO) { PdfRenderer(pfd) }
            descriptor = pfd
            renderer = pdf
        } catch (e: Exception) { error = e.message ?: "PDF gagal dibuka." }
        finally { loading = false }
    }

    LaunchedEffect(renderer, page) {
        val pdf = renderer ?: return@LaunchedEffect
        try {
            bitmap = withContext(Dispatchers.IO) {
                val p = pdf.openPage(page)
                try {
                    val width = 1400
                    val height = (width.toFloat() * p.height / p.width).toInt().coerceAtLeast(1)
                    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                        p.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                } finally { p.close() }
            }
        } catch (e: Exception) { error = e.message ?: "Halaman PDF gagal ditampilkan." }
    }

    DisposableEffect(source) {
        onDispose {
            try { renderer?.close() } catch (_: Exception) {}
            try { descriptor?.close() } catch (_: Exception) {}
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("‹ Kembali") }
            Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (count > 0) Text("${page + 1}/$count", style = MaterialTheme.typography.labelMedium)
        }
        when {
            driveId != null -> {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            webViewClient = WebViewClient()
                            loadUrl("https://drive.google.com/file/d/$driveId/preview")
                        }
                    }
                )
            }
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { Text(error!!, color = MaterialTheme.colorScheme.error) }
            bitmap != null -> {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    item { Image(bitmap!!.asImageBitmap(), contentDescription = "Halaman PDF", modifier = Modifier.fillMaxWidth().padding(8.dp)) }
                }
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    OutlinedButton(onClick = { if (page > 0) page-- }, enabled = page > 0) { Text("Sebelumnya") }
                    Button(onClick = { if (page + 1 < count) page++ }, enabled = page + 1 < count) { Text("Berikutnya") }
                }
            }
        }
    }
}
