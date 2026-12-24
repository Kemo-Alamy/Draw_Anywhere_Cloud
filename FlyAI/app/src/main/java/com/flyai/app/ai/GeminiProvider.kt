package com.flyai.app.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * مزود Google Gemini. بيستخدم gemini-3.5-flash (أحدث جيل متاح وقت كتابة الكود -
 * ديسمبر 2026) مع تفعيل Google Search Grounding، يعني بيقدر يجاوب على أسئلة
 * حقيقية عن أحداث جارية وحاجات حالية مش بس من معرفته القديمة.
 * احصل على المفتاح من: https://aistudio.google.com/app/apikey
 */
class GeminiProvider(private val apiKey: String) : AIProvider {

    override val name = "Gemini"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    override fun isConfigured() = apiKey.isNotBlank()

    override suspend fun ask(prompt: String): String = withContext(Dispatchers.IO) {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey"

        val body = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(
                    JSONObject().put("text", prompt)
                ))
            ))
            // بتفعيل بحث جوجل الحقيقي - عشان يقدر يجاوب على أي سؤال محتاج معلومة
            // حالية أو حقيقة مش موجودة في تدريبه الأصلي
            put("tools", JSONArray().put(
                JSONObject().put("google_search", JSONObject())
            ))
        }

        val request = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        // لو حصل 429 (تجاوز الحد)، نستنى شوية ونجرب مرة واحدة تانية بدل
        // ما نسيب الموديل ده كله فاشل من أول ضربة
        var attempt = 0
        while (true) {
            attempt++
            val raw: String
            val code: Int
            client.newCall(request).execute().use { response ->
                raw = response.body?.string() ?: ""
                code = response.code
            }
            if (code == 429 && attempt == 1) {
                delay(2500)
                continue
            }
            if (code !in 200..299) {
                throw RuntimeException("Gemini error $code: $raw")
            }
            val json = JSONObject(raw)
            return@withContext json.getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")
        }
    }
}
