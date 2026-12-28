package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.domain.reply.PollCodec
import com.baiyu.phone.domain.template.CardKind

private val Accent = Color(0xFF007BFF)
private val ClosedGray = Color(0xFF6C757D)

/**
 * 投票卡片（网页版样子）：问题、每个选项一个带进度条的框、底部总人数和按钮。
 * 点选项投票（已结束的点了看结果）；按钮进行中是“结束投票”，已结束是“查看结果”。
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
    val mine = poll.choiceOf(myName)
    val total = poll.total
    val dark = webDark()
    val web = webCardColors()
    val style = LocalPageTemplate.current.card(CardKind.POLL)
    val shape = style.corner(10)
    val webFill = when {
        poll.closed -> if (dark) Color(0xFF242426) else Color(0xFFE9ECEF)
        else -> if (dark) Color(0xFF2C2C2E) else Color(0xFFF9F9F9)
    }
    val fill = (if (poll.closed) style.doneFill?.current() ?: style.fill?.current() else style.fill?.current()) ?: webFill
    val templateText = style.text?.current()
    val mainText = templateText ?: web.title
    val subText = templateText?.copy(alpha = 0.7f) ?: web.sub
    val optionFill = if (dark) Color(0xFF3A3A3C) else Color.White
    val votedFill = if (dark) Color(0xFF1E3350) else Color(0xFFE7F3FF)
    val optionLine = if (dark) Color(0xFF48484A) else Color(0xFFDCDCDC)
    CardRow(m, speaker, myName) {
        Column(
            Modifier
                .width(250.dp)
                .cardFrame(style, shape, SolidColor(fill), web.line)
                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                .padding(12.dp)
        ) {
            Text(
                poll.question,
                color = mainText,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 21.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            poll.options.forEach { option ->
                val count = poll.countOf(option)
                val fraction = if (total > 0) count.toFloat() / total else 0f
                val picked = option == mine
                val optionShape = RoundedCornerShape(8.dp)
                Box(
                    Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .clip(optionShape)
                        .background(if (picked) votedFill else optionFill)
                        .border(1.dp, if (picked) Accent else optionLine, optionShape)
                        .combinedClickable(onClick = { onVote(option) }, onLongClick = onLongPress)
                ) {
                    Box(Modifier.matchParentSize()) {
                        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(Accent.copy(alpha = 0.1f)))
                    }
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            option,
                            color = web.title,
                            fontSize = 14.sp,
                            fontWeight = if (picked) FontWeight.Medium else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        Text("$count 票", color = web.sub, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(1.dp).background(web.line))
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "共 $total 人投票",
                    color = subText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                val pill = RoundedCornerShape(15.dp)
                Text(
                    if (poll.closed) "查看结果" else "结束投票",
                    color = if (poll.closed) Color.White else Accent,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(pill)
                        .background(if (poll.closed) ClosedGray else Color.Transparent)
                        .border(1.dp, if (poll.closed) ClosedGray else Accent, pill)
                        .clickable { onFooter() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
