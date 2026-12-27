package com.baiyu.phone.ui.characters

import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.padding
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.MoeInput
import com.baiyu.phone.ui.components.MoeSelect
import java.util.Locale
import kotlin.math.roundToInt
import org.json.JSONObject

/** 和通话页“声音”设置用同一份数据，会一起进备份。 */
private const val VOICE = "voice"

private val languages = (
    ":无（默认）|auto:自动判断|Chinese:中文普通话|Chinese,Yue:粤语|English:英语|Japanese:日语|Korean:韩语|" +
        "French:法语|Spanish:西班牙语|Arabic:阿拉伯语|Russian:俄语|Portuguese:葡萄牙语|German:德语|Turkish:土耳其语|" +
        "Dutch:荷兰语|Ukrainian:乌克兰语|Vietnamese:越南语|Indonesian:印尼语|Italian:意大利语|Thai:泰语|Polish:波兰语|" +
        "Romanian:罗马尼亚语|Greek:希腊语|Czech:捷克语|Finnish:芬兰语|Hindi:印地语|Bulgarian:保加利亚语|Danish:丹麦语|" +
        "Hebrew:希伯来语|Malay:马来语|Persian:波斯语|Slovak:斯洛伐克语|Swedish:瑞典语|Croatian:克罗地亚语|" +
        "Filipino:菲律宾语|Hungarian:匈牙利语|Norwegian:挪威语|Slovenian:斯洛文尼亚语|Catalan:加泰罗尼亚语|" +
        "Nynorsk:新挪威语|Tamil:泰米尔语|Afrikaans:南非语"
    ).split("|").map { it.substringBefore(":") to it.substringAfter(":") }

/** 聊天设置里的语音 ID、语言增强、语速，改了马上生效。 */
@Composable
internal fun VoiceCardSection(cid: String) {
    val ctx = LocalContext.current.applicationContext
    val store = remember { KkStore.get(ctx) }
    val all by store.monitors.collectAsStateWithLifecycle()
    val cfg = all[VOICE] ?: JSONObject()

    fun write(group: String, value: Any) {
        val next = JSONObject((store.monitors.value[VOICE] ?: JSONObject()).toString())
        val map = next.optJSONObject(group) ?: JSONObject()
        store.putMonitor(VOICE, next.put(group, map.put(cid, value)))
    }

    var typed by remember(cid) { mutableStateOf<String?>(null) }
    var dragging by remember(cid) { mutableStateOf<Float?>(null) }
    var picking by remember { mutableStateOf(false) }
    val boost = cfg.optJSONObject("boosts")?.optString(cid).orEmpty()
    val speed = dragging ?: (cfg.optJSONObject("speeds")?.optDouble(cid, 1.0) ?: 1.0).toFloat()

    MoeInput("Minimax 语音ID", typed ?: cfg.optJSONObject("ids")?.optString(cid).orEmpty()) {
        typed = it
        write("ids", it.trim())
    }
    MoeSelect("Minimax 语言增强", languages.firstOrNull { it.first == boost }?.second ?: boost) { picking = true }
    Text(
        "语音语速: ${String.format(Locale.US, "%.1f", speed)}",
        fontSize = 14.sp,
        modifier = Modifier.padding(top = 6.dp)
    )
    Slider(
        value = speed,
        onValueChange = { dragging = it },
        onValueChangeFinished = {
            dragging?.let { write("speeds", (it * 10).roundToInt() / 10.0) }
            dragging = null
        },
        valueRange = 0.5f..2f,
        steps = 14
    )

    if (picking) {
        AppleChoiceDialog(
            title = "语言增强",
            options = languages,
            selected = setOf(boost),
            multi = false,
            emptyText = "",
            onConfirm = { picked ->
                picked.firstOrNull()?.let { write("boosts", it) }
                picking = false
            },
            onDismiss = { picking = false }
        )
    }
}
