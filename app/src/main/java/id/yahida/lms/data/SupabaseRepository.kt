package id.yahida.lms.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Native Supabase adapter matching the legacy LMS RPC/table contract. */
class SupabaseRepository(context: Context) {
    private val prefs = context.getSharedPreferences("yahida_native_session", Context.MODE_PRIVATE)
    private val baseUrl = "https://ofxwvgolecapzzuzxfau.supabase.co"
    // Public client key from the existing app. Never put a service-role key in a mobile app.
    private val publishableKey = "sb_publishable_oXKzFyrRGwoIDCquEsCSCw_MtgnYSGu"

    data class User(val id: String, val name: String, val role: String, val nis: String,
                    val kelas: String, val status: String, val mustChange: Boolean, val isAdmin: Boolean)
    data class AuthResult(val user: User, val accessToken: String, val refreshToken: String)

    suspend fun signIn(nis: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        val emailResponse = request("POST", "/rest/v1/rpc/login_email_for",
            body = JSONObject().put("p_nis", nis.trim()))
        val email = when (emailResponse) {
            is JSONObject -> emailResponse.optString("email").ifBlank { emailResponse.optString("data") }
            else -> emailResponse.toString().trim('"')
        }
        require(email.isNotBlank() && email != "null") { "NIS atau kata sandi salah." }
        val auth = request("POST", "/auth/v1/token?grant_type=password",
            body = JSONObject().put("email", email).put("password", password)) as JSONObject
        val access = auth.optString("access_token")
        val refresh = auth.optString("refresh_token")
        val uid = auth.getJSONObject("user").getString("id")
        require(access.isNotBlank()) { "Gagal membuat sesi masuk." }
        val profiles = request("GET", "/rest/v1/profiles?id=eq.$uid&select=*", token = access) as JSONArray
        require(profiles.length() > 0) { "Profil pengguna tidak ditemukan." }
        val p = profiles.getJSONObject(0)
        val status = p.optString("status")
        require(status == "active") { "Akunmu menunggu persetujuan guru." }
        val user = User(uid, p.optString("name"), p.optString("role"), p.optString("nis"),
            p.optString("kelas"), status, p.optBoolean("must_change"), p.optBoolean("is_admin"))
        prefs.edit().putString("access_token", access).putString("refresh_token", refresh)
            .putString("user_id", uid).putLong("session_at", System.currentTimeMillis()).apply()
        AuthResult(user, access, refresh)
    }

    suspend fun restoreSession(): User? = withContext(Dispatchers.IO) {
        if (sessionAgeMillis() >= 12L * 60L * 60L * 1000L) { signOut(); return@withContext null }
        var token = currentToken() ?: return@withContext null
        try {
            profileForToken(token)
        } catch (_: Exception) {
            val refresh = prefs.getString("refresh_token", null) ?: run { signOut(); return@withContext null }
            try {
                val renewed = request("POST", "/auth/v1/token?grant_type=refresh_token",
                    body = JSONObject().put("refresh_token", refresh)) as JSONObject
                token = renewed.getString("access_token")
                prefs.edit().putString("access_token", token)
                    .putString("refresh_token", renewed.optString("refresh_token", refresh)).apply()
                profileForToken(token)
            } catch (_: Exception) { signOut(); null }
        }
    }

    private fun profileForToken(token: String): User {
        val uid = prefs.getString("user_id", null) ?: throw IllegalStateException("Sesi tidak ditemukan.")
        val rows = request("GET", "/rest/v1/profiles?id=eq.$uid&select=*", token = token) as JSONArray
        require(rows.length() > 0) { "Profil pengguna tidak ditemukan." }
        val p = rows.getJSONObject(0)
        require(p.optString("status") == "active") { "Akun belum aktif." }
        return User(uid, p.optString("name"), p.optString("role"), p.optString("nis"),
            p.optString("kelas"), p.optString("status"), p.optBoolean("must_change"), p.optBoolean("is_admin"))
    }

