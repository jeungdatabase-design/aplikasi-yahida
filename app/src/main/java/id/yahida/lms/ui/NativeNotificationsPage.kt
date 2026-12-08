package id.yahida.lms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.yahida.lms.data.SupabaseRepository
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class NoticeItem(val id: String, val title: String, val detail: String, val route: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
fun NativeNotificationsPage(repository: SupabaseRepository, user: SupabaseRepository.User, onOpen: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var notices by remember { mutableStateOf<List<NoticeItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var readIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("yahida_notice_read", android.content.Context.MODE_PRIVATE)

    fun refresh() {
        scope.launch {
            loading = true; error = null
            try {
                fun objects(a: JSONArray) = (0 until a.length()).map { a.getJSONObject(it) }
                val out = mutableListOf<NoticeItem>()
                if (user.role == "guru" || user.isAdmin) {
                    try {
                        val students = objects(repository.loadTable("profiles")).filter { it.optString("role") == "siswa" && it.optString("status") == "pending" }
                        students.forEach { s -> out += NoticeItem("pending:${s.optString("id")}", "Pendaftaran siswa menunggu", "${s.optString("name", "Siswa")} • Kelas ${s.optString("kelas", "-")}", "data-siswa", Icons.Default.PersonAdd) }
                    } catch (_: Exception) { }
                    try {
                        val submissions = objects(repository.loadTable("submissions"))
                        val ungraded = submissions.filter { it.isNull("grade") || it.optString("grade").isBlank() || it.optString("grade") == "null" }
                        if (ungraded.isNotEmpty()) out += NoticeItem("ungraded", "Pengumpulan tugas perlu dinilai", "${ungraded.size} jawaban siswa menunggu pemeriksaan", "tugas", Icons.Default.Assignment)
                    } catch (_: Exception) { }
                } else {
                    val courses = objects(repository.loadTable("courses"))
                    val ownCourseIds = courses.filter { it.optString("kelas").isBlank() || it.optString("kelas") == user.kelas }.map { it.optString("id") }.toSet()
                    val tasks = objects(repository.loadTable("tasks")).filter { it.optString("course_id") in ownCourseIds }
                    val submissions = objects(repository.loadTable("submissions")).filter { it.optString("user_id") == user.id }
                    val submitted = submissions.map { it.optString("task_id") }.toSet()
                    tasks.filter { it.optString("id") !in submitted }.forEach { t ->
                        val due = t.optString("due")
                        out += NoticeItem("task:${t.optString("id")}", t.optString("title", "Tugas baru"), if (due.isBlank()) "Tugas belum dikumpulkan" else "Batas pengumpulan: $due", "tugas", Icons.Default.Assignment)
                    }
                    val exams = objects(repository.loadTable("exams")).filter { it.optString("course_id") in ownCourseIds }
                    val results = objects(repository.loadTable("results")).filter { it.optString("user_id") == user.id }
                    val doneExams = results.map { it.optString("exam_id") }.toSet()
                    exams.filter { it.optString("id") !in doneExams }.forEach { e ->
                        val open = e.optString("date_open")
                        out += NoticeItem("exam:${e.optString("id")}", e.optString("title", "Ujian tersedia"), if (open.isBlank()) "Periksa jadwal ujian" else "Jadwal: $open", "ujian", Icons.Default.Quiz)
                    }
                }
                try {
                    val announcements = objects(repository.loadTable("announcements"))
                    announcements.sortedByDescending { it.optString("at") }.take(10).forEach { a ->
                        out += NoticeItem("ann:${a.optString("id")}", a.optString("title", "Pengumuman madrasah"), a.optString("body").take(130), "pengumuman", Icons.Default.Campaign)
                    }
                } catch (_: Exception) { }
                notices = out.distinctBy { it.id }
                readIds = prefs.getStringSet("read_${user.id}", emptySet())?.toSet() ?: emptySet()
            } catch (e: Exception) { error = e.message ?: "Notifikasi belum dapat dimuat." }
            loading = false
        }
    }
    LaunchedEffect(user.id) { refresh() }

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Notifikasi", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Informasi tugas, ujian, pengumuman, dan aktivitas akun.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                }
                IconButton(onClick = { refresh() }, enabled = !loading) { Icon(Icons.Default.Refresh, "Muat ulang") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { readIds = notices.map { it.id }.toSet(); prefs.edit().putStringSet("read_${user.id}", readIds).apply() }, label = { Text("Tandai semua dibaca") }, leadingIcon = { Icon(Icons.Default.DoneAll, null) })
                AssistChip(onClick = { refresh() }, label = { Text("Perbarui") }, leadingIcon = { Icon(Icons.Default.Sync, null) })
            }
        }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (error != null) item { Text(error!!, color = MaterialTheme.colorScheme.error); OutlinedButton(onClick = { refresh() }) { Text("Coba lagi") } }
        if (!loading && notices.isEmpty() && error == null) item {
            Card(shape = RoundedCornerShape(18.dp)) { Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.NotificationsNone, null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                Text("Belum ada notifikasi", fontWeight = FontWeight.Bold)
                Text("Informasi terbaru akan muncul di halaman ini.", style = MaterialTheme.typography.bodySmall)
            } }
        }
        items(notices, key = { it.id }) { n ->
            val read = n.id in readIds
            Card(shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = if (read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f))) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(n.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(25.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(n.title, fontWeight = if (read) FontWeight.Medium else FontWeight.Bold)
                        if (n.detail.isNotBlank()) Text(n.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .68f), maxLines = 3)
                        if (!read) Text("BARU", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = {
                        readIds = readIds + n.id
                        prefs.edit().putStringSet("read_${user.id}", readIds).apply()
                        onOpen(n.route)
                    }) { Icon(Icons.Default.ChevronRight, "Buka") }
                }
            }
        }
        item { Text("Catatan: daftar ini disusun dari data LMS yang sudah ada. Notifikasi push di luar aplikasi belum diaktifkan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f)) }
    }
}
