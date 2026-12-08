package id.yahida.lms.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.yahida.lms.data.SupabaseRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject

private val ModuleGold = Color(0xFFC7A45A)
private val ModuleNavy = Color(0xFF14233F)

private data class NativeCourse(val id: String, val name: String, val category: String, val grade: String, val materials: List<NativeMaterial>)
private data class NativeMaterial(val id: String, val title: String, val body: String, val video: String, val pdf: String, val pdfPath: String, val position: Int)

@Composable
fun NativeModulesPage(repository: SupabaseRepository, user: SupabaseRepository.User) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var courses by remember { mutableStateOf<List<NativeCourse>>(emptyList()) }
    var doneIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedCourse by remember { mutableStateOf<NativeCourse?>(null) }
    var selectedMaterial by remember { mutableStateOf<NativeMaterial?>(null) }
    var pdfSource by remember { mutableStateOf<String?>(null) }
    var videoSource by remember { mutableStateOf<String?>(null) }
    var videoTitle by remember { mutableStateOf("Video Pembelajaran") }
    var pdfTitle by remember { mutableStateOf("Dokumen Materi") }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        loading = true
        message = null
        try {
            val loaded = coroutineScope {
                val c = async { repository.loadTable("courses") }
                val m = async { repository.loadTable("materi") }
                val p = async { repository.loadTable("progress") }
                Triple(c.await(), m.await(), p.await())
            }
            val courseRows = loaded.first
            val materialRows = loaded.second
            val progressRows = loaded.third
            val allMaterials = (0 until materialRows.length()).map { materialRows.getJSONObject(it) }
            doneIds = (0 until progressRows.length()).mapNotNull { i ->
                progressRows.getJSONObject(i).takeIf { it.optString("user_id") == user.id }?.optString("materi_id")
            }.toSet()
            courses = (0 until courseRows.length()).map { i ->
                val c = courseRows.getJSONObject(i)
                val id = c.optString("id")
                val materials = allMaterials.filter { it.optString("course_id") == id }
                    .sortedBy { it.optInt("pos") }
                    .map { m -> NativeMaterial(m.optString("id"), m.optString("title", "Materi"), m.optString("body"), m.optString("video"), m.optString("pdf"), m.optString("pdf_path"), m.optInt("pos")) }
                NativeCourse(id, c.optString("name", "Mata pelajaran"), c.optString("cat"), c.optString("kelas"), materials)
            }.filter { user.role == "guru" || it.grade.isBlank() || it.grade == user.kelas }
        } catch (e: Exception) { message = e.message ?: "Materi belum dapat dimuat." }
        loading = false
    }
    LaunchedEffect(user.id) { load() }

    if (pdfSource != null) {
        NativePdfViewer(source = pdfSource!!, title = pdfTitle, onClose = { pdfSource = null })
        return
    }
    if (videoSource != null) {
        NativeVideoViewer(source = videoSource!!, title = videoTitle, onClose = { videoSource = null })
        return
    }

    fun openExternal(raw: String) {
        val url = raw.trim()
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            message = "Tautan materi belum berupa alamat web yang valid."
            return
        }
        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: Exception) { message = "Tidak ada aplikasi yang dapat membuka tautan ini." }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Modul Pembelajaran", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Materi disusun bertahap sesuai mata pelajaran dan kelas.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = .65f))
        }
        if (message != null) item { Text(message!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = ModuleGold) }
        if (selectedMaterial != null) {
            val material = selectedMaterial!!
            item {
                TextButton(onClick = { selectedMaterial = null }) { Text("← Kembali ke daftar materi") }
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(material.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (material.body.isNotBlank()) Text(material.body, style = MaterialTheme.typography.bodyLarge)
                        if (material.video.isNotBlank()) {
                            OutlinedButton(onClick = { videoTitle = material.title; videoSource = material.video }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.PlayCircle, null); Spacer(Modifier.width(8.dp)); Text("Putar video pembelajaran")
                            }
                        }
                        if (material.pdf.isNotBlank()) {
                            OutlinedButton(onClick = { pdfTitle = material.title; pdfSource = material.pdf }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Description, null); Spacer(Modifier.width(8.dp)); Text("Baca PDF di aplikasi")
                            }
                        } else if (material.pdfPath.isNotBlank()) {
                            Text("Dokumen ini memakai jalur penyimpanan (pdf_path). Integrasi tautan amannya belum tersedia pada layanan Android.", style = MaterialTheme.typography.bodySmall)
                        }
                        if (user.role != "guru") {
                            val completed = material.id in doneIds
                            Button(
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        try {
                                            repository.markMaterialDone(selectedCourse!!.id, material.id, !completed)
                                            doneIds = if (completed) doneIds - material.id else doneIds + material.id
                                            message = if (completed) "Status materi diperbarui." else "Alhamdulillah, materi ditandai selesai."
                                        } catch (e: Exception) { message = e.message ?: "Progres gagal disimpan." }
                                        busy = false
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (completed) "Batalkan tanda selesai" else "Tandai materi selesai") }
                        }
                    }
                }
            }
        } else if (selectedCourse != null) {
            val course = selectedCourse!!
            item {
                TextButton(onClick = { selectedCourse = null }) { Text("← Kembali ke mata pelajaran") }
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = ModuleNavy)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp)) {
                        Text(course.category.ifBlank { "Mata Pelajaran" }.uppercase(), color = ModuleGold, fontWeight = FontWeight.Bold)
                        Text(course.name, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${course.grade.ifBlank { "Semua kelas" }} • ${course.materials.size} materi", color = Color.White.copy(alpha = .8f))
                    }
                }
            }
            if (course.materials.isEmpty()) item { Text("Belum ada materi untuk mata pelajaran ini.") }
            items(course.materials) { material ->
                val completed = material.id in doneIds
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { selectedMaterial = material },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (completed) Icons.Default.CheckCircle else Icons.Default.MenuBook, null, tint = if (completed) Color(0xFF39845A) else ModuleGold)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(material.title, fontWeight = FontWeight.SemiBold)
                            Text(when { material.video.isNotBlank() -> "Video pembelajaran"; material.pdf.isNotBlank() || material.pdfPath.isNotBlank() -> "Dokumen PDF"; else -> "Bacaan materi" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                        }
                        Text(if (completed) "Selesai" else "Buka", color = if (completed) Color(0xFF39845A) else ModuleGold, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        } else {
            if (!loading && courses.isEmpty()) item { Text("Belum ada mata pelajaran yang tersedia untuk akun ini.") }
            items(courses) { course ->
                val completed = course.materials.count { it.id in doneIds }
                Card(modifier = Modifier.fillMaxWidth().clickable { selectedCourse = course }, shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(course.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${course.category.ifBlank { "Mata pelajaran" }} • ${course.grade.ifBlank { "Semua kelas" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                        LinearProgressIndicator(
                            progress = { if (course.materials.isEmpty()) 0f else completed.toFloat() / course.materials.size },
                            modifier = Modifier.fillMaxWidth(), color = ModuleGold
                        )
                        Text("$completed dari ${course.materials.size} materi selesai", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