    suspend fun register(name: String, nis: String, kelas: String, password: String) = withContext(Dispatchers.IO) {
        request("POST", "/rest/v1/rpc/register_student", body = JSONObject()
            .put("p_name", name.trim()).put("p_nis", nis.trim()).put("p_kelas", kelas).put("p_pass", password))
        Unit
    }

    data class StudentRecord(val id: String, val name: String, val nis: String, val kelas: String, val status: String, val mustChange: Boolean)

    suspend fun loadStudents(): List<StudentRecord> = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        val rows = request("GET", "/rest/v1/profiles?select=id,name,nis,kelas,status,must_change,role&role=eq.siswa&order=kelas.asc,name.asc", token) as JSONArray
        (0 until rows.length()).map { i -> rows.getJSONObject(i) }.map { p ->
            StudentRecord(p.optString("id"), p.optString("name"), p.optString("nis"), p.optString("kelas"), p.optString("status"), p.optBoolean("must_change"))
        }
    }

    suspend fun addStudent(name: String, nis: String, kelas: String, password: String) = rpc("admin_add_student",
        JSONObject().put("p_name", name.trim()).put("p_nis", nis.trim()).put("p_kelas", kelas).put("p_pass", password))
    suspend fun approveStudent(id: String) = rpc("admin_approve", JSONObject().put("p_id", id))
    suspend fun resetStudentPassword(id: String) = rpc("admin_reset_password", JSONObject().put("p_id", id))
    suspend fun deleteStudent(id: String) = rpc("admin_delete_student", JSONObject().put("p_id", id))

    suspend fun saveCourse(id: String?, name: String, category: String, kelas: String) = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        val body = JSONObject().put("name", name.trim()).put("cat", category).put("kelas", kelas)
        if (id.isNullOrBlank()) request("POST", "/rest/v1/courses", token, body)
        else request("PATCH", "/rest/v1/courses?id=eq.${enc(id)}", token, body)
        Unit
    }

    suspend fun deleteCourse(id: String) = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        request("DELETE", "/rest/v1/courses?id=eq.${enc(id)}", token)
        Unit
    }

    suspend fun saveMaterial(id: String?, courseId: String, title: String, bodyText: String, video: String, pdf: String, position: Int) = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        val body = JSONObject().put("title", title.trim()).put("body", bodyText).put("video", video)
            .put("pdf", pdf).put("course_id", courseId).put("pos", position)
        if (id.isNullOrBlank()) request("POST", "/rest/v1/materi", token, body)
        else request("PATCH", "/rest/v1/materi?id=eq.${enc(id)}", token, body)
        Unit
    }

    suspend fun deleteMaterial(id: String) = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        request("DELETE", "/rest/v1/materi?id=eq.${enc(id)}", token)
        Unit
    }

    suspend fun saveTask(id: String?, title: String, courseId: String, due: String, description: String, allowLate: Boolean) = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        val body = JSONObject().put("title", title.trim()).put("course_id", courseId).put("due", due)
            .put("descr", description).put("late", allowLate)
        if (id.isNullOrBlank()) request("POST", "/rest/v1/tasks", token, body)
        else request("PATCH", "/rest/v1/tasks?id=eq.${enc(id)}", token, body)
        Unit
    }

    suspend fun deleteTask(id: String) = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        request("DELETE", "/rest/v1/tasks?id=eq.${enc(id)}", token)
        Unit
    }

    suspend fun updateProfileName(newName: String) = withContext(Dispatchers.IO) {
        require(newName.trim().length >= 2) { "Nama minimal 2 karakter." }
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        val uid = requireNotNull(prefs.getString("user_id", null)) { "Sesi tidak ditemukan." }
        request("PATCH", "/rest/v1/profiles?id=eq.${enc(uid)}", token, JSONObject().put("name", newName.trim()))
        Unit
    }

    suspend fun changePassword(newPassword: String) = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir. Silakan masuk kembali." }
        request("PUT", "/auth/v1/user", token, JSONObject().put("password", newPassword))
        request("POST", "/rest/v1/rpc/password_changed", token = token)
        Unit
    }

    suspend fun loadTable(table: String): JSONArray = withContext(Dispatchers.IO) {
        require(table in ALLOWED_TABLES) { "Permintaan data tidak dikenal." }
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        request("GET", "/rest/v1/$table?select=*", token = token) as JSONArray
    }

    /** Native equivalents of the LMS actions used by the original web application. */
    suspend fun rpc(name: String, params: JSONObject = JSONObject()): Any = withContext(Dispatchers.IO) {
        require(name in ALLOWED_RPCS) { "Aksi tidak dikenal." }
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir. Silakan masuk kembali." }
        request("POST", "/rest/v1/rpc/$name", token = token, body = params)
    }

    suspend fun markMaterialDone(courseId: String, materialId: String, done: Boolean) = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        val query = "user_id=eq.${enc(prefs.getString("user_id", "") ?: "")}&course_id=eq.${enc(courseId)}&materi_id=eq.${enc(materialId)}"
        if (done) request("POST", "/rest/v1/progress", token, JSONObject()
            .put("user_id", prefs.getString("user_id", "")).put("course_id", courseId).put("materi_id", materialId))
        else request("DELETE", "/rest/v1/progress?$query", token)
        Unit
    }

    suspend fun submitTask(taskId: String, answer: String) = rpc("submit_task",
        JSONObject().put("p_task", taskId).put("p_text", answer))

    suspend fun gradeSubmission(submissionId: String, grade: Int, feedback: String) = withContext(Dispatchers.IO) {
        require(grade in 0..100) { "Nilai harus antara 0 sampai 100." }
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        request("PATCH", "/rest/v1/submissions?id=eq.${enc(submissionId)}", token,
            JSONObject().put("grade", grade).put("fb", feedback))
        Unit
    }

    suspend fun createDiscussion(title: String, body: String, userId: String) = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        request("POST", "/rest/v1/threads", token,
            JSONObject().put("title", title.trim()).put("body", body).put("by", userId))
        Unit
    }

    suspend fun replyDiscussion(threadId: String, text: String, userId: String) = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        request("POST", "/rest/v1/replies", token,
            JSONObject().put("thread_id", threadId).put("by", userId).put("text", text))
        Unit
    }

    suspend fun publishAnnouncement(title: String, body: String, userId: String) = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        request("POST", "/rest/v1/announcements", token,
            JSONObject().put("title", title.trim()).put("body", body).put("by", userId))
        Unit
    }

    suspend fun deleteDiscussion(threadId: String) = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        request("DELETE", "/rest/v1/threads?id=eq.${enc(threadId)}", token)
        Unit
    }

    suspend fun deleteAnnouncement(announcementId: String) = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        request("DELETE", "/rest/v1/announcements?id=eq.${enc(announcementId)}", token)
        Unit
    }

    data class ExamQuestion(val prompt: String, val choices: List<String>)
    data class ExamSession(val questions: List<ExamQuestion>, val remainingMillis: Long, val answers: Map<Int, Int>)
    data class ExamResult(val score: Double, val correct: Int, val total: Int)

    suspend fun beginExam(examId: String) = rpc("begin_exam", JSONObject().put("p_exam", examId))
    suspend fun examView(examId: String): ExamSession = withContext(Dispatchers.IO) {
        val response = rpc("exam_view", JSONObject().put("p_exam", examId)) as JSONObject
        val rawQuestions = response.optJSONArray("qs") ?: JSONArray()
        val questions = (0 until rawQuestions.length()).map { i ->
            val q = rawQuestions.getJSONObject(i)
            val options = q.optJSONArray("o") ?: JSONArray()
            ExamQuestion(q.optString("q"), (0 until options.length()).map { options.optString(it) })
        }
        val rawAnswers = response.optJSONObject("ans") ?: JSONObject()
        val answers = rawAnswers.keys().asSequence().mapNotNull { key -> key.toIntOrNull()?.let { it to rawAnswers.optInt(key) } }.toMap()
        ExamSession(questions, response.optLong("left_ms"), answers)
    }
    suspend fun saveExamAnswer(examId: String, questionIndex: Int, choice: Int) = rpc("save_answer",
        JSONObject().put("p_exam", examId).put("p_i", questionIndex).put("p_choice", choice))
    suspend fun finishExam(examId: String): ExamResult? = withContext(Dispatchers.IO) {
        val result = rpc("finish_exam", JSONObject().put("p_exam", examId))
        val obj = result as? JSONObject ?: return@withContext null
        if (obj.length() == 0) return@withContext null
        ExamResult(obj.optDouble("score"), obj.optInt("ok"), obj.optInt("total"))
    }

    /** Upload a task attachment to the existing private `tugas` bucket. */
    suspend fun uploadTaskAttachment(fileName: String, mimeType: String, bytes: ByteArray): String = withContext(Dispatchers.IO) {
        require(bytes.isNotEmpty()) { "Berkas kosong." }
        require(bytes.size <= 20 * 1024 * 1024) { "Ukuran berkas maksimal 20 MB." }
        val uid = requireNotNull(prefs.getString("user_id", null)) { "Sesi tidak ditemukan." }
        val safeName = fileName.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
        val objectPath = "$uid/${System.currentTimeMillis()}_$safeName"
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        val conn = (URL("$baseUrl/storage/v1/object/tugas/${encPath(objectPath)}").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 20_000; readTimeout = 30_000
            setRequestProperty("apikey", publishableKey); setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", mimeType.ifBlank { "application/octet-stream" })
            setRequestProperty("x-upsert", "false")
            outputStream.use { it.write(bytes) }
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException(conn.errorStream?.bufferedReader()?.use { it.readText() } ?: "Unggah gagal ($code).")
        } finally { conn.disconnect() }
        "@file:$objectPath\n"
    }

    suspend fun signedTaskAttachmentUrl(objectPath: String): String = withContext(Dispatchers.IO) {
        val token = requireNotNull(currentToken()) { "Sesi telah berakhir." }
        val result = request("POST", "/storage/v1/object/sign/tugas/${encPath(objectPath)}", token,
            JSONObject().put("expiresIn", 3600)) as JSONObject
        val signed = result.optString("signedURL")
        if (signed.startsWith("http")) signed else "$baseUrl/storage/v1$signed"
    }

    private fun encPath(value: String): String = value.split("/").joinToString("/") { enc(it) }

    private fun enc(value: String): String = java.net.URLEncoder.encode(value, "UTF-8")

    fun currentToken(): String? = prefs.getString("access_token", null)
    fun sessionAgeMillis(): Long = System.currentTimeMillis() - prefs.getLong("session_at", 0L)
    fun signOut() { prefs.edit().clear().apply() }

    private fun request(method: String, path: String, token: String? = null, body: JSONObject? = null): Any {
        val connection = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method; connectTimeout = 15_000; readTimeout = 20_000
            setRequestProperty("apikey", publishableKey)
            setRequestProperty("Authorization", "Bearer ${token ?: publishableKey}")
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true; setRequestProperty("Content-Type", "application/json")
                outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
        }
        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val message = try { JSONObject(raw).optString("message").ifBlank { JSONObject(raw).optString("msg").ifBlank { raw } } }
                    catch (_: Exception) { raw }
                throw IllegalStateException(message.ifBlank { "Server menolak permintaan ($status)." })
            }
            if (raw.isBlank()) return JSONObject()
            return when (raw.trim().firstOrNull()) { '[' -> JSONArray(raw); '{' -> JSONObject(raw); else -> raw.trim() }
        } finally { connection.disconnect() }
    }

    companion object {
        private val ALLOWED_RPCS = setOf("login_email_for", "register_student", "password_changed", "submit_task", "begin_exam", "exam_view", "save_answer", "finish_exam", "admin_add_student", "admin_approve", "admin_reset_password", "admin_delete_student", "admin_list_teachers", "admin_list_courses", "admin_add_teacher", "admin_reset_teacher_password", "admin_set_teacher_active", "admin_transfer_course")
        private val ALLOWED_TABLES = setOf("profiles", "directory", "courses", "materi", "progress", "tasks",
            "submissions", "exams", "exam_questions", "exam_attempts", "results", "threads", "replies", "announcements")
    }
}
