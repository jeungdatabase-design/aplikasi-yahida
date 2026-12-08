package id.yahida.lms.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.launch
import id.yahida.lms.data.SupabaseRepository
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState

private val Navy = Color(0xFF0E1B2F)
private val Gold = Color(0xFFC9A96E)
private val Ivory = Color(0xFFF2F4F8)

@Composable
private fun BrandMark(size: Dp = 48.dp) {
    androidx.compose.foundation.Image(
        painter = painterResource(id = id.yahida.lms.R.drawable.ic_yahida_logo),
        contentDescription = "Logo YAHIDA",
        modifier = Modifier.size(size)
    )
}
private data class Destination(val route: String, val title: String, val icon: ImageVector, val hint: String)

private val destinations = listOf(
    Destination("beranda", "Beranda", Icons.Default.Home, "Ringkasan aktivitas belajar"),
    Destination("notifikasi", "Notifikasi", Icons.Default.Notifications, "Informasi dan aktivitas terbaru"),
    Destination("modul", "Modul", Icons.Default.MenuBook, "Mata pelajaran dan materi bertahap"),
    Destination("tugas", "Tugas", Icons.Default.Assignment, "Tugas dan pengumpulan jawaban"),
    Destination("ujian", "Ujian CBT", Icons.Default.Quiz, "Jadwal, pengerjaan, dan hasil ujian"),
    Destination("diskusi", "Diskusi", Icons.Default.Forum, "Forum tanya jawab pembelajaran"),
    Destination("pengumuman", "Pengumuman", Icons.Default.Campaign, "Informasi resmi madrasah"),
    Destination("kelola", "Kelola Pembelajaran", Icons.Default.Edit, "Kelola mata pelajaran, materi, dan tugas"),
    Destination("data-siswa", "Data Siswa", Icons.Default.Groups, "Administrasi dan data peserta didik"),
    Destination("rekap", "Rekap Nilai", Icons.Default.Assessment, "Rekap progres, tugas, dan ujian"),
    Destination("profil", "Profil", Icons.Default.Person, "Akun dan keamanan"),
    Destination("bantuan", "Pusat Bantuan", Icons.Default.Help, "Panduan penggunaan aplikasi")
)

@Composable
fun YahidaApp(context: Context) {
    val repository = remember { SupabaseRepository(context.applicationContext) }
    var signedInUser by remember { mutableStateOf<SupabaseRepository.User?>(null) }
    var checkingSession by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        signedInUser = repository.restoreSession()
        checkingSession = false
    }
    MaterialTheme(colorScheme = lightColorScheme(primary = Navy, secondary = Gold, background = Ivory, surface = Color.White)) {
        if (checkingSession) {
            Box(Modifier.fillMaxSize().background(Ivory), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Gold)
            }
        } else if (signedInUser == null) {
            NativeLoginScreen(
                onLogin = { nis, pass, done -> scope.launch {
                    try { signedInUser = repository.signIn(nis, pass).user; done(null) }
                    catch (e: Exception) { done(e.message ?: "Tidak dapat masuk. Periksa koneksi internet.") }
                } },
                onRegister = { name, nis, kelas, pass, done -> scope.launch {
                    try { repository.register(name, nis, kelas, pass); done("Pendaftaran terkirim. Silakan masuk setelah guru menyetujui akun.") }
                    catch (e: Exception) { done(e.message ?: "Pendaftaran gagal.") }
                } }
            )
        } else {
            NativeAuthenticatedApp(user = signedInUser!!, repository = repository, onLogout = { repository.signOut(); signedInUser = null })
        }
    }
}

