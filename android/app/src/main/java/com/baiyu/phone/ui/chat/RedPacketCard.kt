package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.domain.reply.RedPacketCodec
import com.baiyu.phone.domain.template.CardKind

private val Active = Color(0xFFF2564D)
private val Opened = Color(0xFFE3B1AD)

/**
 * 群红包卡片：红色表示还能领，淡色表示已领完（专属红包被领了也变淡）。
 * 卡片下方的提示和网页版一致：你领了多少 / 红包已被领完 / 专属已被谁领取。
 * 群里成员发的红包，卡片左边带头像、上面带名字。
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
    val isUser = m.role == "user"
    val opened = p.finished || (p.kind == RedPacketCodec.DIRECT && p.claims.isNotEmpty())
    val mine = p.amountOf(myName)
    val info = when {
        mine != null -> "你领取了红包，金额 ${RedPacketCodec.money(mine)} 元"
        p.finished -> "红包已被领完"
        p.kind == RedPacketCodec.DIRECT && p.claims.isNotEmpty() -> "已被 ${p.receiver} 领取"
        else -> ""
    }
    val showSpeaker = speaker != null && !isUser
    val style = LocalPageTemplate.current.card(CardKind.RED_PACKET)
    val shape = style.corner(16)
    val fill = if (opened) style.doneFill?.current() ?: Opened else style.fill?.current() ?: Active
    val fg = style.text?.current() ?: Color.White
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (speaker != null && showSpeaker) {
            BubbleAvatar(m, speaker, myName)
            Spacer(Modifier.width(8.dp))
        }
        Column(horizontalAlignment = if (isUser) Alignment.End else Alignment.Start) {
            if (speaker != null && showSpeaker) {
                Text(
                    text = speaker.name,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                )
            }
            Column(
                modifier = Modifier
                    .width(230.dp)
                    .clip(shape)
                    .background(fill)
                    .then(style.borderModifier(shape))
                    .combinedClickable(onClick = onTap, onLongClick = onLongPress)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(0xFFF6D58E)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("¥", color = Color(0xFFD13B32), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = m.content.ifBlank { "恭喜发财，大吉大利！" },
                        color = fg,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HorizontalDivider(
                    color = fg.copy(alpha = 0.35f),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                Text(
                    text = RedPacketCodec.kindText(p),
                    color = fg.copy(alpha = 0.9f),
                    fontSize = 12.sp
                )
                if (info.isNotEmpty()) {
                    Text(
                        text = info,
                        color = fg.copy(alpha = 0.9f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
        if (isUser) {
            Spacer(Modifier.width(8.dp))
            BubbleAvatar(m, speaker, myName)
        }
    }
}
