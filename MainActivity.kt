package com.mucahit.rabia

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var tts: TextToSpeech
    private lateinit var statusText: TextView
    private lateinit var responseText: TextView
    private lateinit var inputApiKey: EditText
    private lateinit var inputPrompt: EditText
    private var isTtsReady = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms[Manifest.permission.RECORD_AUDIO] == true) {
            startWakeService()
        } else {
            statusText.text = "Mikrofon izni verilmedi!"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        responseText = findViewById(R.id.responseText)
        inputApiKey = findViewById(R.id.inputApiKey)
        inputPrompt = findViewById(R.id.inputPrompt)

        val prefs = getSharedPreferences("rabia_prefs", Context.MODE_PRIVATE)
        inputApiKey.setText(prefs.getString("gemini_api_key", ""))

        tts = TextToSpeech(this, this)

        findViewById<Button>(R.id.btnSend).setOnClickListener {
            val prompt = inputPrompt.text.toString().trim()
            if (prompt.isNotEmpty()) {
                inputPrompt.setText("")
                askGeminiAndSpeak(prompt)
            }
        }

        findViewById<Button>(R.id.btnStartService).setOnClickListener {
            saveApiKey()
            checkPermissionsAndStart()
        }

        findViewById<Button>(R.id.btnStopService).setOnClickListener {
            stopService(Intent(this, RabiaWakeService::class.java))
            statusText.text = "Uyandırma servisi durduruldu."
        }

        handleWakeIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWakeIntent(intent)
    }

    private fun saveApiKey() {
        val prefs = getSharedPreferences("rabia_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("gemini_api_key", inputApiKey.text.toString().trim()).apply()
    }

    private fun handleWakeIntent(intent: Intent?) {
        if (intent?.action == RabiaWakeService.ACTION_WAKE_TRIGGERED) {
            val command = intent.getStringExtra("command").orEmpty()
            statusText.text = "✨ Hey Rabia algılandı!"
            if (command.isBlank()) {
                val greeting = "Dinliyorum, nasıl yardımcı olabilirim?"
                responseText.text = greeting
                speakFemale(greeting)
            } else {
                askGeminiAndSpeak(command)
            }
        }
    }

    private fun askGeminiAndSpeak(prompt: String) {
        saveApiKey()
        val apiKey = inputApiKey.text.toString().trim()
        responseText.text = "Düşünüyorum..."
        lifecycleScope.launch {
            val reply = GeminiClient.ask(apiKey, prompt)
            responseText.text = reply
            speakFemale(reply)
        }
    }

    private fun checkPermissionsAndStart() {
        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            startWakeService()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun startWakeService() {
        val intent = Intent(this, RabiaWakeService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        statusText.text = "🟢 Arka planda 'Hey Rabia' bekleniyor..."
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val tr = Locale("tr", "TR")
            tts.language = tr
            val femaleVoice = tts.voices?.firstOrNull {
                it.locale.language == "tr" && (
                    it.name.contains("female", true) ||
                    it.name.contains("tr-tr-x-tmc", true) ||
                    it.name.contains("tr-tr-x-ama", true)
                )
            }
            if (femaleVoice != null) tts.voice = femaleVoice
            tts.setPitch(1.12f)
            tts.setSpeechRate(1.0f)
            isTtsReady = true
        }
    }

    private fun speakFemale(text: String) {
        if (isTtsReady) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "rabia_reply")
        }
    }

    override fun onDestroy() {
        tts.stop()
        tts.shutdown()
        super.onDestroy()
    }
}
