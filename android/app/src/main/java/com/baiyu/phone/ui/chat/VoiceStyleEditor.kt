package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.data.settings.ChatLookStore
import com.baiyu.phone.data.settings.VoiceStyle
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.FieldBlock
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar

private val SWATCHES = listOf(
    "#E57373", "#FF9500", "#FFCC00", "#81C784", "#64B5F6", "#BA68C8", "#FF8A80", "#8E8E93"
)
private val CARDS = listOf("#FFFFFF", "#FFF0F3", "#FFF8E1", "#E8F5E9", "#E3F2FD", "#1C1C1E")

internal fun hexColor(hex: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

/** 编辑心声面板样式：四项的标题、给AI的指令、标题颜色，以及卡片颜色和透明度。 */
@Composable
internal fun VoiceStyleEditor(cid: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val store = remember { ChatLookStore.get(context) }
    var style by remember { mutableStateOf(VoiceStyle.decode(store.value.value.of(cid).voice)) }
    /** 正在输入颜色代码的是哪一项，-1 是卡片。 */
    var custom by remember { mutableStateOf<Int?>(null) }
    val colors = MaterialTheme.colorScheme

    fun setColor(i: Int, hex: String) {
        style = if (i < 0) style.copy(card = hex)
        else style.copy(items = style.items.mapIndexed { n, v -> if (n == i) v.copy(color = hex) else v })
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = colors.background) {
            Column(Modifier.fillMaxSize().imePadding()) {
                ScreenTopBar(
                    title = "编辑心声样式",
                    leading = { TextButton(onClick = onClose) { Text("取消", fontSize = 17.sp) } },
                    trailing = {
                        TextButton(onClick = {
                            val look = store.value.value.of(cid)
                            store.set(cid, look.copy(voice = style.filled().encode()))
                            onClose()
                        }) { Text("保存", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                    }
                )
                Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                    style.items.forEachIndexed { i, item ->
                        GroupedList {
                            FieldBlock("标题", item.label, minLines = 1) { v ->
                                style = style.copy(items = style.items.mapIndexed { n, x -> if (n == i) x.copy(label = v) else x })
                            }
                            RowDivider()
                            FieldBlock("给AI的指令", item.prompt, minLines = 2) { v ->
                                style = style.copy(items = style.items.mapIndexed { n, x -> if (n == i) x.copy(prompt = v) else x })
                            }
                            RowDivider()
                            Swatches(SWATCHES, item.color, onPick = { setColor(i, it) }, onCustom = { custom = i })
                        }
                    }
                    GroupedList {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("卡片颜色", fontSize = 17.sp, color = colors.onSurface, modifier = Modifier.weight(1f))
                            TextButton(onClick = { style = style.copy(card = "") }) {
                                Text(if (style.card.isBlank()) "✓ 跟随主题" else "跟随主题")
                            }
                        }
                        Swatches(CARDS, style.card, onPick = { setColor(-1, it) }, onCustom = { custom = -1 })
                        if (style.card.isNotBlank()) {
                            RowDivider()
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                Text(
                                    "透明度 ${(style.alpha * 100).toInt()}%",
                                    fontSize = 17.sp, color = colors.onSurface
                                )
                                Slider(value = style.alpha, onValueChange = { style = style.copy(alpha = it) })
                            }
                        }
                    }
                    GroupedList {
                        FieldBlock("领养人标签", style.adopter, minLines = 1) { style = style.copy(adopter = it) }
                        RowDivider()
                        GroupedRow("显示分割线", !style.hideLine) { style = style.copy(hideLine = !style.hideLine) }
                    }
                    GroupedList {
                        TextButton(onClick = { style = VoiceStyle() }, modifier = Modifier.fillMaxWidth()) {
                            Text("恢复默认", fontSize = 17.sp, color = colors.error)
                        }
                    }
                }
            }
        }
    }

    custom?.let { i ->
        AppleInputDialog(
            title = "颜色代码",
            initial = (if (i < 0) style.card else style.items[i].color).ifBlank { "#FFFFFF" },
            confirmText = "确定",
            onConfirm = { v ->
                val hex = v.trim().let { if (it.startsWith("#")) it else "#$it" }
                if (runCatching { android.graphics.Color.parseColor(hex) }.isSuccess) setColor(i, hex)
                custom = null
            },
            onDismiss = { custom = null }
        )
    }
}

@Composable
private fun Swatches(list: List<String>, selected: String, onPick: (String) -> Unit, onCustom: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        list.forEach { hex ->
            val on = hex.equals(selected, ignoreCase = true)
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(hexColor(hex, Color.Gray))
                    .border(if (on) 3.dp else 1.dp, if (on) colors.primary else colors.outlineVariant, CircleShape)
                    .clickable { onPick(hex) }
            )
        }
        Text("自定义", color = colors.primary, modifier = Modifier.clickable(onClick = onCustom))
    }
}
