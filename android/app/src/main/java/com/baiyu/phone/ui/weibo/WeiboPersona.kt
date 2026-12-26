package com.baiyu.phone.ui.weibo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import org.json.JSONArray
import org.json.JSONObject

private data class PersonaPreset(val name: String, val job: String, val persona: String)

private fun decodePresets(raw: String): List<PersonaPreset> = runCatching {
    val a = JSONArray(raw)
    (0 until a.length()).map {
        val o = a.getJSONObject(it)
        PersonaPreset(o.optString("name"), o.optString("profession"), o.optString("persona"))
    }
}.getOrDefault(emptyList())

private fun encodePresets(list: List<PersonaPreset>): String =
    JSONArray(list.map { JSONObject().put("name", it.name).put("profession", it.job).put("persona", it.persona) })
        .toString()

/** “隐藏人设”入口和弹窗：职业、粉丝看不到的人设，可以存成预设反复用。 */
@Composable
internal fun WeiboPersonaEntry() {
    var showing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    Text(
        "隐藏人设 ›",
        color = WeiboAccent,
        fontSize = 15.sp,
        modifier = Modifier.clickable { showing = true }.padding(vertical = 4.dp),
    )
    if (showing) PersonaDialog(onNotice = { message = it }) { showing = false }
    message?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }),
            onDismiss = { message = null },
        )
    }
}

@Composable
private fun PersonaDialog(onNotice: (String) -> Unit, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val state by app.weibo.value.collectAsStateWithLifecycle()
    val profile = state.profile
    val presets = decodePresets(profile.personaPresets)
    var job by remember { mutableStateOf(profile.userProfession.ifBlank { profile.profession }) }
    var persona by remember { mutableStateOf(profile.userPersona) }
    var picking by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Int?>(null) }

    fun store(list: List<PersonaPreset>) =
        app.weibo.updateProfile { it.copy(personaPresets = encodePresets(list)) }

    @Composable
    fun link(label: String, onClick: () -> Unit) =
        Text(label, color = WeiboAccent, modifier = Modifier.clickable { onClick() }.padding(4.dp))

    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    link("取消", onClose)
                    Text(
                        "隐藏人设",
                        modifier = Modifier.weight(1f).wrapContentWidth(),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    link("完成") {
                        app.weibo.updateProfile {
                            it.copy(profession = job.trim(), userProfession = "", userPersona = persona.trim())
                        }
                        onNotice("微博设定已保存！")
                        onClose()
                    }
                }
                OutlinedTextField(
                    job, { job = it },
                    placeholder = { Text("职业") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    persona, { persona = it },
                    placeholder = { Text("隐藏人设") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 8,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (presets.isNotEmpty()) link("选择预设") { picking = true }
                    link("存为预设") { naming = true }
                    if (presets.isNotEmpty()) link("删除预设") { removing = true }
                }
            }
        }
    }

    if (picking) {
        AppleDialog(
            title = "选择预设",
            actions = presets.map { p ->
                AppleAction(p.name) {
                    job = p.job
                    persona = p.persona
                    picking = false
                }
            } + AppleAction("取消", AppleAction.Style.Bold) { picking = false },
            onDismiss = { picking = false },
        )
    }
    if (naming) {
        AppleInputDialog(
            title = "预设名称",
            initial = "",
            confirmText = "保存",
            onConfirm = {
                if (it.isNotBlank()) {
                    store(presets + PersonaPreset(it.trim(), job.trim(), persona.trim()))
                    onNotice("预设 “${it.trim()}” 已保存！")
                }
                naming = false
            },
            onDismiss = { naming = false },
        )
    }
    if (removing) {
        AppleDialog(
            title = "删除预设",
            actions = presets.mapIndexed { i, p ->
                AppleAction(p.name) {
                    deleting = i
                    removing = false
                }
            } + AppleAction("取消", AppleAction.Style.Bold) { removing = false },
            onDismiss = { removing = false },
        )
    }
    deleting?.let { index ->
        AppleDialog(
            title = "删除“${presets.getOrNull(index)?.name.orEmpty()}”？",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store(presets.filterIndexed { i, _ -> i != index })
                    deleting = null
                    onNotice("预设已删除。")
                },
            ),
            onDismiss = { deleting = null },
        )
    }
}
