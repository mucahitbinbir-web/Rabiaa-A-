package com.mucahit.rabia

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun ask(apiKey: String, prompt: String): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext "Lütfen önce yukarıdaki kutucuğa Groq API anahtarını (gsk_...) gir."
        }
        try {
            val url = "https://api.groq.com/openai/v1/chat/completions"

            val messages = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", "Senin adın Rabia. Kullanıcının sıcak, doğal ve samimi Türkçe konuşan kişisel yapay zekâ asistanısın. Yanıtların sesli okunacağı için kısa, anlaşılır ve doğal olsun.")
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                })
            }

            val payload = JSONObject().apply {
                put("model", "llama-3.3-70b-versatile")
                put("messages", messages)
                put("temperature", 0.7)
            }

            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(url)
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext "API hatası (${response.code}): $raw"
                }
                val json = JSONObject(raw)
                val choices = json.optJSONArray("choices")
                if (choices != null && choices.length() > 0) {
                    val content = choices.optJSONObject(0)
                        ?.optJSONObject("message")
                        ?.optString("content")
                    if (!content.isNullOrBlank()) {
                        return@withContext content.trim()
                    }
                }
                raw
            }
        } catch (e: Exception) {
            "Bağlantı hatası: ${e.localizedMessage ?: "Bilinmeyen hata"}"
        }
    }
}
