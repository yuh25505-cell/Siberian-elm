package com.baiyu.phone.ui.chat

import android.media.MediaPlayer
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.kk.KkStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File

private val http = OkHttpClient()
private val aside = Regex("""\(.*?\)|（.*?）|【.*?】""")

/** 语音条展开时用 MiniMax 念出来，收起就停。没设置语音时只看文字。设置和通话里的“声音”是同一份。 */
@Composable
internal fun VoicePlayback(m: MessageEntity, open: Boolean) {
    if (!open || m.role == "user") return
    val ctx = LocalContext.current.applicationContext
    LaunchedEffect(m.id) {
        val cfg = KkStore.get(ctx).monitors.value["voice"] ?: return@LaunchedEffect
        val voiceId = cfg.optJSONObject("ids")?.optString(m.sender.ifBlank { m.characterId }).orEmpty()
        val text = m.content.replace(aside, "").trim()
        if (voiceId.isBlank() || cfg.optString("apiKey").isBlank() || text.isEmpty()) return@LaunchedEffect
        val player = MediaPlayer()
        try {
            val file = withContext(Dispatchers.IO) {
                val host = if (cfg.optString("provider") == "io") "https://api.minimax.io" else "https://api.minimaxi.com"
                val body = JSONObject()
                    .put("model", cfg.optString("model").ifBlank { "speech-01-turbo" })
                    .put("text", text)
                    .put("voice_setting", JSONObject().put("voice_id", voiceId).put("speed", 1.0))
                val request = Request.Builder()
                    .url("$host/v1/t2a_v2?GroupId=${cfg.optString("groupId")}")
                    .header("Authorization", "Bearer ${cfg.optString("apiKey")}")
                    .post(body.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                val result = http.newCall(request).execute().use { JSONObject(it.body!!.string()) }
                val hex = result.optJSONObject("data")?.optString("audio").orEmpty()
                if (hex.isEmpty()) error(result.optJSONObject("base_resp")?.optString("status_msg") ?: "没有拿到声音")
                val bytes = ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
                File(ctx.cacheDir, "voice_${m.id}.mp3").apply { writeBytes(bytes) }
            }
            player.setDataSource(file.path)
            player.prepare()
            player.start()
            kotlinx.coroutines.awaitCancellation()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Toast.makeText(ctx, "语音播放失败：${e.message}", Toast.LENGTH_SHORT).show()
        } finally {
            player.release()
        }
    }
}
