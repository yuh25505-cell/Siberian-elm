package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.domain.reply.TransferCodec
import com.baiyu.phone.domain.reply.TransferStatus

private val Active = Color(0xFFFF9500)
private val Finished = Color(0xFF8E8E93)

/** 转账卡片：橙色表示还没处理，灰色表示已收款或已退还。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransferCard(m: MessageEntity, onTap: () -> Unit, onLongPress: () -> Unit) {
    val info = remember(m.extra) { TransferCodec.decode(m.extra) } ?: return
    val fromUser = m.role == "user"
    val finished = info.refund || info.status != TransferStatus.PENDING
    val status = when {
        info.refund -> "已退还"
        info.status == TransferStatus.ACCEPTED -> "已收款"
        info.status == TransferStatus.DECLINED -> "已退还"
        fromUser -> "等待对方收款"
        else -> "点击收款"
    }
    val title = m.content.ifBlank { if (info.refund) "转账已退还" else "转账" }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (finished) Finished else Active)
                .combinedClickable(onClick = onTap, onLongClick = onLongPress)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = "¥ ${TransferCodec.money(info.amount)}",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = title,
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
            HorizontalDivider(
                color = Color.White.copy(alpha = 0.35f),
                modifier = Modifier.padding(vertical = 8.dp)
            )
            Text(text = status, color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
        }
    }
}
