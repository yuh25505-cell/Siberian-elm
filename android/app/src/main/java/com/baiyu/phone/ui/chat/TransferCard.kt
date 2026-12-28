package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.domain.reply.TransferCodec
import com.baiyu.phone.domain.reply.TransferStatus
import com.baiyu.phone.domain.template.CardKind

/** 转账卡片：和网页版一样，我的是粉色，对方的是蓝色。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransferCard(m: MessageEntity, onTap: () -> Unit, onLongPress: () -> Unit) {
    val info = remember(m.extra) { TransferCodec.decode(m.extra) } ?: return
    val fromUser = m.role == "user"
    val name = rememberCharName(m.characterId)
    val finished = info.refund || info.status != TransferStatus.PENDING
    val title = when {
        fromUser && info.refund -> "退款给 $name"
        fromUser -> "转账给 $name"
        info.refund -> "退款来自 $name"
        else -> "转账给 我"
    }
    val note = when {
        info.refund -> if (fromUser) "已拒收对方转账" else "转账已被拒收"
        info.status == TransferStatus.ACCEPTED -> if (fromUser) "对方已收款" else "你已收款"
        info.status == TransferStatus.DECLINED -> if (fromUser) "对方已拒收" else "你已拒收"
        else -> m.content.ifBlank { if (fromUser) "等待对方处理..." else "点击处理" }
    }
    val style = LocalPageTemplate.current.card(CardKind.TRANSFER)
    val shape = style.corner(12)
    val radius = with(LocalDensity.current) { 220.dp.toPx() }
    val custom = if (finished) style.doneFill?.current() ?: style.fill?.current() else style.fill?.current()
    val web = if (fromUser) listOf(Color(0xFFFFC5D5), Color(0xFFFF85B3)) else listOf(Color(0xFFA1C4FD), Color(0xFFC2E9FB))
    val fill: Brush = if (custom != null) SolidColor(custom) else Brush.radialGradient(web, Offset.Zero, radius)
    val fg = style.text?.current() ?: Color.White
    Box(
        Modifier
            .width(200.dp)
            .cardFrame(style, shape, fill)
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
    ) {
        Text(
            "🐾",
            fontSize = 30.sp,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = (-10).dp, y = 5.dp).rotate(15f).alpha(0.2f)
        )
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text("♥ $title", color = fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "¥ ${TransferCodec.money(info.amount)}",
                color = fg,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
            )
            Text(note, color = fg, fontSize = 14.sp)
        }
    }
}
