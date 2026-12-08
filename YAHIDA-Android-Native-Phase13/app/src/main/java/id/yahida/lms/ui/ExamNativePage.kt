package id.yahida.lms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.yahida.lms.data.SupabaseRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private val ExamNavy = Color(0xFF14233F)
private val ExamGold = Color(0xFFC7A45A)

@Composable
fun ExamNativePage(repository: SupabaseRepository, user: SupabaseRepository.User) {
    var exams by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var activeExamId by rememberSaveable { mutableStateOf<String?>(null) }
    var session by remember { mutableStateOf<SupabaseRepository.ExamSession?>(null) }
    var questionIndex by rememberSaveable { mutableIntStateOf(0) }
    var remaining by rememberSaveable { mutableLongStateOf(0L) }
    var submitting by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<SupabaseRepository.ExamResult?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun refreshExams() {
        loading = true
        error = null
        try {
            val data = repository.loadTable("exams")
            exams = (0 until data.length()).map { data.getJSONObject(it) }
                .sortedByDescending { it.optString("date_open") }
        } catch (e: Exception) { error = e.message ?: "Daftar ujian gagal dimuat." }
        loading = false
    }

    LaunchedEffect(user.id) { refreshExams() }

    // If Android recreates the activity/process during an exam, the selected exam ID
    // survives via rememberSaveable while the in-memory question payload does not.
    // Rehydrate the existing server-side attempt without starting a second attempt.
    LaunchedEffect(activeExamId, session) {
        val savedExamId = activeExamId
        if (savedExamId != null && session == null && result == null && !restoring) {
            restoring = true
            try {
                val restored = repository.examView(savedExamId)
                require(restored.questions.isNotEmpty()) { "Sesi ujian tidak dapat dipulihkan." }
                session = restored
                remaining = restored.remainingMillis
                questionIndex = questionIndex.coerceIn(0, restored.questions.lastIndex)
                error = null
            } catch (e: Exception) {
                error = "Sesi ujian belum dapat dipulihkan. Periksa koneksi lalu coba lagi. ${e.message ?: ""}".trim()
            } finally {
                restoring = false
            }
        }
    }

    LaunchedEffect(activeExamId, session != null) {
        if (activeExamId != null && session != null && result == null) {
            while (remaining > 0L && activeExamId != null && result == null) {
                delay(1_000)
                remaining = (remaining - 1_000L).coerceAtLeast(0L)
            }
            if (remaining == 0L && activeExamId != null && !submitting && result == null) {
                submitting = true
                try { result = repository.finishExam(activeExamId!!) }
                catch (e: Exception) { error = "Waktu habis; status pengiriman perlu diperiksa: ${e.message}" }
                finally { submitting = false }
            }
        }
    }

    fun finishExamNow() {
        val id = activeExamId ?: return
        scope.launch {
            submitting = true
            error = null
            try {
                result = repository.finishExam(id)
                if (result == null) error = "Server belum mengembalikan hasil ujian."
            } catch (e: Exception) { error = e.message ?: "Jawaban belum berhasil dikirim." }
            submitting = false
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Ujian CBT", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Pilih ujian yang tersedia. Pastikan koneksi internet stabil selama pengerjaan.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
        }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = ExamGold) }
        if (error != null) item { Text(error!!, color = MaterialTheme.colorScheme.error) }

        if (activeExamId == null) {
            if (!loading && exams.isEmpty()) item { Text("Belum ada ujian yang tersedia.") }
            items(exams) { exam ->
                val id = exam.optString("id")
                val title = exam.optString("title").ifBlank { "Ujian" }
                val duration = exam.optInt("dur", exam.optInt("duration", 0))
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            listOfNotNull(
                                exam.optString("date_open").takeIf { it.isNotBlank() },
                                duration.takeIf { it > 0 }?.let { "$it menit" },
                                exam.optString("kelas").takeIf { it.isNotBlank() }
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f)
                        )
                        Button(onClick = {
                            scope.launch {
                                error = null
                                try {
                                    repository.beginExam(id)
                                    val loaded = repository.examView(id)
                                    require(loaded.questions.isNotEmpty()) { "Soal ujian belum tersedia." }
                                    activeExamId = id
                                    session = loaded
                                    questionIndex = 0
                                    remaining = loaded.remainingMillis
                                    result = null
                                } catch (e: Exception) { error = e.message ?: "Ujian tidak dapat dimulai." }
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Mulai / Lanjutkan Ujian") }
                    }
                }
            }
        } else if (result != null) {
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = ExamNavy)) {
                    Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.EmojiEvents, null, tint = ExamGold, modifier = Modifier.size(42.dp))
                        Text("Ujian Selesai", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Nilai: ${result!!.score}", color = ExamGold, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                        Text("${result!!.correct} benar dari ${result!!.total} soal", color = Color.White)
                    }
                }
                Button(onClick = {
                    activeExamId = null; session = null; result = null; questionIndex = 0
                    scope.launch { refreshExams() }
                }, modifier = Modifier.fillMaxWidth()) { Text("Kembali ke Daftar Ujian") }
            }
        } else {
            val currentSession = session
            if (currentSession == null) {
                item {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(if (restoring) "Memulihkan sesi ujian…" else "Sesi ujian belum tersedia")
                        if (!restoring) OutlinedButton(onClick = {
                            val id = activeExamId
                            if (id != null) scope.launch {
                                restoring = true
                                try {
                                    val restored = repository.examView(id)
                                    require(restored.questions.isNotEmpty()) { "Sesi ujian tidak ditemukan." }
                                    session = restored
                                    remaining = restored.remainingMillis
                                    questionIndex = questionIndex.coerceIn(0, restored.questions.lastIndex)
                                    error = null
                                } catch (e: Exception) { error = e.message ?: "Pemulihan sesi gagal." }
                                finally { restoring = false }
                            }
                        }) { Text("Coba pulihkan sesi") }
                    }
                }
            }
            if (currentSession != null && currentSession.questions.isNotEmpty()) {
                val safeIndex = questionIndex.coerceIn(0, currentSession.questions.lastIndex)
                val question = currentSession.questions[safeIndex]
                item {
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = ExamNavy)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                            Text("SISA WAKTU", color = ExamGold, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                            Text("%02d:%02d".format(remaining / 60_000L, (remaining / 1_000L) % 60L), color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                            Text("Soal ${safeIndex + 1} dari ${currentSession.questions.size}", color = Color.White.copy(alpha = .8f))
                        }
                    }
                }
                item {
                    LinearProgressIndicator(
                        progress = { (safeIndex + 1).toFloat() / currentSession.questions.size },
                        modifier = Modifier.fillMaxWidth(), color = ExamGold
                    )
                    Text(question.prompt, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                }
                items(question.choices.size) { choiceIndex ->
                    val selected = currentSession.answers[safeIndex] == choiceIndex
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !submitting && remaining > 0) {
                            scope.launch {
                                try {
                                    repository.saveExamAnswer(activeExamId!!, safeIndex, choiceIndex)
                                    session = currentSession.copy(answers = currentSession.answers.toMutableMap().apply { put(safeIndex, choiceIndex) })
                                } catch (e: Exception) { error = e.message ?: "Jawaban gagal disimpan." }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFFE9DFC7) else MaterialTheme.colorScheme.surface)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = selected, onClick = {
                                scope.launch {
                                    try {
                                        repository.saveExamAnswer(activeExamId!!, safeIndex, choiceIndex)
                                        session = currentSession.copy(answers = currentSession.answers.toMutableMap().apply { put(safeIndex, choiceIndex) })
                                    } catch (e: Exception) { error = e.message ?: "Jawaban gagal disimpan." }
                                }
                            }, enabled = !submitting && remaining > 0)
                            Spacer(Modifier.width(8.dp))
                            Text("${'A' + choiceIndex}. ${question.choices[choiceIndex]}", color = Color(0xFF1B2638))
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { questionIndex = (safeIndex - 1).coerceAtLeast(0) }, enabled = safeIndex > 0, modifier = Modifier.weight(1f)) { Text("Sebelumnya") }
                        Button(onClick = { questionIndex = (safeIndex + 1).coerceAtMost(currentSession.questions.lastIndex) }, enabled = safeIndex < currentSession.questions.lastIndex, modifier = Modifier.weight(1f)) { Text("Berikutnya") }
                    }
                }
                item {
                    Text("Navigasi soal", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        currentSession.questions.indices.forEach { idx ->
                            FilterChip(selected = safeIndex == idx, onClick = { questionIndex = idx }, label = { Text("${idx + 1}") })
                        }
                    }
                    Text("Terjawab: ${currentSession.answers.size}/${currentSession.questions.size}", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { finishExamNow() }, enabled = !submitting, modifier = Modifier.fillMaxWidth()) {
                        Text(if (submitting) "Mengirim…" else "Kirim Jawaban")
                    }
                }
            }
        }
    }
}
