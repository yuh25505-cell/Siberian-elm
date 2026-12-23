package com.baiyu.phone.ui.call

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.domain.call.CallState
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File

private val Blue = Color(0xFF007AFF)
private val http = OkHttpClient()

/** 语音设置借用查岗的存放处，会一起进备份。 */
private const val KEY = "voice"
private val aside = Regex("""\(.*?\)|（.*?）|【.*?】""")

/** 向 MiniMax 要语音，存成临时文件。 */
private fun synth(ctx: Context, cfg: JSONObject, voiceId: String, text: String): File {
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
    return File(ctx.cacheDir, "voice.mp3").apply { writeBytes(bytes) }
}

/** 通话页右上角的“声音”：设置语音，并把单聊里对方的新话念出来。 */
@Composable
internal fun CallVoice(s: CallState, visual: Boolean, modifier: Modifier) {
    if (s.group) return
    val ctx = LocalContext.current.applicationContext
    val store = remember { KkStore.get(ctx) }
    val all by store.monitors.collectAsStateWithLifecycle()
    val cfg = all[KEY] ?: JSONObject()
    val voiceId = cfg.optJSONObject("ids")?.optString(s.cid).orEmpty()
    var editing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val player = remember { MediaPlayer() }
    DisposableEffect(Unit) { onDispose { player.release() } }

    var seen by remember(s.cid) { mutableStateOf(s.lines.lastOrNull()) }
    LaunchedEffect(s.lines.lastOrNull()) {
        val line = s.lines.lastOrNull() ?: return@LaunchedEffect
        if (line == seen) return@LaunchedEffect
        seen = line
        val text = line.content.replace(aside, "").trim()
        if (line.role != "assistant" || voiceId.isBlank() || text.isEmpty() || cfg.optString("apiKey").isBlank()) return@LaunchedEffect
        try {
            val file = withContext(Dispatchers.IO) { synth(ctx, cfg, voiceId, text) }
            player.reset()
            player.setDataSource(file.path)
            player.prepare()
            player.start()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "语音播放失败：${e.message}"
        }
    }

    Text("声音", color = if (visual) Color.White else Blue, fontSize = 16.sp, modifier = modifier.clickable { editing = true }.padding(12.dp))
    if (editing) VoiceDialog(cfg, s.cid, voiceId, onDismiss = { editing = false }) {
        store.putMonitor(KEY, it)
        editing = false
    }
    error?.let { AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }), onDismiss = { error = null }) }
}

@Composable
private fun VoiceDialog(cfg: JSONObject, cid: String, voiceId: String, onDismiss: () -> Unit, onSave: (JSONObject) -> Unit) {
    var group by remember { mutableStateOf(cfg.optString("groupId")) }
    var key by remember { mutableStateOf(cfg.optString("apiKey")) }
    var model by remember { mutableStateOf(cfg.optString("model").ifBlank { "speech-01-turbo" }) }
    var voice by remember { mutableStateOf(voiceId) }
    var abroad by remember { mutableStateOf(cfg.optString("provider") == "io") }
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(14.dp)).background(colors.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("语音", color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.CenterHorizontally))
                Field("Group ID", group) { group = it }
                Field("API Key", key, secret = true) { key = it }
                Field("模型", model) { model = it }
                Field("音色 ID", voice) { voice = it }
                Row(Modifier.clip(RoundedCornerShape(9.dp)).background(colors.surfaceVariant).padding(2.dp)) {
                    listOf(false to "国内", true to "国际").forEach { (value, label) ->
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(7.dp))
                                .background(if (abroad == value) colors.surface else Color.Transparent)
                                .clickable { abroad = value }.padding(6.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(label, color = colors.onSurface, fontSize = 14.sp) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth()) {
                Box(Modifier.weight(1f).clickable(onClick = onDismiss).padding(12.dp), contentAlignment = Alignment.Center) {
                    Text("取消", color = Blue, fontSize = 17.sp)
                }
                Box(
                    Modifier.weight(1f).clickable {
                        val next = JSONObject(cfg.toString())
                        val ids = next.optJSONObject("ids") ?: JSONObject()
                        onSave(
                            next.put("groupId", group.trim()).put("apiKey", key.trim()).put("model", model.trim())
                                .put("provider", if (abroad) "io" else "cn").put("ids", ids.put(cid, voice.trim()))
                        )
                    }.padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("保存", color = Blue, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun Field(label: String, value: String, secret: Boolean = false, onChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(colors.surfaceVariant).padding(10.dp)) {
        Text(label, color = colors.onSurfaceVariant, fontSize = 15.sp, modifier = Modifier.width(80.dp))
        BasicTextField(
            value, onChange,
            singleLine = true,
            textStyle = TextStyle(color = colors.onSurface, fontSize = 15.sp),
            cursorBrush = SolidColor(Blue),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.weight(1f),
        )
    }
}
