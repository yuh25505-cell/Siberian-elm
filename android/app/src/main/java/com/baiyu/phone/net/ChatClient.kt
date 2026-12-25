package com.baiyu.phone.net

import kotlin.coroutines.cancellation.CancellationException
import com.baiyu.phone.data.settings.ErrorLog
import com.baiyu.phone.common.ImageMark
import com.baiyu.phone.data.settings.ApiConfig
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 只负责和AI接口通话：一次发出去，等整段回复回来（和网页版一样不是边生成边显示）。 */
class ChatClient {

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    /** turns 里每项是 角色(user/assistant) 对 文字。 */
    suspend fun complete(cfg: ApiConfig, system: String, turns: List<Pair<String, String>>): String {
        val gemini = cfg.isGemini
        if (!gemini && BLOCKED_SITES.any { cfg.baseUrl.contains(it, ignoreCase = true) }) {
            throw IOException("API 请求已被拦截，因为该站点在黑名单中")
        }
        val prompt = ImageMark.strip(system)
        // 只带最近几张图，免得每次请求越来越大
        val recent = turns.flatMap { ImageMark.paths(it.second) }.takeLast(MAX_IMAGES).toSet()
        val request = if (gemini) {
            geminiRequest(cfg, prompt, turns, recent)
        } else {
            compatRequest(cfg, prompt, turns, recent)
        }
        try {
            val raw = send(request)
            val text = if (gemini) readGemini(raw) else readCompat(raw)
            if (text.isBlank()) throw IOException("接口没有返回内容")
            return text
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ErrorLog.add("接口出错", e.message ?: e.javaClass.simpleName)
            throw e
        }
    }

    /** 这段话里要带上的图片，转成 base64；文件没了就跳过。 */
    private fun images(text: String, recent: Set<String>): List<String> =
        ImageMark.paths(text).filter { it in recent && File(it).isFile }
            .map { android.util.Base64.encodeToString(File(it).readBytes(), android.util.Base64.NO_WRAP) }

    private fun compatRequest(
        cfg: ApiConfig,
        system: String,
        turns: List<Pair<String, String>>,
        recent: Set<String>
    ): Request {
        val messages = JSONArray()
        if (system.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", system))
        }
        turns.forEach { (role, text) ->
            val pictures = images(text, recent)
            val clean = ImageMark.strip(text)
            val content: Any = if (pictures.isEmpty()) {
                clean
            } else {
                JSONArray().put(JSONObject().put("type", "text").put("text", clean)).also { parts ->
                    pictures.forEach { data ->
                        parts.put(
                            JSONObject().put("type", "image_url")
                                .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$data"))
                        )
                    }
                }
            }
            messages.put(JSONObject().put("role", role).put("content", content))
        }
        val body = JSONObject()
            .put("model", cfg.model)
            .put("messages", messages)
            .put("temperature", cfg.temperature.toDouble())
            .put("stream", false)
        return Request.Builder()
            .url(cfg.baseUrl.trim().trimEnd('/') + "/v1/chat/completions")
            .header("Authorization", "Bearer ${cfg.pickKey()}")
            .post(body.toString().toRequestBody(JSON))
            .build()
    }

    private fun geminiRequest(
        cfg: ApiConfig,
        system: String,
        turns: List<Pair<String, String>>,
        recent: Set<String>
    ): Request {
        val merged = mutableListOf<Pair<String, String>>()
        for ((role, text) in turns) {
            val r = if (role == "assistant") "model" else "user"
            if (merged.isNotEmpty() && merged.last().first == r) {
                merged[merged.lastIndex] = r to (merged.last().second + "\n" + text)
            } else {
                merged.add(r to text)
            }
        }
        val contents = JSONArray()
        merged.forEach { (role, text) ->
            val parts = JSONArray().put(JSONObject().put("text", ImageMark.strip(text)))
            images(text, recent).forEach { data ->
                parts.put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject().put("mime_type", "image/jpeg").put("data", data)
                    )
                )
            }
            contents.put(JSONObject().put("role", role).put("parts", parts))
        }
        val body = JSONObject()
            .put("contents", contents)
            .put("generationConfig", JSONObject().put("temperature", cfg.temperature.toDouble()))
        if (system.isNotBlank()) {
            body.put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system)))
            )
        }
        return Request.Builder()
            .url("${ApiConfig.GEMINI_URL}/${cfg.model}:generateContent?key=${cfg.pickKey()}")
            .post(body.toString().toRequestBody(JSON))
            .build()
    }

    private fun readCompat(raw: String): String {
        val message = JSONObject(raw).optJSONArray("choices")
            ?.optJSONObject(0)?.optJSONObject("message") ?: return ""
        return if (message.isNull("content")) "" else message.getString("content")
    }

    private fun readGemini(raw: String): String {
        val parts = JSONObject(raw).optJSONArray("candidates")
            ?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            sb.append(parts.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString()
    }

    private suspend fun send(request: Request): String = suspendCancellableCoroutine { cont ->
        val call = http.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use {
                        val text = it.body?.string().orEmpty()
                        if (it.isSuccessful) {
                            if (cont.isActive) cont.resume(text)
                        } else if (cont.isActive) {
                            cont.resumeWithException(IOException("接口返回 ${it.code}：${text.take(200)}"))
                        }
                    }
                } catch (e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }
            }
        })
    }

    private companion object {
        val JSON = "application/json".toMediaType()
        const val MAX_IMAGES = 3
        val BLOCKED_SITES = listOf("api.pisces.ink", "aiapi.qzz.io", "api520.pro", "api521.pro", "api522.pro")
    }
}
