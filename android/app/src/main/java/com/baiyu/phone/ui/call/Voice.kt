package com.baiyu.phone.ui.call

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import java.util.Locale

private val Blue = Color(0xFF007AFF)
private val http = OkHttpClient()

/** 语音设置借用查岗的存放处，会一起进备份。 */
private const val KEY = "voice"
private val aside = Regex("""\(.*?\)|（.*?）|【.*?】""")

/** 可选的语音模型，和网页版一样。 */
private val models = listOf(
    "speech-2.6-hd", "speech-2.6-turbo", "speech-02-hd", "speech-02-turbo", "speech-01-hd", "speech-01-turbo"
)

/** 语言增强的选项，和网页版一样：发给接口的值 对 显示的名字。 */
private val boosts = listOf(
    "" to "无（默认）", "auto" to "自动判断", "Chinese" to "中文普通话", "Chinese,Yue" to "粤语",
    "English" to "英语", "Japanese" to "日语", "Korean" to "韩语", "French" to "法语", "Spanish" to "西班牙语",
    "Arabic" to "阿拉伯语", "Russian" to "俄语", "Portuguese" to "葡萄牙语", "German" to "德语",
    "Turkish" to "土耳其语", "Dutch" to "荷兰语", "Ukrainian" to "乌克兰语", "Vietnamese" to "越南语",
    "Indonesian" to "印尼语", "Italian" to "意大利语", "Thai" to "泰语", "Polish" to "波兰语",
    "Romanian" to "罗马尼亚语", "Greek" to "希腊语", "Czech" to "捷克语", "Finnish" to "芬兰语",
    "Hindi" to "印地语", "Bulgarian" to "保加利亚语", "Danish" to "丹麦语", "Hebrew" to "希伯来语",
    "Malay" to "马来语", "Persian" to "波斯语", "Slovak" to "斯洛伐克语", "Swedish" to "瑞典语",
    "Croatian" to "克罗地亚语", "Filipino" to "菲律宾语", "Hungarian" to "匈牙利语", "Norwegian" to "挪威语",
    "Slovenian" to "斯洛文尼亚语", "Catalan" to "加泰罗尼亚语", "Nynorsk" to "新挪威语", "Tamil" to "泰米尔语",
    "Afrikaans" to "南非语"
)

/** 发给 MiniMax 的内容：语速和语言增强按角色各自记。通话和聊天语音条都用它。 */
internal fun voiceBody(cfg: JSONObject, cid: String, voiceId: String, text: String): JSONObject {
    val speed = cfg.optJSONObject("speeds")?.optDouble(cid, 1.0) ?: 1.0
    val body = JSONObject()
        .put("model", cfg.optString("model").ifBlank { "speech-01-turbo" })
        .put("text", text)
        .put("voice_setting", JSONObject().put("voice_id", voiceId).put("speed", speed))
    val boost = cfg.optJSONObject("boosts")?.optString(cid).orEmpty()
    if (boost.isNotEmpty()) body.put("language_boost", boost)
    return body
}

/** 向 MiniMax 要语音，存成临时文件。通话和聊天语音条共用，name 用来区分文件，免得互相覆盖。 */
internal fun synth(ctx: Context, cfg: JSONObject, cid: String, voiceId: String, text: String, name: String = "voice"): File {
    val host = if (cfg.optString("provider") == "io") "https://api.minimax.io" else "https://api.minimaxi.com"
    val body = voiceBody(cfg, cid, voiceId, text)
    val request = Request.Builder()
        .url("$host/v1/t2a_v2?GroupId=${cfg.optString("groupId")}")
        .header("Authorization", "Bearer ${cfg.optString("apiKey")}")
        .post(body.toString().toRequestBody("application/json".toMediaType()))
        .build()
    val result = http.newCall(request).execute().use { JSONObject(it.body!!.string()) }
    val hex = result.optJSONObject("data")?.optString("audio").orEmpty()
    if (hex.isEmpty()) error(result.optJSONObject("base_resp")?.optString("status_msg") ?: "没有拿到声音")
    val bytes = ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    return File(ctx.cacheDir, "$name.mp3").apply { writeBytes(bytes) }
}

