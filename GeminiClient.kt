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
                    return@withContext "API hatası (${response.code}): Lütfen biraz bekleyip tekrar dene."
                }
                val json = JSONObject(raw)
                val extracted = extractText(json)
                if (!extracted.isNullOrBlank()) {
                    extracted.trim()
                } else {
                    raw
                }
            }
        } catch (e: Exception) {
            "Bağlantı hatası: ${e.localizedMessage ?: "Bilinmeyen hata"}"
        }
    }

    // Interactions API'nin farklı JSON yapılarından sadece yanıt metnini ayıklar
    private fun extractText(obj: Any?): String? {
        when (obj) {
            is JSONObject -> {
                val type = obj.optString("type")
                if (type != "thought" && obj.has("text")) {
                    val t = obj.optString("text")
                    if (t.isNotBlank()) return t
                }
                // Bilinen dizileri sondan başa tara (son yanıt her zaman asıl cevaptır)
                listOf("outputs", "output", "steps", "candidates", "parts").forEach { key ->
                    val arr = obj.optJSONArray(key)
                    if (arr != null) {
                        for (i in arr.length() - 1 downTo 0) {
                            val found = extractText(arr.opt(i))
                            if (!found.isNullOrBlank()) return found
                        }
                    }
                }
                obj.optJSONObject("content")?.let { c ->
                    extractText(c)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in obj.length() - 1 downTo 0) {
                    val found = extractText(obj.opt(i))
                    if (!found.isNullOrBlank()) return found
                }
            }
        }
        return null
    }
}
