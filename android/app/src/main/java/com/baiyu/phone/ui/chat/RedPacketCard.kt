package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.domain.reply.RedPacketCodec
import com.baiyu.phone.domain.template.CardKind

private val Gold = Color(0xFFFFD700)

/**
 * 红包卡片：红色表示还能领，土金色表示已领完（专属红包被领了也一样）。
 * 卡片下方的提示和网页版一致：你领了多少 / 红包已被领完 / 专属已被谁领取。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RedPacketRow(
    m: MessageEntity,
    myName: String,
    speaker: Speaker?,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val p = remember(m.extra) { RedPacketCodec.decode(m.extra) } ?: return
    val opened = p.finished || (p.kind == RedPacketCodec.DIRECT && p.claims.isNotEmpty())
    val mine = p.amountOf(myName)
    val info = when {
        mine != null -> "你领取了红包，金额 ${RedPacketCodec.money(mine)} 元"
        p.finished -> "红包已被领完"
        p.kind == RedPacketCodec.DIRECT && p.claims.isNotEmpty() -> "已被 ${p.receiver} 领取"
        else -> ""
    }
    val style = LocalPageTemplate.current.card(CardKind.RED_PACKET)
    val shape = style.corner(8)
    val custom = if (opened) style.doneFill?.current() else style.fill?.current()
    val web = if (opened) listOf(Color(0xFFD3C4A0), Color(0xFFC4B693)) else listOf(Color(0xFFF96259), Color(0xFFE44D44))
    val fill: Brush = if (custom != null) SolidColor(custom) else Brush.linearGradient(web)
    val templateText = style.text?.current()
    val gold = templateText ?: Gold
    val white = templateText ?: Color.White
    CardRow(m, speaker, myName) {
        Box(
            Modifier
                .width(220.dp)
                .cardFrame(style, shape, fill)
                .combinedClickable(onClick = onTap, onLongClick = onLongPress)
        ) {
            Text("🧧", fontSize = 30.sp, modifier = Modifier.offset(x = (-5).dp, y = (-5).dp).rotate(-10f).alpha(0.2f))
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = "https://files.catbox.moe/lo9xhc.png",
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        m.content.ifBlank { "恭喜发财，大吉大利！" },
                        color = gold,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Line(white.copy(alpha = 0.2f), 16)
                Text(RedPacketCodec.kindText(p), color = white.copy(alpha = 0.8f), fontSize = 11.sp)
                if (info.isNotEmpty()) {
                    Line(white.copy(alpha = 0.3f), 10)
                    Text(info, color = white, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun Line(color: Color, top: Int) {
    Spacer(Modifier.height(top.dp / 2))
    Box(Modifier.fillMaxWidth().height(1.dp).background(color))
    Spacer(Modifier.height(8.dp))
}
