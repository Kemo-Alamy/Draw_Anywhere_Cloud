package com.flyai.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.flyai.app.FlyAIApp
import com.flyai.app.R
import com.flyai.app.data.ApiKeyStore

/**
 * شاشة بسيطة تحط فيها مفاتيح الـ API بتاعتك بنفسك، تتخزن على الموبايل،
 * وتتبدّل في أي وقت من غير ما تحتاج تعمل build جديد للتطبيق.
 */
class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val inputGemini = findViewById<EditText>(R.id.inputGemini)
        val inputDeepSeek = findViewById<EditText>(R.id.inputDeepSeek)
        val inputOpenAI = findViewById<EditText>(R.id.inputOpenAI)
        val btnSave = findViewById<Button>(R.id.btnSaveKeys)
        val statusText = findViewById<TextView>(R.id.savedStatusText)
        val linkGemini = findViewById<TextView>(R.id.linkGemini)
        val linkDeepSeek = findViewById<TextView>(R.id.linkDeepSeek)

        inputGemini.setText(ApiKeyStore.getGemini(this))
        inputDeepSeek.setText(ApiKeyStore.getDeepSeek(this))
        inputOpenAI.setText(ApiKeyStore.getOpenAI(this))

        linkGemini.setOnClickListener {
            openUrl("https://aistudio.google.com/app/apikey")
        }
        linkDeepSeek.setOnClickListener {
            openUrl("https://platform.deepseek.com/api_keys")
        }

        btnSave.setOnClickListener {
            ApiKeyStore.save(
                this,
                inputGemini.text.toString(),
                inputDeepSeek.text.toString(),
                inputOpenAI.text.toString()
            )
            (application as FlyAIApp).rebuildAIManager()

            val configured = (application as FlyAIApp).aiManager.configuredProviderNames
            statusText.text = if (configured.isEmpty()) {
                "⚠️ محطتش ولا مفتاح — مفيش موديل هيقدر يرد"
            } else {
                "✅ اتحفظ. الموديلات الشغالة دلوقتي: ${configured.joinToString(", ")}"
            }
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            // مفيش متصفح متاح، نتجاهل بهدوء
        }
    }
}
