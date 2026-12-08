package id.yahida.lms.ui

import android.graphics.Bitmap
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
    var file by remember(source) { mutableStateOf<File?>(null) }
    var error by remember(source) { mutableStateOf<String?>(null) }
    var loading by remember(source) { mutableStateOf(true) }
    var page by remember(source) { mutableIntStateOf(0) }
    var pageCount by remember(source) { mutableIntStateOf(0) }
    var bitmap by remember(source) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(source) {
        try {
            file = withContext(Dispatchers.IO) {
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
            val pfd = withContext(Dispatchers.IO) { ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY) }
            val renderer = withContext(Dispatchers.IO) { PdfRenderer(pfd) }
            pageCount = renderer.pageCount
            fun renderPage(index: Int): Bitmap {
                val p = renderer.openPage(index)
                val width = 1200
                val height = (width.toFloat() * p.height / p.width).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                p.close()
                return bmp
            }
            bitmap = withContext(Dispatchers.IO) { renderPage(0) }
            // Keep renderer alive only while this viewer is composed.
            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot { }
            while (true) {
                kotlinx.coroutines.delay(300000)
            }
        } catch (e: Exception) { error = e.message ?: "PDF gagal dibuka." }
        finally { loading = false }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("‹ Kembali") }
            Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (pageCount > 0) Text("${page + 1}/$pageCount", style = MaterialTheme.typography.labelMedium)
        }
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { Text(error!!, color = MaterialTheme.colorScheme.error) }
            bitmap != null -> {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    item { Image(bitmap!!.asImageBitmap(), contentDescription = "Halaman PDF", modifier = Modifier.fillMaxWidth().padding(8.dp)) }
                }
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    OutlinedButton(onClick = { if (page > 0) page-- }, enabled = page > 0) { Text("Sebelumnya") }
                    Button(onClick = { if (page + 1 < pageCount) page++ }, enabled = page + 1 < pageCount) { Text("Berikutnya") }
                }
            }
        }
    }
}
