package id.yahida.lms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.yahida.lms.data.SupabaseRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun NativeTeachingPage(repository: SupabaseRepository, user: SupabaseRepository.User) {
    var courses by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var materials by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var tasks by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var tab by remember { mutableStateOf("Mapel") }
    var selectedCourse by remember { mutableStateOf("Semua") }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var editCourse by remember { mutableStateOf<JSONObject?>(null) }
    var editMaterial by remember { mutableStateOf<JSONObject?>(null) }
    var editTask by remember { mutableStateOf<JSONObject?>(null) }
    var deleteTarget by remember { mutableStateOf<Pair<String, JSONObject>?>(null) }
    val scope = rememberCoroutineScope()

    fun refresh() {
        scope.launch {
            loading = true
            try {
                fun list(a: JSONArray) = (0 until a.length()).map { a.getJSONObject(it) }
                val loaded = coroutineScope {
                    val c = async { repository.loadTable("courses") }
                    val m = async { repository.loadTable("materi") }
                    val t = async { repository.loadTable("tasks") }
                    Triple(c.await(), m.await(), t.await())
                }
                courses = list(loaded.first)
                materials = list(loaded.second).sortedBy { it.optInt("pos") }
                tasks = list(loaded.third)
                if (selectedCourse != "Semua" && courses.none { it.optString("id") == selectedCourse }) selectedCourse = "Semua"
                notice = null
            } catch (e: Exception) { notice = e.message ?: "Data pembelajaran gagal dimuat." }
            loading = false
        }
    }
    LaunchedEffect(user.id) { refresh() }

    val visibleMaterials = materials.filter { selectedCourse == "Semua" || it.optString("course_id") == selectedCourse }
    val visibleTasks = tasks.filter { selectedCourse == "Semua" || it.optString("course_id") == selectedCourse }
    fun courseName(id: String) = courses.firstOrNull { it.optString("id") == id }?.optString("name") ?: "Mata pelajaran"

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        item {
            Text("Kelola Pembelajaran", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Atur mata pelajaran, materi, dan tugas siswa", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("Mapel", "Materi", "Tugas").forEach { value -> FilterChip(selected = tab == value, onClick = { tab = value }, label = { Text(value) }) }
            }
        }
        if (tab != "Mapel") item {
            var menu by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) { Text(if (selectedCourse == "Semua") "Semua mata pelajaran" else courseName(selectedCourse)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Semua mata pelajaran") }, onClick = { selectedCourse = "Semua"; menu = false })
                    courses.forEach { c -> DropdownMenuItem(text = { Text("${c.optString("name")} (${c.optString("kelas")})") }, onClick = { selectedCourse = c.optString("id"); menu = false }) }
                }
            }
        }
        item {
            Button(onClick = {
                when (tab) {
                    "Mapel" -> editCourse = JSONObject()
                    "Materi" -> { if (courses.isEmpty()) notice = "Tambahkan mata pelajaran terlebih dahulu." else editMaterial = JSONObject().put("course_id", if (selectedCourse == "Semua") courses.first().optString("id") else selectedCourse).put("pos", (materials.filter { it.optString("course_id") == (if (selectedCourse == "Semua") courses.first().optString("id") else selectedCourse) }.maxOfOrNull { it.optInt("pos") } ?: -1) + 1) }
                    else -> { if (courses.isEmpty()) notice = "Tambahkan mata pelajaran terlebih dahulu." else editTask = JSONObject().put("course_id", if (selectedCourse == "Semua") courses.first().optString("id") else selectedCourse).put("due", java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(java.util.Date())).put("late", false) }
                }
            }, modifier = Modifier.fillMaxWidth(), enabled = !busy) { Text(if (tab == "Mapel") "+ Tambah mata pelajaran" else if (tab == "Materi") "+ Tambah materi" else "+ Buat tugas") }
        }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (notice != null) item { Text(notice!!, color = MaterialTheme.colorScheme.error) }
        when (tab) {
            "Mapel" -> {
                if (!loading && courses.isEmpty()) item { Text("Belum ada mata pelajaran.") }
                items(courses, key = { it.optString("id") }) { c ->
                    Card(shape = RoundedCornerShape(15.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(c.optString("name"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("${c.optString("cat")} • Kelas ${c.optString("kelas")} • ${materials.count { it.optString("course_id") == c.optString("id") }} materi", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { editCourse = c }, modifier = Modifier.weight(1f)) { Text("Edit") }
                                OutlinedButton(onClick = { deleteTarget = "course" to c }, modifier = Modifier.weight(1f), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Hapus") }
                            }
                        }
                    }
                }
            }
            "Materi" -> {
                if (!loading && visibleMaterials.isEmpty()) item { Text("Belum ada materi pada mata pelajaran ini.") }
                items(visibleMaterials, key = { it.optString("id") }) { m ->
                    Card(shape = RoundedCornerShape(15.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(m.optString("title"), fontWeight = FontWeight.Bold)
                            Text(courseName(m.optString("course_id")), style = MaterialTheme.typography.bodySmall)
                            Text(listOf(if (m.optString("video").isNotBlank()) "Video" else "", if (m.optString("pdf").isNotBlank()) "PDF" else "", if (m.optString("body").isNotBlank()) "Teks" else "").filter { it.isNotBlank() }.joinToString(" • "), style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { editMaterial = m }, modifier = Modifier.weight(1f)) { Text("Edit") }
                                OutlinedButton(onClick = { deleteTarget = "material" to m }, modifier = Modifier.weight(1f), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Hapus") }
                            }
                        }
                    }
                }
            }
            else -> {
                if (!loading && visibleTasks.isEmpty()) item { Text("Belum ada tugas.") }
                items(visibleTasks, key = { it.optString("id") }) { t ->
                    Card(shape = RoundedCornerShape(15.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(t.optString("title"), fontWeight = FontWeight.Bold)
                            Text("${courseName(t.optString("course_id"))} • Tenggat ${t.optString("due")}", style = MaterialTheme.typography.bodySmall)
                            Text(if (t.optBoolean("late")) "Pengumpulan terlambat diizinkan" else "Pengumpulan terlambat ditutup", style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { editTask = t }, modifier = Modifier.weight(1f)) { Text("Edit") }
                                OutlinedButton(onClick = { deleteTarget = "task" to t }, modifier = Modifier.weight(1f), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Hapus") }
                            }
                        }
                    }
                }
            }
        }
    }

    editCourse?.let { existing -> CourseEditorDialog(existing, busy, onDismiss = { editCourse = null }) { name, cat, cls ->
        scope.launch { busy = true; try { repository.saveCourse(existing.optString("id").takeIf { it.isNotBlank() }, name, cat, cls); editCourse = null; notice = "Mata pelajaran tersimpan."; refresh() } catch (e: Exception) { notice = e.message }; busy = false }
    } }
    editMaterial?.let { existing -> MaterialEditorDialog(existing, courses, busy, onDismiss = { editMaterial = null }) { course, title, body, video, pdf ->
        scope.launch { busy = true; try {
            require(video.isBlank() || video.startsWith("https://") || video.startsWith("http://")) { "Link video harus diawali http:// atau https://." }
            require(pdf.isBlank() || pdf.startsWith("https://") || pdf.startsWith("http://")) { "Link PDF harus diawali http:// atau https://." }
            val id = existing.optString("id").takeIf { it.isNotBlank() }
            val pos = existing.optInt("pos", (materials.filter { it.optString("course_id") == course }.maxOfOrNull { it.optInt("pos") } ?: -1) + 1)
            repository.saveMaterial(id, course, title, body, video, pdf, pos); editMaterial = null; notice = "Materi tersimpan."; refresh()
        } catch (e: Exception) { notice = e.message }; busy = false }
    } }
    editTask?.let { existing -> TaskEditorDialog(existing, courses, busy, onDismiss = { editTask = null }) { title, course, due, desc, late ->
        scope.launch { busy = true; try { repository.saveTask(existing.optString("id").takeIf { it.isNotBlank() }, title, course, due, desc, late); editTask = null; notice = "Tugas tersimpan."; refresh() } catch (e: Exception) { notice = e.message }; busy = false }
    } }
    deleteTarget?.let { (kind, row) ->
        val label = when (kind) { "course" -> "mata pelajaran"; "material" -> "materi"; else -> "tugas" }
        AlertDialog(onDismissRequest = { deleteTarget = null }, title = { Text("Hapus $label?") }, text = { Text("${row.optString(if (kind == "course") "name" else "title")} akan dihapus. Pastikan tidak ada data penting yang masih diperlukan.") },
            confirmButton = { Button(onClick = { deleteTarget = null; scope.launch { busy = true; try {
                when (kind) { "course" -> repository.deleteCourse(row.optString("id")); "material" -> repository.deleteMaterial(row.optString("id")); else -> repository.deleteTask(row.optString("id")) }
                notice = "$label berhasil dihapus."; refresh()
            } catch (e: Exception) { notice = e.message }; busy = false } }, enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Hapus") } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Batal") } })
    }
}

