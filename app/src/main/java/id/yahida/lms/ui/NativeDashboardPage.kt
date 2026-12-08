package id.yahida.lms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.yahida.lms.data.SupabaseRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray

@Composable
fun NativeDashboardPage(user: SupabaseRepository.User, repository: SupabaseRepository, onNavigate: (String) -> Unit) {
    var courses by remember { mutableIntStateOf(0) }
    var tasks by remember { mutableIntStateOf(0) }
    var exams by remember { mutableIntStateOf(0) }
    var submissions by remember { mutableIntStateOf(0) }
    var completed by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(user.id) {
        loading = true
        message = null
        try {
            val result = coroutineScope {
                val c = async { repository.loadTable("courses") }
                val t = async { repository.loadTable("tasks") }
                val e = async { repository.loadTable("exams") }
                val s = async { repository.loadTable("submissions") }
                val p = async { repository.loadTable("progress") }
                listOf(c.await(), t.await(), e.await(), s.await(), p.await())
            }
            fun countForClass(rows: JSONArray): Int = (0 until rows.length()).count { i ->
                val row = rows.optJSONObject(i) ?: return@count false
                user.role == "guru" || user.isAdmin || row.optString("kelas").isBlank() || row.optString("kelas") == user.kelas
            }
            courses = countForClass(result[0])
            tasks = result[1].length()
            exams = result[2].length()
            submissions = result[3].length()
            completed = (0 until result[4].length()).count { i ->
                result[4].optJSONObject(i)?.optString("user_id") == user.id
            }
        } catch (e: Exception) { message = e.message ?: "Ringkasan belum dapat dimuat." }
        loading = false
    }

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1B2F)), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("MTs ANWARUL HIDAYAH", color = Color(0xFFC9A96E), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text("Assalamu’alaikum, ${user.name.substringBefore(" ")}", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(if (user.role == "siswa") "Terus semangat belajar dan raih prestasi terbaik." else "Pantau aktivitas pembelajaran madrasah dari satu tempat.", color = Color.White.copy(alpha = .82f))
                }
            }
        }
        item { Text("Ringkasan aktivitas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DashboardMetric("Mata pelajaran", courses.toString(), Icons.Default.MenuBook, Modifier.weight(1f))
                DashboardMetric("Tugas", tasks.toString(), Icons.Default.Assignment, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DashboardMetric("Ujian", exams.toString(), Icons.Default.Quiz, Modifier.weight(1f))
                DashboardMetric(if (user.role == "siswa") "Materi selesai" else "Pengumpulan", (if (user.role == "siswa") completed else submissions).toString(), Icons.Default.TrendingUp, Modifier.weight(1f))
            }
        }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color(0xFFC9A96E)) }
        if (message != null) item { Text(message!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        item { Text("Akses cepat", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (user.isAdmin) {
            item { QuickAccess("Kelola guru", "Atur akun dan penugasan guru", Icons.Default.MenuBook) { onNavigate("guru") } }
            item { QuickAccess("Data siswa", "Periksa data peserta didik", Icons.Default.Assignment) { onNavigate("data-siswa") } }
            item { QuickAccess("Pengumuman", "Terbitkan informasi madrasah", Icons.Default.TrendingUp) { onNavigate("pengumuman") } }
        } else {
            item { QuickAccess("Buka modul pembelajaran", "Pelajari materi sesuai kelas", Icons.Default.MenuBook) { onNavigate("modul") } }
            item { QuickAccess("Periksa tugas", "Lihat tugas dan status pengumpulan", Icons.Default.Assignment) { onNavigate("tugas") } }
            item { QuickAccess("Masuk ruang ujian", "Lihat ujian CBT yang tersedia", Icons.Default.Quiz) { onNavigate("ujian") } }
            item { QuickAccess("Baca pengumuman", "Informasi resmi madrasah", Icons.Default.TrendingUp) { onNavigate("pengumuman") } }
        }
    }
}

@Composable private fun DashboardMetric(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier) {
    Card(modifier, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(icon, null, tint = Color(0xFFC9A96E))
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .7f))
        }
    }
}

@Composable private fun QuickAccess(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, tint = Color(0xFFC9A96E))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
            }
        }
    }
}
