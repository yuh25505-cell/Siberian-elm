package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus

@Composable
fun MessageBubble(m: MessageEntity) {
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
            Text(
                text = m.content.ifEmpty { "…" },
                color = textColor,
                fontSize = 16.sp,
                lineHeight = 22.sp
            )
        }
    }
}
