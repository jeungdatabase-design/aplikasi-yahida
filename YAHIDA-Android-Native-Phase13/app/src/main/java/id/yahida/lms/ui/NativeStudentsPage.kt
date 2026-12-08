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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.yahida.lms.data.SupabaseRepository
import kotlinx.coroutines.launch

@Composable
fun NativeStudentsPage(repository: SupabaseRepository, user: SupabaseRepository.User) {
    var students by remember { mutableStateOf<List<SupabaseRepository.StudentRecord>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var kelas by remember { mutableStateOf("Semua") }
    var notice by remember { mutableStateOf<String?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var confirmStudent by remember { mutableStateOf<SupabaseRepository.StudentRecord?>(null) }
    var confirmMode by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    fun refresh() { scope.launch { loading = true; try { students = repository.loadStudents(); notice = null } catch (e: Exception) { notice = e.message ?: "Data siswa gagal dimuat." }; loading = false } }
    LaunchedEffect(user.id) { refresh() }
    val filtered = students.filter { (kelas == "Semua" || it.kelas == kelas) && (query.isBlank() || it.name.contains(query, true) || it.nis.contains(query, true)) }
    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Data Induk Siswa", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Kelola akun dan status peserta didik", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudentStat("Total", students.size.toString(), Modifier.weight(1f))
                StudentStat("Menunggu", students.count { it.status == "pending" }.toString(), Modifier.weight(1f))
                StudentStat("Aktif", students.count { it.status == "active" }.toString(), Modifier.weight(1f))
            }
        }
        item { Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth(), enabled = !busy) { Text("＋  Tambah siswa") } }
        item { OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Cari nama atau NIS") }, singleLine = true) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { listOf("Semua", "VII", "VIII", "IX").forEach { c -> FilterChip(selected = kelas == c, onClick = { kelas = c }, label = { Text(c) }) } } }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (notice != null) item { Text(notice!!, color = MaterialTheme.colorScheme.error) }
        if (!loading && filtered.isEmpty()) item { Text("Belum ada siswa pada pilihan ini.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f)) }
        items(filtered, key = { it.id }) { student ->
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(student.name.ifBlank { "Tanpa nama" }, fontWeight = FontWeight.Bold)
                            Text("NIS ${student.nis}  •  Kelas ${student.kelas}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                        }
                        Text(if (student.status == "pending") "Menunggu" else student.status.ifBlank { "—" }, color = if (student.status == "pending") Color(0xFF9A6A16) else Color(0xFF287A4B), fontWeight = FontWeight.SemiBold)
                    }
                    if (student.status == "pending") {
                        Button(onClick = { scope.launch { busy = true; try { repository.approveStudent(student.id); notice = "Akun ${student.name} disetujui."; refresh() } catch (e: Exception) { notice = e.message }; busy = false } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Setujui akun") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { confirmStudent = student; confirmMode = "reset" }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Reset sandi") }
                        OutlinedButton(onClick = { confirmStudent = student; confirmMode = "delete" }, enabled = !busy, modifier = Modifier.weight(1f), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Hapus") }
                    }
                }
            }
        }
    }
    if (showAdd) AddStudentDialog(onDismiss = { showAdd = false }, onSave = { name, nis, cls, pass ->
        scope.launch { busy = true; try { repository.addStudent(name, nis, cls, pass); showAdd = false; notice = "Siswa berhasil ditambahkan."; refresh() } catch (e: Exception) { notice = e.message }; busy = false }
    }, busy = busy)
    val selected = confirmStudent
    if (selected != null) AlertDialog(
        onDismissRequest = { confirmStudent = null },
        title = { Text(if (confirmMode == "delete") "Hapus data siswa?" else "Reset kata sandi?") },
        text = { Text(if (confirmMode == "delete") "Data akun ${selected.name} akan dihapus melalui sistem madrasah. Tindakan ini tidak dapat dibatalkan." else "Kata sandi ${selected.name} akan direset menjadi siswa123.") },
        confirmButton = { Button(onClick = {
            confirmStudent = null
            scope.launch { busy = true; try {
                if (confirmMode == "delete") { repository.deleteStudent(selected.id); notice = "Data siswa dihapus."; refresh() }
                else { repository.resetStudentPassword(selected.id); notice = "Kata sandi ${selected.name} berhasil direset ke siswa123." }
            } catch (e: Exception) { notice = e.message }; busy = false }
        }, enabled = !busy, colors = if (confirmMode == "delete") ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors()) { Text("Ya, lanjutkan") } },
        dismissButton = { TextButton(onClick = { confirmStudent = null }) { Text("Batal") } }
    )
}

@Composable private fun StudentStat(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(14.dp)) { Column(Modifier.padding(12.dp)) { Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f)) } }
}

@Composable private fun AddStudentDialog(onDismiss: () -> Unit, onSave: (String, String, String, String) -> Unit, busy: Boolean) {
    var name by remember { mutableStateOf("") }; var nis by remember { mutableStateOf("") }; var kelas by remember { mutableStateOf("VII") }; var pass by remember { mutableStateOf("siswa123") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Tambah siswa") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Nama lengkap") }, singleLine = true)
            OutlinedTextField(nis, { nis = it }, label = { Text("NIS") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("VII", "VIII", "IX").forEach { c -> FilterChip(selected = kelas == c, onClick = { kelas = c }, label = { Text(c) }) } }
            OutlinedTextField(pass, { pass = it }, label = { Text("Kata sandi awal") }, singleLine = true)
        }
    }, confirmButton = { Button(onClick = { onSave(name, nis, kelas, pass) }, enabled = !busy && name.isNotBlank() && nis.isNotBlank() && pass.length >= 6) { Text(if (busy) "Menyimpan…" else "Simpan") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } })
}
