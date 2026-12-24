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
 * مزود OpenAI (ChatGPT). ملحوظة: مفيش free tier حقيقي مستمر هنا غالبًا،
 * بس بنسيبه جاهز في حالة توفر مفتاح (تجربة مجانية أو رصيد).
 */
class OpenAIProvider(private val apiKey: String) : AIProvider {

    override val name = "OpenAI"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    override fun isConfigured() = apiKey.isNotBlank()

    override suspend fun ask(prompt: String): String = withContext(Dispatchers.IO) {
        val url = "https://api.openai.com/v1/chat/completions"

        val body = JSONObject().apply {
            put("model", "gpt-4o-mini")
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
                throw RuntimeException("OpenAI error ${response.code}: $raw")
            }
            val json = JSONObject(raw)
            json.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
        }
    }
}
