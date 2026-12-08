package id.yahida.lms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun NativeHelpPage(isTeacher: Boolean) {
    val sections = listOf(
        "Masuk ke aplikasi" to "Gunakan NIS atau nama pengguna dan kata sandi yang terdaftar. Jika baru mendaftar sebagai siswa, tunggu persetujuan guru sebelum masuk.",
        "Modul pembelajaran" to "Pilih mata pelajaran, buka materi secara berurutan, baca penjelasan, lalu tandai materi selesai. Materi berikutnya dapat mengikuti penyelesaian materi sebelumnya.",
        "Video dan dokumen PDF" to "Buka materi yang memiliki video atau dokumen. Pastikan perangkat terhubung ke internet jika materi berasal dari tautan online.",
        "Tugas dan pengumpulan" to "Buka menu Tugas, pilih tugas yang tersedia, tulis jawaban atau lampirkan berkas sesuai pilihan yang disediakan, kemudian pastikan status pengumpulan berhasil.",
        "Ujian CBT" to "Baca petunjuk dan durasi ujian sebelum mulai. Jawab setiap soal, periksa kembali jawaban, lalu akhiri ujian setelah yakin.",
        "Diskusi dan pengumuman" to "Gunakan Diskusi untuk bertanya dan berbagi. Pengumuman berisi informasi resmi dari madrasah.",
        "Profil dan keamanan" to "Periksa nama akun pada menu Profil. Gunakan kata sandi yang kuat dan jangan membagikannya kepada orang lain.",
        "Bantuan lebih lanjut" to "Jika akun terkunci, data tidak tampil, atau pengumpulan gagal, hubungi guru atau admin madrasah dengan menyertakan tangkapan layar dan waktu kejadian."
    )
    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1B2F)), shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Icon(Icons.Default.HelpOutline, null, tint = Color(0xFFC9A96E), modifier = Modifier.size(34.dp))
                    Column {
                        Text("Pusat Bantuan YAHIDA", color = Color(0xFFC9A96E), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(if (isTeacher) "Panduan penggunaan untuk guru dan pengelola." else "Panduan belajar untuk siswa MTs Anwarul Hidayah.", color = Color.White.copy(alpha = .85f))
                    }
                }
            }
        }
        items(sections.size) { index ->
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(sections[index].first, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(sections[index].second, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .78f), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
