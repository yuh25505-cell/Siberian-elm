package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.domain.reply.TransferCodec
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.WebModal
import com.baiyu.phone.ui.components.WebModalButton
import com.baiyu.phone.ui.components.isNightLook
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 网页版的四个格式按钮，点一下把输入框换成对应写法。 */
private fun formatTemplates(): List<Pair<String, String>> = listOf(
    "语音" to JSONObject().put("type", MessageType.VOICE).put("content", "在这里输入语音内容"),
    "图片" to JSONObject().put("type", MessageType.IMAGE).put("description", "在这里输入图片描述"),
    "转账" to JSONObject().put("type", "transfer").put("amount", 5.2).put("note", "一点心意"),
    "链接" to JSONObject().put("type", "share_link").put("title", "文章标题")
        .put("description", "文章摘要...").put("source_name", "来源网站").put("content", "文章完整内容...")
).map { it.first to it.second.toString(2) }

/** 打开编辑时框里先放什么：语音、图片、转账、链接显示成格式写法，其它显示原文。 */
private fun initialText(m: MessageEntity): String {
    ShareLinkCodec.decode(m.extra)?.let {
        return JSONObject().put("type", "share_link").put("title", it.title)
            .put("description", it.description).put("source_name", it.source)
            .put("content", it.content).toString(2)
    }
    return when (m.type) {
        MessageType.VOICE -> JSONObject().put("type", m.type).put("content", m.content).toString(2)
        MessageType.IMAGE -> JSONObject().put("type", m.type).put("description", m.content).toString(2)
        MessageType.TRANSFER -> JSONObject().put("type", "transfer")
            .put("amount", TransferCodec.decode(m.extra)?.amount ?: 0.0)
            .put("note", m.content).toString(2)
        else -> m.content
    }
}

/**
 * 编辑与拆分消息（和网页版一样）：一条消息可以改成多条，点“添加下一条消息”加一段，点 × 删一段，
 * 空的段保存时会被忽略。保存后第一段留在原消息上，其它段变成紧跟着的新消息。
 */
@Composable
internal fun MessageEditorDialog(m: MessageEntity, onDone: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val blocks = remember { mutableStateListOf(initialText(m)) }
    var tooFew by remember { mutableStateOf(false) }
    val templates = remember { formatTemplates() }
    val night = isNightLook()
    val line = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.primary

    WebModal(
        title = "编辑与拆分消息",
        onDismiss = onDone,
        heightFraction = 0.75f,
        dismissOnOutside = false,
        footer = {
            WebModalButton("取消", false, Modifier.weight(1f), onDone)
            WebModalButton("保存更改", true, Modifier.weight(1f)) {
                val texts = blocks.map { it.trim() }.filter { it.isNotEmpty() }
                if (texts.isNotEmpty()) {
                    CoroutineScope(Dispatchers.IO).launch { saveEdited(app, m, texts) }
                }
                onDone()
            }
        }
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            blocks.forEachIndexed { i, text ->
                Column(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (night) Color(0xFF1C1C1E) else Color(0xFFF9F9F9))
                        .border(1.dp, line, RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        "×",
                        fontSize = 20.sp,
                        color = Color(0xFFFF3B30),
                        modifier = Modifier.align(Alignment.End).clickable {
                            if (blocks.size > 1) blocks.removeAt(i) else tooFew = true
                        }.padding(horizontal = 4.dp)
                    )
                    BasicTextField(
                        value = text,
                        onValueChange = { blocks[i] = it },
                        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.fillMaxWidth()
                            .border(1.dp, line, RoundedCornerShape(6.dp))
                            .padding(8.dp)
                            .heightIn(min = 60.dp)
                    )
                    Row(
                        Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        templates.forEach { (label, value) ->
                            Text(
                                label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (night) Color(0xFF3A3A3C) else Color(0xFFE9ECEF))
                                    .clickable { blocks[i] = value }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
            Text(
                "[+] 添加下一条消息",
                color = accent,
                fontSize = 15.sp,
                modifier = Modifier.clickable { blocks.add("") }.padding(vertical = 6.dp)
            )
        }
    }

    if (tooFew) {
        AppleDialog(
            title = "提示",
            message = "至少需要保留一条消息。",
            onDismiss = { tooFew = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { tooFew = false })
        )
    }
}
