package com.baiyu.phone.ui.settings

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedValueRow
import org.json.JSONArray
import org.json.JSONObject

private data class ApiPreset(val id: String, val name: String, val url: String, val keys: String)

private fun apiPresetsOf(raw: String): List<ApiPreset> = runCatching {
    val a = JSONArray(raw)
    (0 until a.length()).map {
        val o = a.getJSONObject(it)
        ApiPreset(o.getString("id"), o.optString("name"), o.optString("url"), o.optString("apiKeys"))
    }
}.getOrDefault(emptyList())

private fun apiPresetsText(list: List<ApiPreset>): String {
    val a = JSONArray()
    list.forEach {
        a.put(JSONObject().put("id", it.id).put("name", it.name).put("url", it.url).put("apiKeys", it.keys))
    }
    return a.toString()
}

/** 接口设置最上面的“预设配置”：地址加密钥存成一套，点一下填进来。 */
@Composable
internal fun ApiPresetSection(url: String, keys: String, onApply: (String, String) -> Unit) {
    val context = LocalContext.current
    val store = remember { LookStore.get(context) }
    val looks by store.value.collectAsStateWithLifecycle()
    val list = apiPresetsOf(looks.picks[LookStore.API_PRESETS].orEmpty())
    fun savePresets(next: List<ApiPreset>) = store.pick(LookStore.API_PRESETS, apiPresetsText(next))
    var choosing by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var incomplete by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<ApiPreset?>(null) }
    val current = list.firstOrNull { it.url == url.trim() && it.keys == keys.trim() }

    GroupedList {
        GroupedValueRow("预设配置", current?.name ?: "自定义") { choosing = true }
    }

    if (choosing) {
        val actions = list.map { p -> AppleAction(p.name) { choosing = false; picked = p } } + listOf(
            AppleAction("保存当前为新预设", AppleAction.Style.Bold) {
                choosing = false
                if (url.isBlank() || keys.isBlank()) incomplete = true else naming = true
            },
            AppleAction("取消") { choosing = false }
        )
        AppleDialog(title = "预设配置", actions = actions, onDismiss = { choosing = false })
    }
    if (naming) {
        AppleInputDialog(
            title = "预设名称",
            initial = "",
            confirmText = "保存",
            onConfirm = {
                savePresets(list + ApiPreset(newId(), it.trim(), url.trim(), keys.trim()))
                naming = false
            },
            onDismiss = { naming = false }
        )
    }
    picked?.let { p ->
        AppleDialog(
            title = p.name,
            actions = listOf(
                AppleAction("使用", AppleAction.Style.Bold) { onApply(p.url, p.keys); picked = null },
                AppleAction("用当前配置覆盖") {
                    savePresets(
                        list.map { if (it.id == p.id) it.copy(url = url.trim(), keys = keys.trim()) else it }
                    )
                    picked = null
                },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    savePresets(list.filter { it.id != p.id })
                    picked = null
                },
                AppleAction("取消") { picked = null }
            ),
            onDismiss = { picked = null }
        )
    }
    if (incomplete) {
        AppleDialog(
            title = "地址和密钥都不能为空",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { incomplete = false }),
            onDismiss = { incomplete = false }
        )
    }
}
