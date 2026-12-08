package id.yahida.lms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.yahida.lms.data.SupabaseRepository
import kotlinx.coroutines.launch
import org.json.JSONObject

private data class NativeThread(val id: String, val title: String, val body: String, val by: String, val at: String)
private data class NativeReply(val id: String, val threadId: String, val text: String, val by: String, val at: String)
private data class NativeAnnouncement(val id: String, val title: String, val body: String, val by: String, val at: String)

@Composable
fun NativeCommunityPage(repository: SupabaseRepository, user: SupabaseRepository.User, announcements: Boolean) {
    val scope = rememberCoroutineScope()
    var threads by remember { mutableStateOf<List<NativeThread>>(emptyList()) }
    var replies by remember { mutableStateOf<List<NativeReply>>(emptyList()) }
    var notices by remember { mutableStateOf<List<NativeAnnouncement>>(emptyList()) }
    var selectedThread by remember { mutableStateOf<NativeThread?>(null) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var replyText by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    val teacher = user.role == "guru" || user.isAdmin

    suspend fun load() {
        loading = true
        message = null
        try {
            if (announcements) {
                val rows = repository.loadTable("announcements")
                notices = (0 until rows.length()).map { i ->
                    val r = rows.getJSONObject(i)
                    NativeAnnouncement(r.optString("id"), r.optString("title"), r.optString("body"), r.optString("by"), r.optString("at"))
                }.reversed()
            } else {
                val t = repository.loadTable("threads")
                val r = repository.loadTable("replies")
                threads = (0 until t.length()).map { i ->
                    val row = t.getJSONObject(i)
                    NativeThread(row.optString("id"), row.optString("title"), row.optString("body"), row.optString("by"), row.optString("at"))
                }.reversed()
                replies = (0 until r.length()).map { i ->
                    val row = r.getJSONObject(i)
                    NativeReply(row.optString("id"), row.optString("thread_id"), row.optString("text"), row.optString("by"), row.optString("at"))
                }
            }
        } catch (e: Exception) { message = e.message ?: "Data belum dapat dimuat." }
        loading = false
    }
    LaunchedEffect(user.id, announcements) { load() }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus ${if (announcements) "pengumuman" else "topik"}?") },
            text = { Text("Tindakan ini tidak dapat dibatalkan.") },
            confirmButton = {
                TextButton(onClick = {
                    val target = deleteTarget!!
                    deleteTarget = null
                    scope.launch {
                        busy = true
                        try {
                            if (announcements) repository.deleteAnnouncement(target.second)
                            else repository.deleteDiscussion(target.second)
                            if (!announcements && selectedThread?.id == target.second) selectedThread = null
                            message = "Berhasil dihapus."
                            load()
                        } catch (e: Exception) { message = e.message ?: "Gagal menghapus." }
                        busy = false
                    }
                }) { Text("Hapus") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Batal") } }
        )
    }

    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(if (announcements) "Pengumuman" else "Diskusi", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(if (announcements) "Informasi akademik dan kegiatan madrasah." else "Ruang tanya jawab dan berbagi pembelajaran.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = .65f))
        }
        if (message != null) item { Text(message!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }

        if (announcements) {
            if (teacher) {
                item {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Terbitkan pengumuman", fontWeight = FontWeight.Bold)
                            OutlinedTextField(title, { title = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Judul") }, singleLine = true)
                            OutlinedTextField(body, { body = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Isi pengumuman") }, minLines = 3)
                            Button(
                                onClick = {
                                    if (title.isBlank() || body.isBlank()) message = "Judul dan isi wajib diisi."
                                    else scope.launch {
                                        busy = true
                                        try {
                                            repository.publishAnnouncement(title.trim(), body.trim(), user.id)
                                            title = ""; body = ""; message = "Pengumuman berhasil diterbitkan."; load()
                                        } catch (e: Exception) { message = e.message ?: "Pengumuman gagal diterbitkan." }
                                        busy = false
                                    }
                                }, enabled = !busy, modifier = Modifier.fillMaxWidth()
                            ) { Text(if (busy) "Menerbitkan…" else "Terbitkan") }
                        }
                    }
                }
            }
            if (!loading && notices.isEmpty()) item { Text("Belum ada pengumuman.") }
            items(notices) { item ->
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(item.body, style = MaterialTheme.typography.bodyMedium)
                        Text("Dipublikasikan oleh ${item.by}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
                        if (teacher) TextButton(onClick = { deleteTarget = "announcement" to item.id }) { Text("Hapus pengumuman") }
                    }
                }
            }
        } else {
            if (selectedThread == null) {
                item {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Buat topik diskusi", fontWeight = FontWeight.Bold)
                            OutlinedTextField(title, { title = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Judul topik") }, singleLine = true)
                            OutlinedTextField(body, { body = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Pertanyaan atau pembahasan") }, minLines = 3)
                            Button(
                                onClick = {
                                    if (title.isBlank() || body.isBlank()) message = "Judul dan isi topik wajib diisi."
                                    else scope.launch {
                                        busy = true
                                        try {
                                            repository.createDiscussion(title.trim(), body.trim(), user.id)
                                            title = ""; body = ""; message = "Topik diskusi berhasil dibuat."; load()
                                        } catch (e: Exception) { message = e.message ?: "Topik gagal dibuat." }
                                        busy = false
                                    }
                                }, enabled = !busy, modifier = Modifier.fillMaxWidth()
                            ) { Text(if (busy) "Menerbitkan…" else "Terbitkan topik") }
                        }
                    }
                }
                if (!loading && threads.isEmpty()) item { Text("Belum ada topik. Mulai diskusi pertama.") }
                items(threads) { thread ->
                    val count = replies.count { it.threadId == thread.id }
                    Card(onClick = { selectedThread = thread; replyText = "" }, shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(thread.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(thread.body, maxLines = 2, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .75f))
                            Text("$count balasan • ${thread.by}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            if (teacher || thread.by == user.id) TextButton(onClick = { deleteTarget = "thread" to thread.id }) { Text("Hapus topik") }
                        }
                    }
                }
            } else {
                val thread = selectedThread!!
                item {
                    TextButton(onClick = { selectedThread = null; scope.launch { load() } }) { Text("← Semua topik") }
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(thread.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(thread.body)
                            Text("Ditulis oleh ${thread.by}", style = MaterialTheme.typography.labelSmall)
                            if (teacher || thread.by == user.id) TextButton(onClick = { deleteTarget = "thread" to thread.id }) { Text("Hapus topik") }
                        }
                    }
                    Text("Balasan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                val threadReplies = replies.filter { it.threadId == thread.id }
                if (threadReplies.isEmpty()) item { Text("Belum ada balasan.") }
                items(threadReplies) { reply ->
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(reply.by, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(reply.text)
                        }
                    }
                }
                item {
                    OutlinedTextField(replyText, { replyText = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Tulis balasan") }, minLines = 2)
                    Button(
                        onClick = {
                            if (replyText.isBlank()) message = "Balasan tidak boleh kosong."
                            else scope.launch {
                                busy = true
                                try { repository.replyDiscussion(thread.id, replyText.trim(), user.id); replyText = ""; message = "Balasan terkirim."; load() }
                                catch (e: Exception) { message = e.message ?: "Balasan gagal dikirim." }
                                busy = false
                            }
                        }, enabled = !busy, modifier = Modifier.fillMaxWidth()
                    ) { Text("Kirim balasan") }
                }
            }
        }
    }
}
