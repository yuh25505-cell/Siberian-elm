package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.domain.reply.PollCodec
import com.baiyu.phone.domain.template.CardKind

/**
 * 群投票卡片：问题、每个选项一条带占比底色的行（右边是票数，我投的选项前面打勾）、底部总人数和操作。
 * 点选项投票（已结束的点了看结果）；底部按钮：进行中是“结束投票”，已结束是“查看结果”。
 * 群里成员发起的投票，卡片左边带头像、上面带名字。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PollRow(
    m: MessageEntity,
    myName: String,
    speaker: Speaker?,
    onVote: (String) -> Unit,
    onFooter: () -> Unit,
    onLongPress: () -> Unit
) {
    val poll = remember(m.extra) { PollCodec.decode(m.extra) } ?: return
    val isUser = m.role == "user"
    val showSpeaker = speaker != null && !isUser
    val mine = poll.choiceOf(myName)
    val total = poll.total
    val colors = MaterialTheme.colorScheme
    val style = LocalPageTemplate.current.card(CardKind.POLL)
    val shape = style.corner(16)
    val normalFill = style.fill?.current() ?: colors.surface
    val fill = if (poll.closed) style.doneFill?.current() ?: normalFill else normalFill
    val templateText = style.text?.current()
    val mainText = templateText ?: colors.onSurface
    val subText = templateText?.copy(alpha = 0.7f) ?: colors.onSurfaceVariant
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
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                )
            }
            Column(
                modifier = Modifier
                    .width(260.dp)
                    .alpha(if (poll.closed) 0.72f else 1f)
                    .clip(shape)
                    .background(fill)
                    .then(style.borderModifier(shape))
                    .combinedClickable(onClick = {}, onLongClick = onLongPress)
                    .padding(14.dp)
            ) {
                Text(
                    text = poll.question,
                    color = mainText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 22.sp
                )
                poll.options.forEach { option ->
                    val count = poll.countOf(option)
                    val fraction = if (total > 0) count.toFloat() / total else 0f
                    val picked = option == mine
                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceVariant)
                            .combinedClickable(onClick = { onVote(option) }, onLongClick = onLongPress)
                    ) {
                        Box(Modifier.matchParentSize()) {
                            Box(
                                Modifier
                                    .fillMaxWidth(fraction)
                                    .fillMaxHeight()
                                    .background(colors.primary.copy(alpha = if (picked) 0.35f else 0.18f))
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (picked) "✓ $option" else option,
                                color = colors.onSurface,
                                fontSize = 15.sp,
                                fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            Text(text = "$count 票", color = colors.onSurfaceVariant, fontSize = 13.sp)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "共 $total 人投票",
                        color = subText,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (poll.closed) "查看结果" else "结束投票",
                        color = colors.primary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onFooter() }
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