@Composable
private fun NativeAuthenticatedApp(user: SupabaseRepository.User, repository: SupabaseRepository, onLogout: () -> Unit) {
    val scope = rememberCoroutineScope()
    val nav = rememberNavController()
    var drawer by remember { mutableStateOf(false) }
    var dark by remember { mutableStateOf(false) }
    var records by remember { mutableStateOf<Map<String, List<Pair<String, String>>>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var dataMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(user.id) {
        loading = true
        val tableByRoute = mapOf("tugas" to "tasks", "ujian" to "exams", "diskusi" to "threads", "pengumuman" to "announcements", "rekap" to "results", "data-siswa" to "directory")
        val loaded = mutableMapOf<String, List<Pair<String, String>>>()
        try {
            val courses = repository.loadTable("courses")
            val materials = repository.loadTable("materi")
            val courseNames = mutableMapOf<String, String>()
            val moduleRows = mutableListOf<Pair<String, String>>()
            for (i in 0 until courses.length()) {
                val c = courses.getJSONObject(i)
                val id = c.optString("id")
                val name = c.optString("name", "Mata pelajaran")
                courseNames[id] = name
                moduleRows += name to listOf(c.optString("cat"), c.optString("kelas")).filter { it.isNotBlank() }.joinToString(" • ")
            }
            val sortedMaterials = (0 until materials.length()).map { materials.getJSONObject(it) }
                .sortedBy { it.optInt("pos") }
            sortedMaterials.forEach { m ->
                val parent = courseNames[m.optString("course_id")] ?: "Materi"
                val format = when {
                    m.optString("video").isNotBlank() -> "Video pembelajaran"
                    m.optString("pdf").isNotBlank() || m.optString("pdf_path").isNotBlank() -> "Dokumen PDF"
                    else -> "Materi bacaan"
                }
                moduleRows += "  ${m.optString("title", "Materi")}" to "$parent • $format"
            }
            loaded["modul"] = moduleRows
        } catch (e: Exception) { dataMessage = e.message }
        tableByRoute.forEach { (routeKey, table) ->
            try {
                val rows = repository.loadTable(table)
                loaded[routeKey] = (0 until rows.length()).map { index ->
                    val row = rows.getJSONObject(index)
                    val title = when (table) {
                        "directory" -> row.optString("name", "Siswa")
                        "results" -> "Hasil ujian • ${row.optString("score", "-")}"
                        else -> listOf("title", "name", "nis", "id").firstNotNullOfOrNull { key -> row.optString(key).takeIf { it.isNotBlank() && it != "null" } } ?: "Data"
                    }
                    val subtitle = listOf("kelas", "due", "date_open", "body", "role", "status").firstNotNullOfOrNull { key -> row.optString(key).takeIf { it.isNotBlank() && it != "null" } } ?: ""
                    title to subtitle
                }
            } catch (e: Exception) { if (dataMessage == null) dataMessage = e.message }
        }
        records = loaded
        loading = false
    }
    val visibleDestinations = if (user.role == "guru" || user.isAdmin) destinations else destinations.filterNot { it.route in setOf("kelola", "data-siswa", "rekap") }
    val current by nav.currentBackStackEntryAsState()
    val route = current?.destination?.route ?: "beranda"
    BackHandler(enabled = route != "beranda") { nav.navigate("beranda") { popUpTo("beranda") { inclusive = false } } }
    MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Gold, background = Navy, surface = Color(0xFF1D2B45)) else lightColorScheme(primary = Navy, secondary = Gold, background = Ivory, surface = Color.White)) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Column(Modifier.fillMaxSize()) {
                TopAppBarNative(route, user.name, onMenu = { drawer = !drawer }, onTheme = { dark = !dark }, onLogout = onLogout)
                NavHost(navController = nav, startDestination = "beranda", modifier = Modifier.weight(1f)) {
                    visibleDestinations.forEach { d -> composable(d.route) { if (d.route == "notifikasi") NativeNotificationsPage(repository, user) { target -> nav.navigate(target) } else NativePage(d, records[d.route].orEmpty(), loading, dataMessage, user, repository, scope) } }
                }
                BottomNavNative(route, nav, visibleDestinations)
            }
            if (drawer) {
                Box(
                    Modifier.fillMaxSize()
                        .background(Color.Black.copy(alpha = .42f))
                        .clickable { drawer = false }
                )
                Surface(
                    modifier = Modifier.align(Alignment.CenterStart).fillMaxHeight().width(286.dp),
                    color = Navy,
                    shadowElevation = 18.dp
                ) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            BrandMark(42.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("YAHIDA LMS", color = Gold, fontWeight = FontWeight.Bold)
                                Text("MTs Anwarul Hidayah", color = Color.White.copy(alpha = .72f), style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = { drawer = false }) { Icon(Icons.Default.Close, "Tutup menu", tint = Color.White) }
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = .16f))
                        Spacer(Modifier.height(8.dp))
                        visibleDestinations.forEach { d -> NavigationItem(d, route == d.route, Modifier.fillMaxWidth()) {
                            nav.navigate(d.route) { launchSingleTop = true }
                            drawer = false
                        } }
                    }
                }
            }
        }
    }
}