/**
 * 把单聊通话里对方的新话念出来；showButton 时在通话页右上角显示“声音”设置。
 * 通话缩小成浮窗后仍然保留着，所以会继续念。
 */
@Composable
internal fun CallVoice(s: CallState, visual: Boolean, showButton: Boolean, modifier: Modifier) {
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
            val file = withContext(Dispatchers.IO) { synth(ctx, cfg, s.cid, voiceId, text) }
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

    if (showButton) {
        Text("声音", color = if (visual) Color.White else Blue, fontSize = 16.sp, modifier = modifier.clickable { editing = true }.padding(12.dp))
    }
    if (editing && showButton) VoiceDialog(cfg, s.cid, voiceId, onDismiss = { editing = false }) {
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
    var speed by remember {
        mutableStateOf(Math.round((cfg.optJSONObject("speeds")?.optDouble(cid, 1.0) ?: 1.0) * 10).toInt())
    }
    var boost by remember { mutableStateOf(cfg.optJSONObject("boosts")?.optString(cid).orEmpty()) }
    var picking by remember { mutableStateOf(false) }
    var pickingModel by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(14.dp)).background(colors.surface)) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("语音", color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.CenterHorizontally))
                Field("Group ID", group) { group = it }
                Field("API Key", key, secret = true) { key = it }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(colors.surfaceVariant)
                        .clickable { pickingModel = !pickingModel }.padding(10.dp)
                ) {
                    Text("模型", color = colors.onSurfaceVariant, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(model, color = Blue, fontSize = 15.sp)
                }
                if (pickingModel) {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(colors.surfaceVariant)) {
                        models.forEach { name ->
                            Row(Modifier.fillMaxWidth().clickable { model = name; pickingModel = false }.padding(10.dp)) {
                                Text(name, color = colors.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f))
                                if (name == model) Text("✓", color = Blue, fontSize = 15.sp)
                            }
                        }
                    }
                }
                Field("音色 ID", voice) { voice = it }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(colors.surfaceVariant).padding(start = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("语速", color = colors.onSurfaceVariant, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(
                        "−", color = Blue, fontSize = 22.sp,
                        modifier = Modifier.clickable(enabled = speed > 5) { speed-- }.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    Text(String.format(Locale.US, "%.1f", speed / 10.0), color = colors.onSurface, fontSize = 15.sp)
                    Text(
                        "＋", color = Blue, fontSize = 20.sp,
                        modifier = Modifier.clickable(enabled = speed < 20) { speed++ }.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(colors.surfaceVariant)
                        .clickable { picking = !picking }.padding(10.dp)
                ) {
                    Text("语言增强", color = colors.onSurfaceVariant, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(boosts.firstOrNull { it.first == boost }?.second ?: boost, color = Blue, fontSize = 15.sp)
                }
                if (picking) {
                    Column(
                        Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(9.dp))
                            .background(colors.surfaceVariant).verticalScroll(rememberScrollState())
                    ) {
                        boosts.forEach { (value, label) ->
                            Row(Modifier.fillMaxWidth().clickable { boost = value; picking = false }.padding(10.dp)) {
                                Text(label, color = colors.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f))
                                if (value == boost) Text("✓", color = Blue, fontSize = 15.sp)
                            }
                        }
                    }
                }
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
                        val speeds = next.optJSONObject("speeds") ?: JSONObject()
                        val langs = next.optJSONObject("boosts") ?: JSONObject()
                        onSave(
                            next.put("groupId", group.trim()).put("apiKey", key.trim()).put("model", model.trim())
                                .put("provider", if (abroad) "io" else "cn").put("ids", ids.put(cid, voice.trim()))
                                .put("speeds", speeds.put(cid, speed / 10.0)).put("boosts", langs.put(cid, boost))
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
