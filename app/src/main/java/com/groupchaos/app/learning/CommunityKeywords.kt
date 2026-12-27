package com.groupchaos.app.learning

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.groupchaos.app.GroupChaosApp
import com.groupchaos.app.data.SupabaseConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.TimeUnit

object CommunityKeywords {
    private const val PREFS = "community_keywords"
    private const val WORK = "community_keyword_refresh"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun enabled(context: Context) = prefs(context).getBoolean("enabled", false)
    fun cachedWords(context: Context): Set<String> = prefs(context).getStringSet("words", emptySet())?.toSet() ?: emptySet()
    fun activeWords(context: Context): Set<String> = if (enabled(context)) cachedWords(context) else emptySet()

    fun clear(context: Context) {
        setEnabled(context, false)
        prefs(context).edit().clear().apply()
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("enabled", enabled).apply()
        val manager = WorkManager.getInstance(context)
        if (enabled) {
            val work = PeriodicWorkRequestBuilder<CommunityKeywordWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            manager.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, work)
        } else manager.cancelUniqueWork(WORK)
    }

    suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
        val all = linkedSetOf<String>()
        for (offset in 0 until 5000 step 500) {
            val response = request("/rest/v1/shared_keywords?select=word&order=word.asc&limit=500&offset=$offset")
            val page = JSONArray(response)
            for (i in 0 until page.length()) {
                val word = page.getJSONObject(i).getString("word").trim()
                if (word.length in 1..80) all.add(word)
            }
            if (page.length() < 500) break
        }
        // A disabled option must not be silently re-enabled by an in-flight request.
        if (enabled(context)) prefs(context).edit().putStringSet("words", all).apply()
    }

    suspend fun submit(words: List<String>, requestId: UUID) = withContext(Dispatchers.IO) {
        val body = submissionBody(words, requestId)
        request("/rest/v1/rpc/submit_keyword_suggestions", body.toString())
    }

    internal fun submissionBody(words: List<String>, requestId: UUID): JSONObject {
        require(words.size in 1..10 && words.distinct().size == words.size)
        require(words.all { it.matches(Regex("[\\p{L}]{3,32}")) && it == it.lowercase(java.util.Locale.ROOT) })
        return JSONObject().put("p_request_id", requestId.toString()).put("p_words", JSONArray(words))
    }

    private fun request(path: String, body: String? = null): String {
        val connection = URL(SupabaseConnection.URL + path).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("apikey", SupabaseConnection.PUBLISHABLE_KEY)
            if (body != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            if (connection.responseCode !in 200..299) throw IOException("Community service unavailable (${connection.responseCode})")
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val result = StringBuilder()
                val buffer = CharArray(4096)
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    if (result.length + count > 1_000_000) throw IOException("Response too large")
                    result.append(buffer, 0, count)
                }
                result.toString()
            }
        } finally { connection.disconnect() }
    }
}

class CommunityKeywordWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!CommunityKeywords.enabled(applicationContext)) return Result.success()
        return try {
            CommunityKeywords.refresh(applicationContext)
            (applicationContext as GroupChaosApp).repository.reevaluateStoredMessages()
            Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { Result.retry() }
    }
}
