package id.yahida.lms.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.yahida.lms.data.SupabaseRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

private val TaskGold = Color(0xFFC7A45A)

private data class NativeTask(val id: String, val title: String, val courseId: String, val due: String, val description: String, val late: Boolean)
private data class NativeSubmission(val id: String, val taskId: String, val userId: String, val text: String, val grade: String, val feedback: String, val submittedAt: String)

@Composable
fun NativeTasksPage(repository: SupabaseRepository, user: SupabaseRepository.User) {
    val scope = rememberCoroutineScope()
    var tasks by remember { mutableStateOf<List<NativeTask>>(emptyList()) }
    var submissions by remember { mutableStateOf<List<NativeSubmission>>(emptyList()) }
    var courses by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var selected by remember { mutableStateOf<NativeTask?>(null) }
    var answer by remember { mutableStateOf("") }
    var attachmentMarker by remember { mutableStateOf("") }
    var attachmentName by remember { mutableStateOf<String?>(null) }
    var grade by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            busy = true
            notice = null
            try {
                val details = readPickedDocument(context, uri)
                attachmentMarker = repository.uploadTaskAttachment(details.first, details.second, details.third)
                attachmentName = details.first
                notice = "Lampiran berhasil diunggah."
            } catch (e: Exception) { notice = e.message ?: "Lampiran gagal diunggah." }
            busy = false
        }
    }
    val isTeacher = user.role == "guru" || user.isAdmin

    suspend fun refresh() {
        loading = true
        notice = null
        try {
            val loaded = coroutineScope {
                val t = async { repository.loadTable("tasks") }
                val s = async { repository.loadTable("submissions") }
                val c = async { repository.loadTable("courses") }
                Triple(t.await(), s.await(), c.await())
            }
            val taskRows = loaded.first
            val subRows = loaded.second
            val courseRows = loaded.third
            tasks = (0 until taskRows.length()).map { i ->
                val r = taskRows.getJSONObject(i)
                NativeTask(r.optString("id"), r.optString("title", "Tugas"), r.optString("course_id"), r.optString("due"), r.optString("descr"), r.optBoolean("late", true))
            }.sortedBy { it.due }
            submissions = (0 until subRows.length()).map { i ->
                val r = subRows.getJSONObject(i)
                NativeSubmission(r.optString("id"), r.optString("task_id"), r.optString("user_id"), r.optString("text"), r.opt("grade")?.takeIf { it != JSONObject.NULL }?.toString().orEmpty(), r.optString("fb"), r.optString("at"))
            }
            courses = (0 until courseRows.length()).associate { i ->
                val r = courseRows.getJSONObject(i); r.optString("id") to r.optString("name", "Mata pelajaran")
            }
        } catch (e: Exception) { notice = e.message ?: "Data tugas belum dapat dimuat." }
        loading = false
    }
    LaunchedEffect(user.id) { refresh() }

    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Tugas & Evaluasi", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(if (isTeacher) "Pantau pengumpulan dan berikan penilaian." else "Kerjakan tugas dan pantau hasil penilaianmu.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = .65f))
        }
        if (notice != null) item { Text(notice!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = TaskGold) }
        if (selected != null) {
            val task = selected!!
            val mine = submissions.filter { it.taskId == task.id && (isTeacher || it.userId == user.id) }
            item {
                TextButton(onClick = { selected = null; answer = ""; grade = ""; feedback = "" }) { Text("← Kembali ke daftar tugas") }
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(task.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${courses[task.courseId] ?: "Mata pelajaran"} • Tenggat ${task.due.ifBlank { "Belum ditentukan" }}", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                        Text(task.description, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (isTeacher) {
                item { Text("Daftar pengumpulan (${mine.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                if (mine.isEmpty()) item { Text("Belum ada siswa yang mengumpulkan tugas ini.") }
                items(mine) { submission ->
                    var localGrade by remember(submission.id, submission.grade) { mutableStateOf(submission.grade) }
                    var localFeedback by remember(submission.id, submission.feedback) { mutableStateOf(submission.feedback) }
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("ID siswa: ${submission.userId}", fontWeight = FontWeight.SemiBold)
                            Text(submission.text, style = MaterialTheme.typography.bodyMedium)
                            OutlinedTextField(localGrade, { localGrade = it.filter(Char::isDigit).take(3) }, label = { Text("Nilai (0–100)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(localFeedback, { localFeedback = it }, label = { Text("Catatan guru") }, modifier = Modifier.fillMaxWidth())
                            Button(
                                onClick = {
                                    val value = localGrade.toIntOrNull()
                                    if (value == null || value !in 0..100) notice = "Masukkan nilai antara 0 sampai 100."
                                    else scope.launch {
                                        busy = true
                                        try { repository.gradeSubmission(submission.id, value, localFeedback); notice = "Penilaian berhasil disimpan."; refresh() }
                                        catch (e: Exception) { notice = e.message ?: "Penilaian gagal disimpan." }
                                        busy = false
                                    }
                                },
                                enabled = !busy, modifier = Modifier.fillMaxWidth()
                            ) { Text("Simpan penilaian") }
                        }
                    }
                }
            } else {
                val previous = mine.firstOrNull()
                if (previous != null) {
                    item {
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Pengumpulan terakhir", fontWeight = FontWeight.Bold)
                                Text(previous.text)
                                Text(if (previous.grade.isNotBlank()) "Nilai: ${previous.grade}" else "Menunggu penilaian guru", color = TaskGold, fontWeight = FontWeight.SemiBold)
                                if (previous.feedback.isNotBlank()) Text("Catatan: ${previous.feedback}")
                            }
                        }
                    }
                }
                item {
                    Text("Jawaban tugas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = answer, onValueChange = { answer = it },
                        modifier = Modifier.fillMaxWidth(), minLines = 5,
                        label = { Text("Jawaban tugas") },
                        placeholder = { Text("Tuliskan jawabanmu di sini…") }
                    )
                    OutlinedButton(
                        onClick = { documentPicker.launch(arrayOf("*/*")) },
                        enabled = !busy, modifier = Modifier.fillMaxWidth()
                    ) { Text(if (attachmentName == null) "Pilih lampiran (maks. 20 MB)" else "Lampiran: $attachmentName") }
                    Button(
                        onClick = {
                            if (answer.isBlank()) notice = "Jawaban tidak boleh kosong."
                            else scope.launch {
                                busy = true
                                try {
                                    val finalAnswer = buildString {
                                        append(answer.trim())
                                        if (attachmentMarker.isNotBlank()) {
                                            if (isNotEmpty()) append("\\n")
                                            append(attachmentMarker.trim())
                                        }
                                    }
                                    repository.submitTask(task.id, finalAnswer)
                                    answer = ""
                                    attachmentMarker = ""
                                    attachmentName = null
                                    notice = "Tugas berhasil dikirim."
                                    refresh()
                                } catch (e: Exception) { notice = e.message ?: "Tugas gagal dikirim." }
                                busy = false
                            }
                        },
                        enabled = !busy, modifier = Modifier.fillMaxWidth()
                    ) { Text(if (busy) "Mengirim…" else "Kumpulkan Tugas") }
                }
            }
        } else {
            if (!loading && tasks.isEmpty()) item { Text("Belum ada tugas yang tersedia.") }
            items(tasks) { task ->
                val submitted = submissions.any { it.taskId == task.id && (isTeacher || it.userId == user.id) }
                Card(shape = RoundedCornerShape(16.dp), onClick = { selected = task }) {
                    Row(Modifier.fillMaxWidth().padding(16.dp)) {
                        Icon(Icons.Default.Assignment, null, tint = TaskGold, modifier = Modifier.padding(end = 12.dp, top = 2.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(task.title, fontWeight = FontWeight.Bold)
                            Text(courses[task.courseId] ?: "Mata pelajaran", style = MaterialTheme.typography.bodySmall)
                            Text("Tenggat: ${task.due.ifBlank { "Belum ditentukan" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                        }
                        Text(if (isTeacher) "Buka" else if (submitted) "Terkirim" else "Kerjakan", color = TaskGold, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}


private data class PickedDocument(val first: String, val second: String, val third: ByteArray)

private suspend fun readPickedDocument(context: Context, uri: Uri): PickedDocument = withContext(Dispatchers.IO) {
    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        ?: "lampiran"
    val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= 20 * 1024 * 1024) { "Ukuran lampiran maksimal 20 MB." }
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    } ?: throw IllegalStateException("Berkas tidak dapat dibaca.")
    require(bytes.isNotEmpty()) { "Berkas kosong." }
    PickedDocument(name, mime, bytes)
}
