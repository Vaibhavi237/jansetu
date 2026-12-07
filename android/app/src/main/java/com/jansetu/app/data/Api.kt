package com.jansetu.app.data

import com.jansetu.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** A failed call. [code] is the HTTP status, or 0 when the server could not be reached. */
class ApiException(val code: Int, message: String) : Exception(message)

/** Thin client for the JanSetu FastAPI backend. Every function suspends and runs on the IO dispatcher. */
object Api {
    val baseUrl: String = BuildConfig.API_BASE_URL.trimEnd('/')

    @Volatile
    var token: String? = null

    /** Called when the server rejects our token, so the app can drop back to the login screen. */
    var onUnauthorized: (() -> Unit)? = null

    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)  // free hosting can take ~1 min to wake
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Pings the server without waiting for the answer. Free hosting sleeps when idle and takes up to a minute to
     * wake, so calling this when the app opens means the server is usually awake by the time the user signs in.
     */
    fun warmUp() {
        client.newCall(Request.Builder().url("$baseUrl/health").build()).enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: IOException) {}
            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) = response.close()
        })
    }

    /** Turns a server-relative path such as `/media/x.jpg` into a loadable URL. */
    fun mediaUrl(path: String): String = if (path.startsWith("http")) path else baseUrl + path

    private suspend fun request(method: String, path: String, json: JSONObject? = null, body: RequestBody? = null): String =
        withContext(Dispatchers.IO) {
            val payload = body ?: json?.toString()?.toRequestBody(jsonType)
                ?: if (method == "POST" || method == "PATCH") ByteArray(0).toRequestBody(null) else null
            val sentToken = token
            val req = Request.Builder().url(baseUrl + path).method(method, payload)
                .apply { if (sentToken != null) header("Authorization", "Bearer $sentToken") }
                .build()
            try {
                client.newCall(req).execute().use { res ->
                    val text = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        if (res.code == 401 && sentToken != null) onUnauthorized?.invoke()
                        throw ApiException(res.code, errorMessage(text, res.code))
                    }
                    text
                }
            } catch (e: IOException) {
                throw ApiException(0, "Can't reach the server. Check your internet connection and try again.")
            }
        }

    /** FastAPI errors are `{"detail": "..."}` or, for validation, `{"detail": [{"msg": "..."}]}`. */
    private fun errorMessage(text: String, code: Int): String {
        val detail = runCatching { JSONObject(text).opt("detail") }.getOrNull()
        return when {
            detail is String && detail.isNotBlank() -> detail
            detail is JSONArray && detail.length() > 0 ->
                detail.optJSONObject(0)?.optString("msg")?.takeIf { it.isNotBlank() } ?: "Please check what you entered."
            code == 401 -> "Please sign in again."
            code >= 500 -> "The server had a problem. Please try again shortly."
            else -> "Something went wrong (error $code)."
        }
    }

    private fun obj(vararg pairs: Pair<String, Any?>) = JSONObject().apply {
        for ((k, v) in pairs) if (v != null) put(k, v)
    }

    private fun <T> list(text: String, map: (JSONObject) -> T): List<T> = JSONArray(text).objects().map(map)

    // ---------- Auth ----------
    /** Returns the code itself only when the backend runs with DEV_OTP_ECHO (development). */
    suspend fun requestOtp(phone: String): String? =
        JSONObject(request("POST", "/auth/otp/request", obj("phone" to phone))).optString("dev_code").takeIf { it.isNotBlank() }

    suspend fun verifyOtp(phone: String, code: String): Pair<String, User> {
        val o = JSONObject(request("POST", "/auth/otp/verify", obj("phone" to phone, "code" to code)))
        return o.getString("token") to User.from(o.getJSONObject("user"))
    }

    suspend fun me(): User = User.from(JSONObject(request("GET", "/auth/me")))
    suspend fun updateName(name: String): User = User.from(JSONObject(request("PATCH", "/auth/me", obj("name" to name))))
    suspend fun deleteAccount() {
        request("DELETE", "/auth/me")
    }

    // ---------- Reports ----------
    suspend fun myReports(): List<Report> = list(request("GET", "/reports"), Report::from)
    suspend fun report(id: Int): Report = Report.from(JSONObject(request("GET", "/reports/$id")))

    suspend fun createReport(title: String, description: String, category: String, lat: Double?, lng: Double?, address: String): Report =
        Report.from(JSONObject(request("POST", "/reports", obj(
            "title" to title, "description" to description, "category" to category,
            "lat" to lat, "lng" to lng, "address" to address,
        ))))

    suspend fun uploadPhoto(reportId: Int, jpeg: ByteArray) {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", "photo.jpg", jpeg.toRequestBody("image/jpeg".toMediaType()))
            .build()
        request("POST", "/reports/$reportId/photo", body = body)
    }

    // ---------- Staff (officer / admin) ----------
    suspend fun staffReports(status: String?): List<Report> =
        list(request("GET", "/admin/reports" + if (status != null) "?status=$status" else ""), Report::from)

    suspend fun setStatus(reportId: Int, status: String, note: String): Report =
        Report.from(JSONObject(request("PATCH", "/admin/reports/$reportId/status", obj("status" to status, "note" to note))))

    suspend fun assign(reportId: Int, officerId: Int): Report =
        Report.from(JSONObject(request("POST", "/admin/reports/$reportId/assign", obj("officer_id" to officerId))))

    suspend fun officers(): List<Officer> = list(request("GET", "/admin/officers")) {
        Officer(it.getInt("id"), it.optString("name"), it.optString("phone"), it.optString("role"))
    }

    suspend fun analytics(): Analytics = JSONObject(request("GET", "/admin/analytics")).let {
        Analytics(it.optInt("total"), it.optInt("open"), if (it.isNull("avg_resolution_hours")) null else it.optDouble("avg_resolution_hours"))
    }

    // ---------- Notifications ----------
    suspend fun notifications(): Inbox = JSONObject(request("GET", "/notifications")).let { o ->
        Inbox(o.optInt("unread"), o.getJSONArray("items").objects().map {
            Notice(it.getInt("id"), it.optString("title"), it.optString("body"), it.optString("kind"),
                if (it.isNull("ref_id")) null else it.optInt("ref_id"), it.optBoolean("read"), it.optString("created_at"))
        })
    }

    suspend fun markAllRead() {
        request("POST", "/notifications/read")
    }

    // ---------- Community ----------
    suspend fun groups(): List<Group> = list(request("GET", "/groups")) {
        Group(it.getInt("id"), it.optString("name"), it.optString("description"), it.optInt("members"), it.optBoolean("joined"))
    }

    suspend fun createGroup(name: String, description: String) {
        request("POST", "/groups", obj("name" to name, "description" to description))
    }

    suspend fun joinGroup(id: Int) {
        request("POST", "/groups/$id/join")
    }

    suspend fun leaveGroup(id: Int) {
        request("DELETE", "/groups/$id/join")
    }

    suspend fun posts(groupId: Int): List<Post> = list(request("GET", "/groups/$groupId/posts")) {
        Post(it.getInt("id"), it.optString("author"), it.optString("body"), it.optString("created_at"), it.optInt("comments"))
    }

    suspend fun createPost(groupId: Int, body: String) {
        request("POST", "/groups/$groupId/posts", obj("body" to body))
    }

    suspend fun reportPost(postId: Int, reason: String) {
        request("POST", "/posts/$postId/report", obj("reason" to reason))
    }

    suspend fun comments(postId: Int): List<Comment> = list(request("GET", "/posts/$postId/comments")) {
        Comment(it.getInt("id"), it.optString("author"), it.optString("body"), it.optString("created_at"))
    }

    suspend fun addComment(postId: Int, body: String) {
        request("POST", "/posts/$postId/comments", obj("body" to body))
    }

    // ---------- Gamification ----------
    suspend fun leaderboard(): Leaderboard = JSONObject(request("GET", "/leaderboard")).let { o ->
        val me = o.getJSONObject("me")
        Leaderboard(
            o.getJSONArray("top").objects().map { Ranked(it.optInt("rank"), it.optString("name"), it.optInt("points")) },
            me.optInt("rank"), me.optInt("points"),
        )
    }

    suspend fun gamification(): Gamification = JSONObject(request("GET", "/me/gamification")).let { o ->
        Gamification(
            o.optInt("points"),
            o.getJSONArray("badges").objects().map { Badge(it.optString("code"), it.optString("title")) },
            o.getJSONArray("recent").objects().map { PointEvent(it.optInt("points"), it.optString("reason"), it.optString("at")) },
        )
    }

    // ---------- SOS ----------
    suspend fun contacts(): List<Contact> = list(request("GET", "/sos/contacts")) {
        Contact(it.getInt("id"), it.optString("name"), it.optString("phone"))
    }

    suspend fun addContact(name: String, phone: String) {
        request("POST", "/sos/contacts", obj("name" to name, "phone" to phone))
    }

    suspend fun deleteContact(id: Int) {
        request("DELETE", "/sos/contacts/$id")
    }

    suspend fun sendSos(lat: Double?, lng: Double?, message: String) {
        request("POST", "/sos", obj("lat" to lat, "lng" to lng, "message" to message))
    }

    // ---------- Jal Saathi ----------
    suspend fun chat(message: String): String = JSONObject(request("POST", "/chat", obj("message" to message))).optString("reply")

    suspend fun chatHistory(): List<ChatLine> = list(request("GET", "/chat/history")) {
        ChatLine(it.optString("role") == "user", it.optString("content"))
    }
}

private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
