package com.groupchaos.app.learning

import com.groupchaos.app.data.SupabaseConnection
import com.groupchaos.app.privacy.BackupSettingsSnapshot
import com.groupchaos.app.privacy.BackupWatchWordRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** Short-lived, memory-only session; neither passwords nor tokens are written to disk. */
class CloudSession(val userId: String, val accessToken: String)
data class CloudBackupSnapshot(val theme: String, val hideWidgetDetails: Boolean, val words: List<BackupWatchWordRecord>)

/** Allowlisted payload: chat messages, groups, sender names, cards and vault are never serialized. */
object CloudBackupCodec {
    fun canUploadWord(word: String): Boolean =
        word.count { it.isDigit() } < 7 && !word.contains('@') &&
            !word.contains("://") && !word.contains("www.", ignoreCase = true) &&
            !Regex("(?i)\\b[a-z0-9-]+(?:\\.[a-z0-9-]+)+\\b").containsMatchIn(word)

    fun encode(settings: BackupSettingsSnapshot, words: List<BackupWatchWordRecord>): JSONObject {
        require(words.size <= 1000) { "Too many watch words for cloud backup." }
        return JSONObject().put("version", 1).put("theme", settings.themeModeKey)
            .put("hideWidgetDetails", settings.widgetHideDetails)
            .put("words", JSONArray().apply {
                words.forEach { word ->
                    require(word.word.length in 1..80 && word.normalizedWord.length in 1..80)
                    put(JSONObject().put("word", word.word).put("normalized", word.normalizedWord)
                        .put("enabled", word.isEnabled).put("starter", word.isStarter))
                }
            })
    }

    fun decode(json: JSONObject): CloudBackupSnapshot {
        require(json.getInt("version") == 1) { "Unsupported cloud backup version." }
        val theme = json.getString("theme")
        require(theme in setOf("system", "light", "dark")) { "Invalid backup theme." }
        val rows = json.getJSONArray("words")
        require(rows.length() <= 1000) { "Cloud backup has too many watch words." }
        val words = (0 until rows.length()).map { i ->
            val item = rows.getJSONObject(i)
            val word = item.getString("word")
            val normalized = item.getString("normalized")
            require(word.length in 1..80 && normalized.length in 1..80) { "Invalid backup watch word." }
            BackupWatchWordRecord(word, normalized, item.getBoolean("enabled"), item.getBoolean("starter"), System.currentTimeMillis())
        }
        return CloudBackupSnapshot(theme, json.getBoolean("hideWidgetDetails"), words)
    }
}

object CloudBackupService {
    suspend fun signUp(email: String, password: String): Unit = withContext(Dispatchers.IO) {
        request("/auth/v1/signup", "POST", JSONObject().put("email", email).put("password", password).toString())
    }

    suspend fun signIn(email: String, password: String): CloudSession = withContext(Dispatchers.IO) {
        val response = JSONObject(request("/auth/v1/token?grant_type=password", "POST", JSONObject().put("email", email).put("password", password).toString()))
        val id = response.getJSONObject("user").getString("id")
        UUID.fromString(id)
        CloudSession(id, response.getString("access_token"))
    }

    suspend fun save(session: CloudSession, snapshot: JSONObject): Unit = withContext(Dispatchers.IO) {
        require(CloudBackupCodec.decode(snapshot).words.all { CloudBackupCodec.canUploadWord(it.word) }) {
            "Backup includes a phone number, email address or link."
        }
        val body = JSONObject().put("user_id", session.userId).put("settings", snapshot)
        request("/rest/v1/user_settings?on_conflict=user_id", "POST", body.toString(), session.accessToken,
            mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"))
    }

    suspend fun load(session: CloudSession): CloudBackupSnapshot? = withContext(Dispatchers.IO) {
        val rows = JSONArray(request("/rest/v1/user_settings?select=settings&user_id=eq.${session.userId}", "GET", token = session.accessToken))
        if (rows.length() == 0) null else CloudBackupCodec.decode(rows.getJSONObject(0).getJSONObject("settings"))
    }

    suspend fun deleteAccount(session: CloudSession): Unit = withContext(Dispatchers.IO) {
        request("/functions/v1/delete-account", "POST", "{}", session.accessToken)
    }

    suspend fun signOut(session: CloudSession): Unit = withContext(Dispatchers.IO) {
        request("/auth/v1/logout?scope=local", "POST", "{}", session.accessToken)
    }

    private fun request(path: String, method: String, body: String? = null, token: String? = null, headers: Map<String, String> = emptyMap()): String {
        val connection = URL(SupabaseConnection.URL + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("apikey", SupabaseConnection.PUBLISHABLE_KEY)
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }
            if (body != null) {
                connection.setRequestProperty("Content-Type", "application/json")
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            if (connection.responseCode !in 200..299) throw IOException("Cloud request failed (${connection.responseCode}). Check your connection and sign-in details.")
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val output = StringBuilder()
                val buffer = CharArray(4096)
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    if (output.length + count > 1_000_000) throw IOException("Cloud response is too large.")
                    output.append(buffer, 0, count)
                }
                output.toString()
            }
        } finally {
            connection.disconnect()
        }
    }
}
