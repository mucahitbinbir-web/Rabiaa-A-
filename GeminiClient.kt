package com.mucahit.rabia

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun ask(apiKey: String, prompt: String): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext "Lütfen önce yukarıdaki kutucuğa Gemini API anahtarını gir."
        }
        try {
            val url = "https://generativelanguage.googleapis.com/v1beta/interactions"
            val fullPrompt = "Senin adın Rabia. Kullanıcının sıcak, doğal ve samimi Türkçe konuşan kişisel yapay zekâ asistanısın. Yanıtların sesli okunacağı için kısa, anlaşılır ve doğal olsun.\n\nKullanıcı: $prompt"

            val payload = JSONObject().apply {
                put("model", "gemini-4-hydrogen")
                put("input", fullPrompt)
            }

            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(url)
                .addHeader("Content-Type", "application/json")
                .addHeader("x-goog-api-key", apiKey.trim())
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext "API hatası (${response.code}): $raw"
                }
                val json = JSONObject(raw)
                // Interactions API yanıtını oku
                val outputs = json.optJSONArray("outputs")
                if (outputs != null && outputs.length() > 0) {
                    val last = outputs.optJSONObject(outputs.length() - 1)
                    val text = last?.optString("text")
                    if (!text.isNullOrBlank()) return@withContext text.trim()
                }
                val directText = json.optString("text")
                if (directText.isNotBlank()) return@withContext directText.trim()

                raw
            }
        } catch (e: Exception) {
            "Bağlantı hatası: ${e.localizedMessage ?: "Bilinmeyen hata"}"
        }
    }
}
