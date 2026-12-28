package com.baiyu.phone.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.ChatLookStore
import com.baiyu.phone.domain.template.parseTemplate
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.MoeButton
import java.util.zip.ZipInputStream
import org.json.JSONObject

/** 网页版“气泡样式预设”：选预设、管理（保存/更新/删除）、导出、导入。预设和页面模板里的“我的模板”是同一份。 */
@Composable
internal fun BubblePresetRow(cid: String) {
    val context = LocalContext.current
    val app = context.applicationContext as BaiyuApp
    val store = remember { ChatLookStore.get(app) }
    val looks by store.value.collectAsStateWithLifecycle()
    val template = looks.of(cid).template
    var pickedName by remember(cid) { mutableStateOf<String?>(null) }
    val current = looks.library.firstOrNull { it.name == pickedName }
        ?: looks.library.firstOrNull { it.text.trim() == template.trim() }

    var picking by remember { mutableStateOf(false) }
    var managing by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<Pair<String, String>?>(null) }

    fun apply(text: String) = store.set(cid, store.value.value.of(cid).copy(template = text))

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val preset = current
        if (uri != null && preset != null) {
            val ok = runCatching {
                val data = JSONObject().put("presetName", preset.name).put("template", preset.text)
                context.contentResolver.openOutputStream(uri)!!.use { it.write(data.toString(2).toByteArray()) }
            }.isSuccess
            notice = if (ok) "成功" to "已导出" else "导出失败" to ""
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)!!.use { readPresetText(it.readBytes()) }
            }.getOrNull()
            if (content.isNullOrBlank()) {
                notice = "导入失败" to "读不出这个文件"
            } else {
                val json = runCatching { JSONObject(content) }.getOrNull()
                val body = json?.optString("template") ?: content
                try {
                    require(body.isNotBlank()) { "这个文件里没有能用的页面模板，网页版的 CSS 预设不能直接用" }
                    parseTemplate(body)
                    if (json != null) {
                        val name = json.optString("presetName").ifBlank { "预设" } + " (导入)"
                        store.saveTemplate(name, body)
                        notice = "成功" to "气泡预设 \"$name\" 已成功导入！"
                    } else {
                        pickedName = null
                        apply(body)
                        notice = "已读取模板" to "请点“管理”里的“保存”存为预设"
                    }
                } catch (e: Exception) {
                    notice = "导入失败" to (e.message ?: "文件内容不对")
                }
            }
        }
    }

    GroupedValueRow("气泡样式预设", current?.name ?: "-- 无预设 --") { picking = true }
    MoeButton("管理") { managing = true }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MoeButton("导出", Modifier.weight(1f)) {
            val preset = current
            if (preset == null) {
                notice = "提示" to "请先从下拉框中选择一个要导出的预设。"
            } else {
                exporter.launch("[EPhone气泡]${preset.name}.json")
            }
        }
        MoeButton("导入", Modifier.weight(1f)) { importer.launch("*/*") }
    }

    if (picking) {
        AppleChoiceDialog(
            title = "气泡样式预设",
            options = looks.library.map { it.name to it.name },
            selected = setOfNotNull(current?.name),
            multi = false,
            emptyText = "还没有预设",
            onConfirm = { chosen ->
                picking = false
                looks.library.firstOrNull { it.name in chosen }?.let {
                    pickedName = it.name
                    apply(it.text)
                }
            },
            onDismiss = { picking = false }
        )
    }
    if (managing) {
        val preset = current
        AppleDialog(
            title = "预设管理",
            onDismiss = { managing = false },
            actions = buildList {
                add(AppleAction("保存", AppleAction.Style.Bold) {
                    managing = false
                    if (template.isBlank()) notice = "提示" to "模板内容不能为空！" else naming = true
                })
                if (preset != null) {
                    add(AppleAction("更新") {
                        managing = false
                        if (template.isBlank()) {
                            notice = "提示" to "模板内容不能为空！"
                        } else {
                            pickedName = preset.name
                            store.saveTemplate(preset.name, template)
                            notice = "成功" to "预设 \"${preset.name}\" 已更新！"
                        }
                    })
                    add(AppleAction("删除", AppleAction.Style.Destructive) {
                        managing = false
                        deleting = preset.name
                    })
                }
                add(AppleAction("取消") { managing = false })
            }
        )
    }
    if (naming) {
        AppleInputDialog(
            title = "保存预设",
            initial = "",
            confirmText = "保存",
            multiline = false,
            onConfirm = {
                val name = it.trim()
                if (name.isNotEmpty()) {
                    store.saveTemplate(name, template)
                    pickedName = name
                    naming = false
                }
            },
            onDismiss = { naming = false }
        )
    }
    deleting?.let { name ->
        AppleDialog(
            title = "确认删除",
            message = "确定要删除预设“$name”吗？",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    deleting = null
                    pickedName = null
                    store.removeTemplate(name)
                    notice = "成功" to "预设已删除。"
                }
            )
        )
    }
    notice?.let { (title, message) ->
        AppleDialog(
            title = title,
            message = message.ifBlank { null },
            onDismiss = { notice = null },
            actions = listOf(AppleAction("好") { notice = null })
        )
    }
}

/** 读导入的文件：txt、json、css 直接读；docx 把正文文字取出来。 */
private fun readPresetText(bytes: ByteArray): String {
    val isZip = bytes.size > 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
    if (!isZip) return String(bytes).removePrefix("\uFEFF")
    ZipInputStream(bytes.inputStream()).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            if (entry.name == "word/document.xml") {
                return String(zip.readBytes())
                    .replace("</w:p>", "\n")
                    .replace(Regex("<[^>]+>"), "")
                    .replace("&lt;", "<")
                    .replace("&gt;", ">")
                    .replace("&quot;", "\"")
                    .replace("&apos;", "'")
                    .replace("&amp;", "&")
                    .trim()
            }
        }
    }
    return ""
}
