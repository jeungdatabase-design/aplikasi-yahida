package id.yahida.lms.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.yahida.lms.data.SupabaseRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class GradeCourse(val id: String, val name: String, val kelas: String)
private data class GradeStudent(val id: String, val name: String, val nis: String, val kelas: String, val status: String)
private data class GradeLine(
    val student: GradeStudent, val progress: Int, val submitted: Int, val taskTotal: Int,
    val taskAverage: Int?, val examDone: Int, val examTotal: Int, val examAverage: Int?, val overall: Int?
)

@Composable
fun NativeGradeReportPage(repository: SupabaseRepository, user: SupabaseRepository.User) {
    var students by remember { mutableStateOf<List<GradeStudent>>(emptyList()) }
    var courses by remember { mutableStateOf<List<GradeCourse>>(emptyList()) }
    var materials by remember { mutableStateOf<List<org.json.JSONObject>>(emptyList()) }
    var progressRows by remember { mutableStateOf<List<org.json.JSONObject>>(emptyList()) }
    var tasks by remember { mutableStateOf<List<org.json.JSONObject>>(emptyList()) }
    var submissions by remember { mutableStateOf<List<org.json.JSONObject>>(emptyList()) }
    var exams by remember { mutableStateOf<List<org.json.JSONObject>>(emptyList()) }
    var results by remember { mutableStateOf<List<org.json.JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var kelas by remember { mutableStateOf("Semua") }
    var courseId by remember { mutableStateOf("Semua") }
    var subjectMenu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun load() {
        scope.launch {
            loading = true; error = null
            try {
                fun objects(a: JSONArray) = (0 until a.length()).map { a.getJSONObject(it) }
                val loaded = coroutineScope {
                    val p = async { repository.loadTable("profiles") }
                    val c = async { repository.loadTable("courses") }
                    val m = async { repository.loadTable("materi") }
                    val pr = async { repository.loadTable("progress") }
                    val t = async { repository.loadTable("tasks") }
                    val sub = async { repository.loadTable("submissions") }
                    val ex = async { repository.loadTable("exams") }
                    val res = async { repository.loadTable("results") }
                    listOf(p, c, m, pr, t, sub, ex, res).map { it.await() }
                }
                val p = objects(loaded[0])
                students = p.filter { it.optString("role") == "siswa" }.map {
                    GradeStudent(it.optString("id"), it.optString("name"), it.optString("nis"), it.optString("kelas"), it.optString("status"))
                }
                courses = objects(loaded[1]).map {
                    GradeCourse(it.optString("id"), it.optString("name", "Mata pelajaran"), it.optString("kelas"))
                }
                materials = objects(loaded[2])
                progressRows = objects(loaded[3])
                tasks = objects(loaded[4])
                submissions = objects(loaded[5])
                exams = objects(loaded[6])
                results = objects(loaded[7])
            } catch (e: Exception) { error = e.message ?: "Data rekap gagal dimuat." }
            loading = false
        }
    }
    LaunchedEffect(user.id) { load() }

    val visibleCourses = courses.filter { kelas == "Semua" || it.kelas == kelas }
    val selectedCourses = visibleCourses.filter { courseId == "Semua" || it.id == courseId }
    val activeStudents = students.filter { it.status != "pending" && (kelas == "Semua" || it.kelas == kelas) }
        .sortedWith(compareBy<GradeStudent> { it.kelas }.thenBy { it.name.lowercase(Locale.ROOT) })

    val lines = activeStudents.map { student ->
        val ownCourses = selectedCourses.filter { it.kelas == student.kelas }
        val ownCourseIds = ownCourses.map { it.id }.toSet()
        val ownMaterials = materials.filter { it.optString("course_id") in ownCourseIds }
        val done = progressRows.count { it.optString("user_id") == student.id && it.optString("course_id") in ownCourseIds }
        val progress = if (ownMaterials.isEmpty()) 0 else kotlin.math.round(done.coerceAtMost(ownMaterials.size) * 100.0 / ownMaterials.size).toInt()
        val ownTasks = tasks.filter { it.optString("course_id") in ownCourseIds }
        val ownTaskIds = ownTasks.map { it.optString("id") }.toSet()
        val ownSubs = submissions.filter { it.optString("user_id") == student.id && it.optString("task_id") in ownTaskIds }
        val taskGrades = ownSubs.mapNotNull { if (it.isNull("grade") || it.optString("grade") == "null") null else it.optDouble("grade").toInt() }
        val ownExams = exams.filter { it.optString("course_id") in ownCourseIds }
        val ownExamIds = ownExams.map { it.optString("id") }.toSet()
        val examScores = results.filter { it.optString("user_id") == student.id && it.optString("exam_id") in ownExamIds }.map { it.optDouble("score").toInt() }
        val taskAvg = taskGrades.takeIf { it.isNotEmpty() }?.average()?.let { kotlin.math.round(it).toInt() }
        val examAvg = examScores.takeIf { it.isNotEmpty() }?.average()?.let { kotlin.math.round(it).toInt() }
        val overallValues = listOfNotNull(taskAvg, examAvg)
        val overall = overallValues.takeIf { it.isNotEmpty() }?.average()?.let { kotlin.math.round(it).toInt() }
        GradeLine(student, progress, ownSubs.size, ownTasks.size, taskAvg, examScores.size, ownExams.size, examAvg, overall)
    }
    val averageProgress = lines.takeIf { it.isNotEmpty() }?.map { it.progress }?.average()?.let { kotlin.math.round(it).toInt() } ?: 0
    val averageScore = lines.mapNotNull { it.overall }.takeIf { it.isNotEmpty() }?.average()?.let { kotlin.math.round(it).toInt() }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            try {
                val header = listOf("Nama", "NIS", "Kelas", "Progres (%)", "Tugas dikumpulkan", "Total tugas", "Nilai tugas", "Ujian dikerjakan", "Total ujian", "Nilai ujian", "Rata-rata")
                fun cell(v: Any?): String { val s = (v ?: "").toString(); val safe = if (s.startsWith("=") || s.startsWith("+") || s.startsWith("-") || s.startsWith("@") || s.startsWith("\t") || s.startsWith("\r")) "'$s" else s; return "\"${safe.replace("\"", "\"\"")}\"" }
                val content = "\uFEFF" + (listOf(header) + lines.map { listOf(it.student.name, it.student.nis, it.student.kelas, it.progress, it.submitted, it.taskTotal, it.taskAverage ?: "", it.examDone, it.examTotal, it.examAverage ?: "", it.overall ?: "") }).joinToString("\r\n") { row -> row.joinToString(";") { cell(it) } }
                context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
            } catch (e: Exception) { error = "Gagal menyimpan CSV: ${e.message}" }
        }
    }

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Rekap Nilai Akademik", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Ringkasan progres, tugas, dan ujian per siswa", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportStat("Siswa", lines.size.toString(), Modifier.weight(1f))
                ReportStat("Progres rata-rata", "$averageProgress%", Modifier.weight(1f))
                ReportStat("Nilai rata-rata", averageScore?.toString() ?: "—", Modifier.weight(1f))
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Filter kelas", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { listOf("Semua", "VII", "VIII", "IX").forEach { c ->
                    FilterChip(selected = kelas == c, onClick = { kelas = c; courseId = "Semua" }, label = { Text(c) })
                } }
                Box {
                    OutlinedButton(onClick = { subjectMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (courseId == "Semua") "Semua mata pelajaran" else visibleCourses.firstOrNull { it.id == courseId }?.name ?: "Pilih mata pelajaran")
                    }
                    DropdownMenu(expanded = subjectMenu, onDismissRequest = { subjectMenu = false }) {
                        DropdownMenuItem(text = { Text("Semua mata pelajaran") }, onClick = { courseId = "Semua"; subjectMenu = false })
                        visibleCourses.forEach { c -> DropdownMenuItem(text = { Text("${c.name} (${c.kelas})") }, onClick = { courseId = c.id; subjectMenu = false }) }
                    }
                }
                OutlinedButton(onClick = { csvLauncher.launch("rekap-nilai-${SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(Date())}.csv") }, modifier = Modifier.fillMaxWidth(), enabled = !loading && lines.isNotEmpty()) { Text("Unduh rekap CSV") }
            }
        }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (error != null) item {
            Text(error!!, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = { load() }) { Text("Coba lagi") }
        }
        if (!loading && error == null && lines.isEmpty()) item { Text("Tidak ada siswa pada filter ini.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f)) }
        items(lines, key = { it.student.id }) { line ->
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(line.student.name, fontWeight = FontWeight.Bold)
                            Text("NIS ${line.student.nis} • Kelas ${line.student.kelas}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                        }
                        Text(line.overall?.toString() ?: "—", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    LinearProgressIndicator(progress = { line.progress / 100f }, modifier = Modifier.fillMaxWidth())
                    Text("Progres materi: ${line.progress}%", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReportMetric("Tugas", "${line.submitted}/${line.taskTotal}", Modifier.weight(1f))
                        ReportMetric("Nilai tugas", line.taskAverage?.toString() ?: "—", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReportMetric("Ujian", "${line.examDone}/${line.examTotal}", Modifier.weight(1f))
                        ReportMetric("Nilai ujian", line.examAverage?.toString() ?: "—", Modifier.weight(1f))
                    }
                }
            }
        }
        item { Text("Nilai tugas hanya menghitung tugas yang sudah dinilai. Rata-rata merupakan gabungan rata-rata nilai tugas dan nilai ujian.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f)) }
    }
}

@Composable private fun ReportStat(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(14.dp)) { Column(Modifier.padding(11.dp)) { Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f)) } }
}

@Composable private fun ReportMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.background) { Column(Modifier.padding(10.dp)) { Text(value, fontWeight = FontWeight.Bold); Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f)) } }
}
