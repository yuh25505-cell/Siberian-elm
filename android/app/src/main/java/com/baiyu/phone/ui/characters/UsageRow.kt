package com.baiyu.phone.ui.characters

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.PendingChat
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.ui.chat.ChatJump
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialogFrame
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private data class Part(val name: String, val count: Int, val color: Color)

private data class Usage(val total: Int, val parts: List<Part>, val big: List<MessageEntity>)

/** “总消息”和“Token”两行。算法照网页版：按字数估算，点开看占比和超过 300 字的大消息，点大消息跳到聊天里那一条。 */
@Composable
internal fun UsageRow(cid: String) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    var usage by remember { mutableStateOf<Usage?>(null) }
    var showing by remember { mutableStateOf(false) }
    LaunchedEffect(cid) { usage = load(app, cid) }
    val u = usage
    val sum = u?.parts?.sumOf { it.count } ?: 0

    GroupedList {
        GroupedValueRow("总消息", if (u == null) "--" else "${u.total} 条") {}
        RowDivider()
        GroupedValueRow("Token", if (u == null) "计算中..." else "%,d".format(sum)) { showing = u != null }
    }

    if (showing && u != null) {
        AppleDialogFrame(
            onDismiss = { showing = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { showing = false })
        ) {
            Text("Token ${"%,d".format(sum)}", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Column(
                Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                u.parts.filter { it.count > 0 }.forEach { p ->
                    val share = if (sum > 0) p.count.toFloat() / sum else 0f
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(p.name, fontSize = 13.sp)
                            Text(
                                "${p.count} (${Math.round(share * 100)}%)",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(p.color))
                        }
                    }
                }
                if (u.big.isNotEmpty()) {
                    Text(
                        "占用较大的消息",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                    u.big.forEach { m ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                showing = false
                                ChatJump.target.value = m
                                PendingChat.id = cid
                            }.padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(m.content.take(15) + "...", fontSize = 13.sp, maxLines = 1, modifier = Modifier.weight(1f))
                            Text("${m.content.length}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

private suspend fun load(app: BaiyuApp, cid: String): Usage? = withContext(Dispatchers.IO) {
    val characters = app.db.characterDao()
    val c = characters.observe(cid).first() ?: return@withContext null
    val messages = app.db.messageDao()
    val summaries = messages.summaryList(cid)
    val total = messages.recentAll(cid, Int.MAX_VALUE).size + summaries.size

    var persona = 0
    if (c.isGroup) {
        c.members.split(',').filter { it.isNotBlank() }.forEach {
            persona += characters.observe(it.trim()).first()?.aiPersona?.length ?: 0
        }
        persona += c.myPersona.length
    } else {
        persona = c.aiPersona.length + c.myPersona.length
    }
    val bookIds = c.linkedWorldBookIds.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val books = app.db.worldBookDao().getByIds(bookIds).sumOf { it.content.length }
    val stickers = app.db.stickerDao().usableByAi(cid).sumOf { it.name.length }
    val recent = messages.recentDone(cid, c.maxMemory.coerceAtLeast(1))
    val mine = recent.filter { it.role == "user" }.sumOf { it.content.length }
    val theirs = recent.filter { it.role != "user" }.sumOf { it.content.length }
    val hidden = setOf(MessageType.INNER_VOICE, MessageType.HINT, MessageType.SUMMARY)

    Usage(
        total,
        listOf(
            Part("核心人设", persona, Color(0xFFFF6B6B)),
            Part("世界书", books, Color(0xFF4ECDC4)),
            Part("表情包定义", stickers, Color(0xFFFFD93D)),
            Part("长期记忆(总结)", summaries.sumOf { it.content.length }, Color(0xFF45B7D1)),
            Part("短期记忆(用户)", mine, Color(0xFF96CEB4)),
            Part("短期记忆(AI)", theirs, Color(0xFFA8E6CF)),
            Part("系统格式指令", 800, Color(0xFFD4A5A5))
        ),
        recent.filter { it.content.length > 300 && it.type !in hidden }
            .sortedByDescending { it.content.length }
    )
}
