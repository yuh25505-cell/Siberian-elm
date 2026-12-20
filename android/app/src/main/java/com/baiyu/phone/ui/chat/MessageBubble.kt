package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType

@Composable
fun MessageBubble(m: MessageEntity) {
    when (m.type) {
        MessageType.INNER_VOICE -> Unit
        MessageType.RECALLED, MessageType.PAT, MessageType.NARRATIVE -> CenterNotice(m.content)
        else -> SideBubble(m)
    }
}

@Composable
private fun CenterNotice(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun SideBubble(m: MessageEntity) {
    val isUser = m.role == "user"
    val colors = MaterialTheme.colorScheme
    val background = if (isUser) colors.primary else colors.surface
    val textColor = when {
        isUser -> Color.White
        m.status == MessageStatus.ERROR -> colors.error
        else -> colors.onSurface
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(background)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            when (m.type) {
                MessageType.VOICE -> TapToReveal(
                    title = "▶  ${(m.content.length / 3).coerceIn(1, 60)}″",
                    detail = m.content,
                    color = textColor
                )
                MessageType.IMAGE -> TapToReveal(
                    title = "🖼  图片",
                    detail = m.content,
                    color = textColor
                )
                MessageType.STICKER -> Text(
                    text = "[表情] ${m.content}",
                    color = textColor,
                    fontSize = 16.sp
                )
                else -> Text(
                    text = m.content.ifEmpty { "…" },
                    color = textColor,
                    fontSize = 16.sp,
                    lineHeight = 22.sp
                )
            }
        }
    }
}

/** 语音、图片：先显示一行，点一下展开文字内容，再点收起。 */
@Composable
private fun TapToReveal(title: String, detail: String, color: Color) {
    var open by remember { mutableStateOf(false) }
    Column(modifier = Modifier.clickable { open = !open }) {
        Text(text = title, color = color, fontSize = 16.sp)
        if (open) {
            Text(
                text = detail,
                color = color,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}
