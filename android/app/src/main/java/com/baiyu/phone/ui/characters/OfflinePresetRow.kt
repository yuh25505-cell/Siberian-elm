package com.baiyu.phone.ui.characters

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedValueRow
import org.json.JSONArray
import org.json.JSONObject

/** 线下模式预设：场景提示加文风要求存成一套，所有角色通用。 */
data class OfflinePreset(val id: String, val name: String, val prompt: String, val style: String)

private fun offlinePresetsOf(raw: String): List<OfflinePreset> = runCatching {
    val a = JSONArray(raw)
    (0 until a.length()).map {
        val o = a.getJSONObject(it)
        OfflinePreset(o.getString("id"), o.optString("name"), o.optString("prompt"), o.optString("style"))
    }
}.getOrDefault(emptyList())

private fun offlinePresetsText(list: List<OfflinePreset>): String {
    val a = JSONArray()
    list.forEach {
        a.put(JSONObject().put("id", it.id).put("name", it.name).put("prompt", it.prompt).put("style", it.style))
    }
    return a.toString()
}

/** 线下模式里的“预设”一行：选一套填进来、把当前内容存成新的、覆盖或删除。 */
@Composable
internal fun OfflinePresetRow(prompt: String, style: String, onApply: (String, String) -> Unit) {
    val context = LocalContext.current
    val store = remember { LookStore.get(context) }
    val looks by store.value.collectAsStateWithLifecycle()
    val list = offlinePresetsOf(looks.picks[LookStore.OFFLINE_PRESETS].orEmpty())
    var choosing by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<OfflinePreset?>(null) }

    fun save(next: List<OfflinePreset>) = store.pick(LookStore.OFFLINE_PRESETS, offlinePresetsText(next))

    GroupedValueRow("预设", if (list.isEmpty()) "无" else "${list.size} 套") { choosing = true }

    if (choosing) {
        val actions = list.map { p -> AppleAction(p.name) { choosing = false; picked = p } } + listOf(
            AppleAction("保存当前为新预设", AppleAction.Style.Bold) { choosing = false; naming = true },
            AppleAction("取消") { choosing = false }
        )
        AppleDialog(title = "线下模式预设", actions = actions, onDismiss = { choosing = false })
    }
    if (naming) {
        AppleInputDialog(
            title = "预设名称",
            initial = "",
            confirmText = "保存",
            onConfirm = {
                save(list + OfflinePreset(newId(), it.trim(), prompt.trim(), style.trim()))
                naming = false
            },
            onDismiss = { naming = false }
        )
    }
    picked?.let { p ->
        AppleDialog(
            title = p.name,
            actions = listOf(
                AppleAction("使用", AppleAction.Style.Bold) { onApply(p.prompt, p.style); picked = null },
                AppleAction("用当前内容覆盖") {
                    save(list.map { if (it.id == p.id) it.copy(prompt = prompt.trim(), style = style.trim()) else it })
                    picked = null
                },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    save(list.filter { it.id != p.id })
                    picked = null
                },
                AppleAction("取消") { picked = null }
            ),
            onDismiss = { picked = null }
        )
    }
}