@Composable private fun CourseEditorDialog(row: JSONObject, busy: Boolean, onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var name by remember(row) { mutableStateOf(row.optString("name")) }; var cat by remember(row) { mutableStateOf(row.optString("cat", "Agama").ifBlank { "Agama" }) }; var cls by remember(row) { mutableStateOf(row.optString("kelas", "VIII").ifBlank { "VIII" }) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (row.has("id")) "Edit mata pelajaran" else "Tambah mata pelajaran") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Nama mata pelajaran") }, singleLine = true)
            Text("Kategori", fontWeight = FontWeight.SemiBold); Row { listOf("Agama", "Bahasa", "Umum").forEach { FilterChip(cat == it, { cat = it }, label = { Text(it) }) } }
            Text("Kelas", fontWeight = FontWeight.SemiBold); Row { listOf("VII", "VIII", "IX").forEach { FilterChip(cls == it, { cls = it }, label = { Text(it) }) } }
        }
    }, confirmButton = { Button(onClick = { onSave(name, cat, cls) }, enabled = !busy && name.isNotBlank()) { Text("Simpan") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } })
}

@Composable private fun MaterialEditorDialog(row: JSONObject, courses: List<JSONObject>, busy: Boolean, onDismiss: () -> Unit, onSave: (String, String, String, String, String) -> Unit) {
    var course by remember(row) { mutableStateOf(row.optString("course_id").ifBlank { courses.firstOrNull()?.optString("id").orEmpty() }) }
    var title by remember(row) { mutableStateOf(row.optString("title")) }; var body by remember(row) { mutableStateOf(row.optString("body")) }; var video by remember(row) { mutableStateOf(row.optString("video")) }; var pdf by remember(row) { mutableStateOf(row.optString("pdf")) }; var menu by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (row.has("id")) "Edit materi" else "Tambah materi") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box { OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) { Text(courses.firstOrNull { it.optString("id") == course }?.optString("name") ?: "Pilih mapel") }; DropdownMenu(menu, { menu = false }) { courses.forEach { c -> DropdownMenuItem(text = { Text("${c.optString("name")} (${c.optString("kelas")})") }, onClick = { course = c.optString("id"); menu = false }) } } }
            OutlinedTextField(title, { title = it }, label = { Text("Judul materi") }, singleLine = true)
            OutlinedTextField(video, { video = it }, label = { Text("Link video (opsional)") }, singleLine = true)
            OutlinedTextField(pdf, { pdf = it }, label = { Text("Link PDF (opsional)") }, singleLine = true)
            OutlinedTextField(body, { body = it }, label = { Text("Isi / penjelasan materi") }, minLines = 3)
        }
    }, confirmButton = { Button(onClick = { onSave(course, title, body, video, pdf) }, enabled = !busy && title.isNotBlank() && course.isNotBlank() && (body.isNotBlank() || video.isNotBlank() || pdf.isNotBlank())) { Text("Simpan") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } })
}

