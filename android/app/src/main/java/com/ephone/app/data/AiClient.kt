package com.ephone.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

object AiClient {
    data class Msg(val role: String, val content: String)

    private const val GEMINI_BASE = "https://generativelanguage.googleapis.com/v1beta/models"

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun chat(prefs: AppPrefs, system: String, msgs: List<Msg>): String = withContext(Dispatchers.IO) {
        val base = prefs.proxyUrl.trim().trimEnd('/')
        val key = prefs.apiKey.trim()
        val model = prefs.model.trim()
        if (base.isBlank() || key.isBlank() || model.isBlank()) {
            throw IllegalStateException("请先到设置里填好接口地址、密钥和模型")
        }
        val temp = prefs.temperature.toDoubleOrNull() ?: 0.8
        val json = "application/json".toMediaType()
        val isGemini = base == GEMINI_BASE

        val request: Request = if (isGemini) {
            val body = JSONObject().apply {
                put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
                put("contents", JSONArray().apply {
                    msgs.forEach { m ->
                        val role = if (m.role == "assistant") "model" else "user"
                        put(JSONObject().put("role", role).put("parts", JSONArray().put(JSONObject().put("text", m.content))))
                    }
                })
                put("generationConfig", JSONObject().put("temperature", temp))
            }
            Request.Builder()
                .url("$base/$model:generateContent?key=$key")
                .post(body.toString().toRequestBody(json))
                .build()
        } else {
            val body = JSONObject().apply {
                put("model", model)
                put("temperature", temp)
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", system))
                    msgs.forEach { m -> put(JSONObject().put("role", m.role).put("content", m.content)) }
                })
            }
            Request.Builder()
                .url("$base/v1/chat/completions")
                .header("Authorization", "Bearer $key")
                .post(body.toString().toRequestBody(json))
                .build()
        }

        http.newCall(request).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException("接口出错 ${resp.code}：$text")
            val root = JSONObject(text)
            val out = if (isGemini) {
                root.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")
                    ?.optJSONArray("parts")?.optJSONObject(0)?.optString("text")
            } else {
                root.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
            }
            if (out.isNullOrBlank()) throw IOException("AI 没有返回内容")
            out.trim()
        }
    }
}
