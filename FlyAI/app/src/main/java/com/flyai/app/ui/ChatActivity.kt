package com.flyai.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Button
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.flyai.app.FlyAIApp
import com.flyai.app.R
import com.flyai.app.service.FloatingBubbleService
import com.flyai.app.voice.VoiceManager
import kotlinx.coroutines.launch

/**
 * شاشة شفافة صغيرة بتفتح فوق أي تطبيق لما تدوس على الأيقونة العائمة.
 * فيها حقل نص + زرار ميكروفون + زرار إرسال، وبترد بالنص والصوت مع بعض.
 */
class ChatActivity : AppCompatActivity() {

    private lateinit var inputText: EditText
    private lateinit var responseText: TextView
    private lateinit var metaText: TextView
    private lateinit var btnSend: Button
    private lateinit var btnMic: ImageButton

    // نفس نسخة الصوت المشتركة اللي الأيقونة العائمة بتستخدمها
    private val voiceManager: VoiceManager
        get() = (application as FlyAIApp).voiceManager

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListening()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chat)

        inputText = findViewById(R.id.inputText)
        responseText = findViewById(R.id.responseText)
        metaText = findViewById(R.id.metaText)
        btnSend = findViewById(R.id.btnSend)
        btnMic = findViewById(R.id.btnMic)

        btnSend.setOnClickListener {
            val question = inputText.text.toString().trim()
            if (question.isNotEmpty()) {
                askAI(question)
            }
        }

        btnMic.setOnClickListener {
            val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (hasMic) startListening() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }

        // لو المستخدم دوس برة الكارد (على الخلفية الشفافة) نقفل الشاشة
        findViewById<android.view.View>(android.R.id.content).setOnClickListener { finish() }

        // لو الأيقونة العائمة سمعت سؤال بالصوت، يجيلنا هنا جاهز ونرسله على طول
        val prefill = intent.getStringExtra(FloatingBubbleService.EXTRA_PREFILL_QUESTION)
        if (!prefill.isNullOrBlank()) {
            inputText.setText(prefill)
            if (intent.getBooleanExtra(FloatingBubbleService.EXTRA_AUTO_SEND, false)) {
                askAI(prefill)
            }
        }
    }

    private fun startListening() {
        responseText.text = "بسمعك…"
        voiceManager.startListening(
            onResult = { text ->
                inputText.setText(text)
                askAI(text)
            },
            onError = { error ->
                responseText.text = error
            }
        )
    }

    private fun askAI(question: String) {
        responseText.text = getString(R.string.thinking)
        metaText.visibility = android.view.View.GONE
        val aiManager = (application as FlyAIApp).aiManager

        if (aiManager.configuredProviderNames.isEmpty()) {
            responseText.text = "مفيش مفتاح API متظبط. افتح التطبيق الرئيسي → إعدادات مفاتيح الذكاء الاصطناعي، وحط مفتاح."
            return
        }

        lifecycleScope.launch {
            val result = aiManager.fastestAnswer(question)
            responseText.text = result.text
            if (result.success) {
                voiceManager.speak(result.text)
                metaText.text = "رد من ${result.providerName} • ${result.latencyMs} ملي ثانية"
                metaText.visibility = android.view.View.VISIBLE
            }
            inputText.setText("")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // الصوت دلوقتي نسخة مشتركة على مستوى التطبيق، فمش بنقفلها هنا
        // عشان الأيقونة العائمة برة ممكن لسه محتاجاها
    }
}