@Composable private fun TaskEditorDialog(row: JSONObject, courses: List<JSONObject>, busy: Boolean, onDismiss: () -> Unit, onSave: (String, String, String, String, Boolean) -> Unit) {
    var title by remember(row) { mutableStateOf(row.optString("title")) }; var course by remember(row) { mutableStateOf(row.optString("course_id").ifBlank { courses.firstOrNull()?.optString("id").orEmpty() }) }; var due by remember(row) { mutableStateOf(row.optString("due").ifBlank { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(java.util.Date()) }) }; var desc by remember(row) { mutableStateOf(row.optString("descr")) }; var late by remember(row) { mutableStateOf(row.optBoolean("late")) }; var menu by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (row.has("id")) "Edit tugas" else "Buat tugas") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("Judul tugas") }, singleLine = true)
            Box { OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) { Text(courses.firstOrNull { it.optString("id") == course }?.optString("name") ?: "Pilih mapel") }; DropdownMenu(menu, { menu = false }) { courses.forEach { c -> DropdownMenuItem(text = { Text("${c.optString("name")} (${c.optString("kelas")})") }, onClick = { course = c.optString("id"); menu = false }) } } }
            OutlinedTextField(due, { due = it }, label = { Text("Tenggat (YYYY-MM-DD)") }, singleLine = true)
            OutlinedTextField(desc, { desc = it }, label = { Text("Petunjuk tugas") }, minLines = 3)
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(late, { late = it }); Text("Izinkan pengumpulan terlambat") }
        }
    }, confirmButton = { Button(onClick = { onSave(title, course, due, desc, late) }, enabled = !busy && title.isNotBlank() && course.isNotBlank() && due.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && desc.isNotBlank()) { Text("Simpan") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } })
}