@Composable
private fun NativeLoginScreen(
    onLogin: (String, String, (String?) -> Unit) -> Unit,
    onRegister: (String, String, String, String, (String?) -> Unit) -> Unit
) {
    var register by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var nis by remember { mutableStateOf("") }
    var kelas by remember { mutableStateOf("VII") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Ivory), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).widthIn(max = 440.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BrandMark(82.dp)
            Spacer(Modifier.height(14.dp))
            Text("YAHIDA LMS", color = Navy, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Text("MTs Anwarul Hidayah", color = Color(0xFF6C7280), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(26.dp))
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Text(if (register) "Daftar akun siswa" else "Selamat datang kembali", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Navy)
                    Text(if (register) "Isi data untuk mengajukan akun belajar." else "Masuk menggunakan NIS dan kata sandi dari madrasah.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    if (register) {
                        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nama lengkap") }, singleLine = true)
                    }
                    OutlinedTextField(nis, { nis = it }, Modifier.fillMaxWidth(), label = { Text("NIS") }, singleLine = true)
                    if (register) {
                        Text("Kelas", fontWeight = FontWeight.SemiBold, color = Navy)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("VII", "VIII", "IX").forEach { c -> FilterChip(selected = kelas == c, onClick = { kelas = c }, label = { Text(c) }) }
                        }
                    }
                    OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Kata sandi") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                    if (message != null) Text(message!!, color = if (success) Color(0xFF28734A) else MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = {
                            if (nis.isBlank() || password.isBlank() || (register && name.isBlank())) {
                                message = "Lengkapi semua data terlebih dahulu."; success = false
                            } else {
                                busy = true; message = null
                                val done: (String?) -> Unit = { result -> busy = false; message = result; success = register && result?.startsWith("Pendaftaran terkirim") == true }
                                if (register) onRegister(name, nis, kelas, password, done) else onLogin(nis, password, done)
                            }
                        }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Navy)
                    ) { if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Gold, strokeWidth = 2.dp) else Text(if (register) "Kirim pendaftaran" else "Masuk", fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { register = !register; message = null }) {
                        Text(if (register) "Sudah punya akun? Masuk" else "Belum punya akun? Daftar siswa", color = Navy)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Belajar • Bertumbuh • Berakhlak", color = Color(0xFF8A806D), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable private fun TopAppBarNative(route: String, userName: String, onMenu: () -> Unit, onTheme: () -> Unit, onLogout: () -> Unit) {
    val title = destinations.firstOrNull { it.route == route }?.title ?: "YAHIDA LMS"
    Row(Modifier.fillMaxWidth().background(Navy).padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMenu) { Icon(Icons.Default.Menu, null, tint = Color.White) }
        BrandMark(38.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("YAHIDA LMS", color = Gold, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, fontFamily = androidx.compose.ui.text.font.FontFamily.Serif)
            Text(title, color = Color.White.copy(alpha = .78f), style = MaterialTheme.typography.labelMedium)
        }
        IconButton(onClick = onTheme) { Icon(Icons.Default.DarkMode, "Tema", tint = Color.White) }
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 104.dp)) {
            Text(userName, color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            Text("MTs Anwarul Hidayah", color = Color.White.copy(alpha = .58f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
        IconButton(onClick = onLogout) { Icon(Icons.Default.Logout, "Keluar", tint = Color.White) }
    }
}

@Composable private fun NavigationItem(d: Destination, selected: Boolean, modifier: Modifier = Modifier, click: () -> Unit) {
    Row(modifier.padding(vertical = 3.dp).background(if (selected) Color(0xFF2A3B59) else Color.Transparent, RoundedCornerShape(12.dp)).clickable(onClick = click).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(d.icon, null, tint = if (selected) Gold else Color.White.copy(alpha = .8f))
        Spacer(Modifier.width(12.dp)); Text(d.title, color = Color.White, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable private fun BottomNavNative(route: String, nav: NavHostController, visible: List<Destination>) {
    val items = visible.take(5)
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        items.forEach { d -> NavigationBarItem(selected = route == d.route, onClick = { nav.navigate(d.route) }, icon = { Icon(d.icon, null) }, label = { Text(d.title) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = Gold, indicatorColor = Navy.copy(alpha = .12f))) }
    }
}

@Composable private fun NativePage(
    d: Destination, rows: List<Pair<String, String>>, loading: Boolean, dataMessage: String?,
    user: SupabaseRepository.User, repository: SupabaseRepository, scope: kotlinx.coroutines.CoroutineScope
) {
    if (d.route == "data-siswa") {
        NativeStudentsPage(repository, user)
        return
    }
    if (d.route == "kelola") {
        NativeTeachingPage(repository, user)
        return
    }
    if (d.route == "rekap") {
        NativeGradeReportPage(repository, user)
        return
    }
    if (d.route == "profil") {
        ProfileNative(user, repository, scope)
        return
    }
    if (d.route == "ujian") {
        ExamNativePage(repository, user)
        return
    }
    if (d.route == "modul") {
        NativeModulesPage(repository, user)
        return
    }
    if (d.route == "tugas") {
        NativeTasksPage(repository, user)
        return
    }
    if (d.route == "diskusi") {
        NativeCommunityPage(repository, user, announcements = false)
        return
    }
    if (d.route == "pengumuman") {
        NativeCommunityPage(repository, user, announcements = true)
        return
    }
    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text(d.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Text(d.hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground.copy(alpha = .65f))
        }
        if (d.route == "beranda") {
            item { Card(colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("Assalamu’alaikum", color = Gold, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp)); Text("Selamat datang di YAHIDA LMS", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Ruang belajar digital MTs Anwarul Hidayah", color = Color.White.copy(alpha = .8f))
                }
            } }
            item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { SummaryCard("Modul", "Materi belajar", Icons.Default.MenuBook, Modifier.weight(1f)); SummaryCard("Tugas", "Aktivitas", Icons.Default.Assignment, Modifier.weight(1f)) } }
            item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { SummaryCard("Ujian", "CBT", Icons.Default.Quiz, Modifier.weight(1f)); SummaryCard("Info", "Pengumuman", Icons.Default.Campaign, Modifier.weight(1f)) } }
        } else {
            if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Gold) }
            if (dataMessage != null && rows.isEmpty()) item { Text("Data belum dapat dimuat: $dataMessage", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (rows.isEmpty() && !loading) item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp)) {
                        Icon(d.icon, null, tint = Gold, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(10.dp)); Text("Belum ada data ${d.title.lowercase()}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text("Data akan tampil di sini setelah tersedia pada akun madrasah.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            items(rows.size) { index ->
                val row = rows[index]
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(d.icon, null, tint = Gold)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(row.first, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            if (row.second.isNotBlank()) Text(row.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f), maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun ProfileNative(
    user: SupabaseRepository.User, repository: SupabaseRepository, scope: kotlinx.coroutines.CoroutineScope
) {
    var name by remember(user.id) { mutableStateOf(user.name) }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("Profil Saya", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Navy)) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text(user.role.uppercase(), color = Gold, fontWeight = FontWeight.Bold)
                    Text(user.name, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("NIS: ${user.nis.ifBlank { "—" }}  •  Kelas: ${user.kelas.ifBlank { "—" }}", color = Color.White.copy(alpha = .8f))
                }
            }
        }
        item {
            Card { Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Informasi akun", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama lengkap") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(onClick = { scope.launch { busy = true; notice = null; try { repository.updateProfileName(name); notice = "Nama berhasil diperbarui." } catch (e: Exception) { notice = e.message }; busy = false } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Simpan nama") }
            } }
        }
        item {
            Card { Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Keamanan akun", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = newPassword, onValueChange = { newPassword = it }, label = { Text("Kata sandi baru") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = confirmPassword, onValueChange = { confirmPassword = it }, label = { Text("Ulangi kata sandi baru") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(onClick = { scope.launch {
                    notice = null
                    if (newPassword.length < 6) { notice = "Kata sandi minimal 6 karakter."; return@launch }
                    if (newPassword != confirmPassword) { notice = "Konfirmasi kata sandi tidak sama."; return@launch }
                    busy = true
                    try { repository.changePassword(newPassword); newPassword = ""; confirmPassword = ""; notice = "Kata sandi berhasil diubah." }
                    catch (e: Exception) { notice = e.message }
                    busy = false
                } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Memproses…" else "Ubah kata sandi") }
            } }
        }
        if (notice != null) item { Text(notice!!, color = if (notice!!.contains("berhasil")) Color(0xFF287A4B) else MaterialTheme.colorScheme.error) }
    }
}

@Composable private fun SummaryCard(title: String, subtitle: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp)) { Icon(icon, null, tint = Gold); Spacer(Modifier.height(8.dp)); Text(title, fontWeight = FontWeight.Bold); Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f)) }
    }
}
