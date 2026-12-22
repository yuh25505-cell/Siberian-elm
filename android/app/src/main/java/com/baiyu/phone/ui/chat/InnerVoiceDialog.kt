package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.domain.reply.InnerVoice
import com.baiyu.phone.domain.reply.InnerVoiceCodec
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 心声弹窗：默认显示最新一条（服装/行为/心声/坏心思），右上角“历史”查看全部并可清空。 */
@Composable
fun InnerVoiceDialog(items: List<MessageEntity>, onClear: () -> Unit, onDismiss: () -> Unit) {
    var history by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val fmt = remember { SimpleDateFormat("M月d日 HH:mm", Locale.CHINA) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(24.dp)
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (!history) {
                    Text("关闭", fontSize = 17.sp, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable(onClick = onDismiss))
                    Text("历史", fontSize = 17.sp, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { history = true })
                } else {
                    Text("返回", fontSize = 17.sp, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { history = false })
                    Text("历史心声", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text("全部清空", fontSize = 17.sp, color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.clickable { if (items.isNotEmpty()) confirmClear = true })
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 12.dp)
            ) {
                if (items.isEmpty()) {
                    Text(
                        "还没有心声",
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                } else if (!history) {
                    BubbleAvatar(items.first(), null, "", Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp))
                    InnerVoiceBlock(items.first())
                } else {
                    items.forEach { m ->
                        Box(Modifier.padding(bottom = 12.dp)) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.background)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    fmt.format(Date(m.createdAt)),
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                InnerVoiceBlock(m)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AppleDialog(
            title = "清空历史心声？",
            message = "清空后无法恢复",
            onDismiss = { confirmClear = false },
            actions = listOf(
                AppleAction("取消") { confirmClear = false },
                AppleAction("清空", AppleAction.Style.Destructive) {
                    confirmClear = false
                    history = false
                    onClear()
                }
            )
        )
    }
}

@Composable
private fun InnerVoiceBlock(m: MessageEntity) {
    val v = remember(m.content) { InnerVoiceCodec.decode(m.content) }
    if (v == null) {
        Text(m.content, fontSize = 15.sp, lineHeight = 22.sp)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        VoiceField("服装", v.clothing, Color(0xFFE57373))
        VoiceField("行为", v.behavior, Color(0xFF81C784))
        VoiceField("心声", v.thoughts, Color(0xFF64B5F6))
        VoiceField("坏心思", v.naughty, Color(0xFFBA68C8))
    }
}

@Composable
private fun VoiceField(label: String, text: String, color: Color) {
    Column {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = color)
        Text(
            text.ifBlank { "—" },
            fontSize = 15.sp,
            lineHeight = 22.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}
