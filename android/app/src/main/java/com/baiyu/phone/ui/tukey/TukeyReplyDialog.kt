package com.baiyu.phone.ui.tukey

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.tukey.ReplySettings
import com.baiyu.phone.data.tukey.TukeyGroup
import com.baiyu.phone.ui.components.AppleAction

/** AI 回复设置：每记几笔回一次、谁来回。 */
@Composable
internal fun ReplySettingsDialog(group: TukeyGroup, onSave: (ReplySettings) -> Unit, onDismiss: () -> Unit) {
    var threshold by remember { mutableStateOf(group.reply.threshold.toString()) }
    var mode by remember { mutableStateOf(group.reply.mode) }
    var randomCount by remember { mutableStateOf(group.reply.randomCount.toString()) }
    var picked by remember { mutableStateOf(group.reply.specificMemberIds.toSet()) }

    TukeyDialog(
        title = "AI回复设置",
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("取消", onClick = onDismiss),
            AppleAction("保存", AppleAction.Style.Bold) {
                onSave(
                    ReplySettings(
                        threshold = (threshold.toIntOrNull() ?: 1).coerceAtLeast(1),
                        mode = mode,
                        randomCount = (randomCount.toIntOrNull() ?: 1).coerceAtLeast(1),
                        specificMemberIds = group.members.map { it.id }.filter { it in picked }
                    )
                )
            }
        )
    ) {
        Text("每记账几条回复一次", fontSize = 15.sp, modifier = Modifier.padding(bottom = 8.dp))
        TukeyField("条数", threshold, { threshold = it }, keyboard = KeyboardType.Number)
        Spacer(Modifier.height(12.dp))
        CheckRow("所有成员都回复", mode == "all") { mode = "all" }
        CheckRow("随机选择成员回复", mode == "random") { mode = "random" }
        CheckRow("指定成员回复", mode == "specific") { mode = "specific" }
        if (mode == "random") {
            Spacer(Modifier.height(8.dp))
            TukeyField("人数", randomCount, { randomCount = it }, keyboard = KeyboardType.Number)
        }
        if (mode == "specific") {
            Spacer(Modifier.height(8.dp))
            group.members.forEach { m ->
                CheckRow(m.name, m.id in picked) {
                    picked = if (m.id in picked) picked - m.id else picked + m.id
                }
            }
        }
    }
}

@Composable
private fun CheckRow(text: String, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        if (on) Text("✓", fontSize = 18.sp, color = TukeyAccent)
    }
}
