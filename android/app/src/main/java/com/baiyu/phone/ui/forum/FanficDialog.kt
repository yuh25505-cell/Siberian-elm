package com.baiyu.phone.ui.forum

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.forum.FanficPreset
import com.baiyu.phone.data.forum.ForumStore
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.domain.forum.FanficRequest
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleDialogFrame

/** 居中弹窗：同人文创作要求。others 是角色的（名字，人设），第一个可选项是“我”。 */
@Composable
internal fun FanficDialog(others: List<Pair<String, String>>, onDismiss: () -> Unit, onStart: (FanficRequest) -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val chars = remember(others) {
        val name = SpaceStore.get(app).value.value.nickname.ifBlank { "我" }
        val persona = app.weibo.value.value.profile.userPersona.ifBlank { "一个普通人" }
        listOf(name to persona) + others
    }
    val store = remember { ForumStore.get(app) }
    val state by store.value.collectAsStateWithLifecycle()
    var a by remember { mutableStateOf(0) }
    var b by remember { mutableStateOf(1) }
    var long by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<Int?>(null) }
    var words by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("") }
    var world by remember { mutableStateOf("") }
    var listing by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<Int?>(null) }
    var saved by remember { mutableStateOf(false) }
    var same by remember { mutableStateOf(false) }
    val main = MaterialTheme.colorScheme.onSurface

    @Composable
    fun row(label: String, name: String, onClick: () -> Unit) = Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).clickable { onClick() },
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text("$name ›", color = Green, fontWeight = FontWeight.SemiBold)
    }

    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("取消", onClick = onDismiss),
            AppleAction("开始创作", AppleAction.Style.Bold) {
                if (chars[a].first != chars[b].first) {
                    onStart(
                        FanficRequest(
                            chars[a].first, chars[a].second, chars[b].first, chars[b].second,
                            words.trim(), type.trim(), style.trim(), world.trim(), long,
                        )
                    )
                } else {
                    same = true
                }
            },
        ),
    ) {
        Text("同人创作", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
            row("读取预设", "") { listing = true }
            row("保存为预设", "") { presetName = "" }
            row("角色A", chars[a].first) { picking = 0 }
            row("角色B", chars[b].first) { picking = 1 }
            row("篇幅", if (long) "长篇连载" else "短篇") { long = !long }
            Field("字数要求，例如 1500字", words) { words = it }
            Field("题材类型，例如 ABO、甜文", type) { type = it }
            Field("文风，例如 细腻、华丽", style) { style = it }
            Field("剧情和世界观", world, lines = 4) { world = it }
        }
    }

    picking?.let { slot ->
        AppleDialogFrame(onDismiss = { picking = null }, actions = listOf(AppleAction("取消") { picking = null })) {
            Text("选择角色", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Column(Modifier.padding(top = 6.dp).heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                chars.forEachIndexed { i, c ->
                    Text(
                        c.first,
                        color = if ((if (slot == 0) a else b) == i) Green else main,
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (slot == 0) a = i else b = i
                            picking = null
                        }.padding(vertical = 10.dp),
                    )
                }
            }
        }
    }

    if (listing) {
        AppleDialogFrame(onDismiss = { listing = false }, actions = listOf(AppleAction("取消") { listing = false })) {
            Text("读取预设", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Column(Modifier.padding(top = 6.dp).heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                if (state.presets.isEmpty()) {
                    Text("还没有预设", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                state.presets.forEachIndexed { i, p ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            p.name,
                            color = main,
                            modifier = Modifier.weight(1f).clickable {
                                chars.indexOfFirst { it.first == p.char1 }.let { if (it >= 0) a = it }
                                chars.indexOfFirst { it.first == p.char2 }.let { if (it >= 0) b = it }
                                words = p.wordCount
                                type = p.type
                                style = p.style
                                world = p.worldview
                                listing = false
                            }.padding(vertical = 10.dp),
                        )
                        Text(
                            "删除",
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.clickable { deleting = i }.padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
                        )
                    }
                }
            }
        }
    }

    presetName?.let { name ->
        AppleDialogFrame(
            onDismiss = { presetName = null },
            actions = listOf(
                AppleAction("取消") { presetName = null },
                AppleAction("保存", AppleAction.Style.Bold) {
                    if (name.isNotBlank()) {
                        store.addPreset(FanficPreset(name.trim(), chars[a].first, chars[b].first, words, type, style, world))
                        presetName = null
                        saved = true
                    }
                },
            ),
        ) {
            Text("保存预设", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Field("预设名称", name) { presetName = it }
        }
    }

    deleting?.let { i ->
        AppleDialog(
            title = "确定要删除这个预设吗？",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.deletePreset(i)
                    words = ""
                    style = ""
                    world = ""
                    deleting = null
                },
            ),
            onDismiss = { deleting = null },
        )
    }

    if (saved) {
        AppleDialog(
            title = "预设保存成功！",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { saved = false }),
            onDismiss = { saved = false },
        )
    }

    if (same) {
        AppleDialog(
            title = "请选择两个不同的角色！",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { same = false }),
            onDismiss = { same = false },
        )
    }
}
