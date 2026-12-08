package id.yahida.lms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.yahida.lms.data.SupabaseRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject

private data class NativeTeacher(val id: String, val name: String, val username: String, val status: String, val admin: Boolean, val courseCount: Int)
private data class NativeTeacherCourse(val id: String, val name: String, val kelas: String, val ownerId: String, val ownerName: String)

@Composable
fun NativeTeachersPage(repository: SupabaseRepository, user: SupabaseRepository.User) {
    val scope = rememberCoroutineScope()
    var teachers by remember { mutableStateOf<List<NativeTeacher>>(emptyList()) }
    var courses by remember { mutableStateOf<List<NativeTeacherCourse>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var resetTarget by remember { mutableStateOf<NativeTeacher?>(null) }
    var resetPass by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var newUsername by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var moveCourse by remember { mutableStateOf<NativeTeacherCourse?>(null) }
    var moveTo by remember { mutableStateOf("") }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            try {
                val data = coroutineScope {
                    val t = async { repository.rpc("admin_list_teachers") as JSONArray }
                    val c = async { repository.rpc("admin_list_courses") as JSONArray }
                    Pair(t.await(), c.await())
                }
                teachers = (0 until data.first.length()).map { i ->
                    val x = data.first.getJSONObject(i)
                    NativeTeacher(x.optString("teacher_id"), x.optString("name"), x.optString("username"),
                        x.optString("status"), x.optBoolean("is_admin"), x.optInt("course_count"))
                }
                courses = (0 until data.second.length()).map { i ->
                    val x = data.second.getJSONObject(i)
                    NativeTeacherCourse(x.optString("course_id"), x.optString("name"), x.optString("kelas"),
                        x.optString("owner_id"), x.optString("owner_name"))
                }
            } catch (e: Exception) { error = e.message ?: "Data guru gagal dimuat." }
            loading = false
        }
    }
    LaunchedEffect(user.id) { if (user.isAdmin) refresh() }

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Kelola Guru", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Atur akun guru, akses, dan mata pelajaran yang diampu.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TeacherMetric("Guru", teachers.size.toString(), Modifier.weight(1f))
                TeacherMetric("Aktif", teachers.count { it.status == "active" }.toString(), Modifier.weight(1f))
                TeacherMetric("Mapel", courses.size.toString(), Modifier.weight(1f))
            }
        }
        item {
            Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                Icon(Icons.Default.PersonAdd, null); Spacer(Modifier.width(8.dp)); Text("Tambah akun guru")
            }
        }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color(0xFFC9A96E)) }
        if (error != null) item { Text(error!!, color = MaterialTheme.colorScheme.error) }
        items(teachers, key = { it.id }) { teacher ->
            Card(shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Groups, null, tint = Color(0xFFC9A96E), modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(teacher.name, fontWeight = FontWeight.Bold)
                            Text("@${teacher.username}  •  ${teacher.courseCount} mapel",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                        }
                        AssistChip(onClick = {}, label = { Text(if (teacher.status == "active") "Aktif" else "Nonaktif") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { resetTarget = teacher; resetPass = "" }, modifier = Modifier.weight(1f)) { Text("Reset sandi") }
                        if (teacher.id != user.id) {
                            Button(onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        repository.rpc("admin_set_teacher_active", JSONObject()
                                            .put("p_id", teacher.id).put("p_active", teacher.status != "active"))
                                        refresh()
                                    } catch (e: Exception) { error = e.message }
                                    busy = false
                                }
                            }, modifier = Modifier.weight(1f), enabled = !busy) {
                                Text(if (teacher.status == "active") "Nonaktifkan" else "Aktifkan")
                            }
                        }
                    }
                }
            }
        }
        item {
            Text("Penugasan Mata Pelajaran", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Pindahkan pengampu mata pelajaran tanpa mengubah data materi.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
        }
        items(courses, key = { "course-${it.id}" }) { course ->
            Card(shape = RoundedCornerShape(14.dp)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(course.name, fontWeight = FontWeight.SemiBold)
                        Text("Kelas ${course.kelas} • ${course.ownerName.ifBlank { "Belum ditentukan" }}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                    }
                    TextButton(onClick = { moveCourse = course; moveTo = course.ownerId }) { Text("Ubah") }
                }
            }
        }
    }

    if (showAdd) AlertDialog(
        onDismissRequest = { if (!busy) showAdd = false },
        title = { Text("Tambah Guru") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(newName, { newName = it }, label = { Text("Nama lengkap") }, singleLine = true)
                OutlinedTextField(newUsername, { newUsername = it }, label = { Text("Nama pengguna") }, singleLine = true)
                OutlinedTextField(newPassword, { newPassword = it }, label = { Text("Kata sandi awal (min. 8)") }, singleLine = true)
            }
        },
        confirmButton = { Button(enabled = !busy && newName.isNotBlank() && newUsername.isNotBlank() && newPassword.length >= 8, onClick = {
            scope.launch {
                busy = true
                try {
                    repository.rpc("admin_add_teacher", JSONObject().put("p_name", newName.trim())
                        .put("p_username", newUsername.trim()).put("p_pass", newPassword))
                    showAdd = false; newName = ""; newUsername = ""; newPassword = ""; refresh()
                } catch (e: Exception) { error = e.message }
                busy = false
            }
        }) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Batal") } }
    )

    if (resetTarget != null) AlertDialog(
        onDismissRequest = { if (!busy) resetTarget = null },
        title = { Text("Reset kata sandi") },
        text = { Column {
            Text("Buat kata sandi baru untuk ${resetTarget?.name}.")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(resetPass, { resetPass = it }, label = { Text("Kata sandi baru (min. 8)") }, singleLine = true)
        } },
        confirmButton = { Button(enabled = !busy && resetPass.length >= 8, onClick = {
            val target = resetTarget ?: return@Button
            scope.launch {
                busy = true
                try {
                    repository.rpc("admin_reset_teacher_password", JSONObject().put("p_id", target.id).put("p_pass", resetPass))
                    resetTarget = null; resetPass = ""; error = null
                } catch (e: Exception) { error = e.message }
                busy = false
            }
        }) { Text("Reset") } },
        dismissButton = { TextButton(onClick = { resetTarget = null }) { Text("Batal") } }
    )

    if (moveCourse != null) AlertDialog(
        onDismissRequest = { if (!busy) moveCourse = null },
        title = { Text("Ubah pengampu") },
        text = {
            Column {
                Text("${moveCourse?.name} • Kelas ${moveCourse?.kelas}")
                Spacer(Modifier.height(8.dp))
                teachers.filter { it.status == "active" }.forEach { teacher ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = moveTo == teacher.id, onClick = { moveTo = teacher.id })
                        Text(teacher.name)
                    }
                }
            }
        },
        confirmButton = { Button(enabled = !busy && moveTo.isNotBlank(), onClick = {
            val target = moveCourse ?: return@Button
            scope.launch {
                busy = true
                try {
                    repository.rpc("admin_transfer_course", JSONObject().put("p_course", target.id).put("p_to", moveTo))
                    moveCourse = null; refresh()
                } catch (e: Exception) { error = e.message }
                busy = false
            }
        }) { Text("Pindahkan") } },
        dismissButton = { TextButton(onClick = { moveCourse = null }) { Text("Batal") } }
    )
}

@Composable
private fun TeacherMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(13.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
        }
    }
}
