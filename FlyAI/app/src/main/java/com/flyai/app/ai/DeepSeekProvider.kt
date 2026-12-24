package com.flyai.app.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * مزود DeepSeek. متوافق مع صيغة OpenAI Chat Completions.
 * احصل على المفتاح من: https://platform.deepseek.com/api_keys
 */
class DeepSeekProvider(private val apiKey: String) : AIProvider {

    override val name = "DeepSeek"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    override fun isConfigured() = apiKey.isNotBlank()

    override suspend fun ask(prompt: String): String = withContext(Dispatchers.IO) {
        val url = "https://api.deepseek.com/chat/completions"

        val body = JSONObject().apply {
            put("model", "deepseek-chat")
            put("messages", JSONArray().put(
                JSONObject().put("role", "user").put("content", prompt)
            ))
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $apiKey")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string() ?: ""
            if (!response.isSuccessful) {
                throw RuntimeException("DeepSeek error ${response.code}: $raw")
            }
            val json = JSONObject(raw)
            json.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
        }
    }
}
