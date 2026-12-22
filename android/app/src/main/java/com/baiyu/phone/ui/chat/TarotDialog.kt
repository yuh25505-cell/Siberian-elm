package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.service.ReplyService
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlinx.coroutines.launch

private data class TarotCard(val name: String, val upright: String, val reversed: String)

private const val TAG = "[塔罗占卜]"

private val SPREADS = listOf(
    "单张牌 - 快速指引" to listOf("核心指引"),
    "三张牌 - 过去/现在/未来" to listOf("过去", "现在", "未来"),
    "三张牌 - 情境/挑战/建议" to listOf("情境", "挑战", "建议"),
    "凯尔特十字 - 深度分析" to listOf("现状", "挑战", "根基", "过去", "目标", "未来", "自我认知", "外部影响", "希望与恐惧", "最终结果"),
)

private val CARD = Regex("name:\\s*\"(.*?)\",\\s*upright:\\s*\"(.*?)\",\\s*reversed:\\s*\"(.*?)\"")

/** 塔罗占卜：写问题、选牌阵、抽牌，把结果发到当前聊天请对方解读；历史从当前聊天记录里找。 */
@Composable
internal fun TarotDialog(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val deck = remember {
        runCatching {
            val text = app.assets.open("tarot.js").bufferedReader().use { it.readText() }
            CARD.findAll(text).map { TarotCard(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }.toList()
        }.getOrDefault(emptyList())
    }
    var question by remember { mutableStateOf("") }
    var spread by remember { mutableStateOf(0) }
    var allowReversed by remember { mutableStateOf(true) }
    var drawn by remember { mutableStateOf(emptyList<Pair<TarotCard, Boolean>>()) }
    var sending by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(emptyList<String>()) }

    LaunchedEffect(showHistory) {
        val cid = AppState.openChatId
        if (showHistory && cid != null) {
            history = app.db.messageDao().recentDone(cid, 2000)
                .filter { it.role == "user" && it.content.startsWith(TAG) }
                .map { it.content.removePrefix(TAG).removeSuffix("请帮我解读一下。").trim() }
        }
    }

    fun lines() = drawn.mapIndexed { i, (card, rev) ->
        "牌位 ${i + 1}【${SPREADS[spread].second[i]}】：${card.name} (${if (rev) "逆位" else "正位"})\n含义：${if (rev) card.reversed else card.upright}"
    }

    fun send() {
        val cid = AppState.openChatId ?: return
        sending = true
        val text = "$TAG\n牌阵：${SPREADS[spread].first}\n问题：${question.trim()}\n\n" +
            lines().joinToString("\n\n") + "\n\n请帮我解读一下。"
        scope.launch {
            val now = System.currentTimeMillis()
            app.db.messageDao().save(MessageEntity(newId(), cid, "user", text, MessageStatus.DONE, now, MessageType.TEXT, ""))
            app.db.characterDao().touch(cid, TAG, now)
            if (app.apiSettings.config.value.ready) ReplyService.start(app, cid)
            onClose()
        }
    }

    @Composable
    fun card(text: String) = Text(
        text,
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface).padding(16.dp)
    )

    Dialog(
        onDismissRequest = { if (showHistory) showHistory = false else onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                ScreenTopBar(
                    title = if (showHistory) "占卜历史" else "塔罗占卜",
                    leading = {
                        TextButton(onClick = { if (showHistory) showHistory = false else onClose() }) {
                            Text(if (showHistory) "返回" else "取消", fontSize = 17.sp)
                        }
                    },
                    trailing = {
                        if (!showHistory) {
                            TextButton(onClick = { if (drawn.isEmpty()) showHistory = true else drawn = emptyList() }) {
                                Text(if (drawn.isEmpty()) "历史" else "重抽", fontSize = 17.sp)
                            }
                        }
                    }
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    if (showHistory) {
                        history.forEach { card(it) }
                    } else if (drawn.isEmpty()) {
                        Box(
                            Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface).padding(16.dp)
                        ) {
                            if (question.isEmpty()) Text("你的问题", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 17.sp)
                            BasicTextField(
                                value = question,
                                onValueChange = { question = it },
                                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        GroupedList {
                            SPREADS.forEachIndexed { i, s ->
                                if (i > 0) RowDivider()
                                GroupedRow(s.first, spread == i) { spread = i }
                            }
                        }
                        GroupedList {
                            GroupedRow("包含逆位", allowReversed) { allowReversed = !allowReversed }
                        }
                    } else {
                        lines().forEach { card(it) }
                    }
                }
                if (!showHistory) {
                    val enabled = !sending && question.isNotBlank() && deck.size >= SPREADS[spread].second.size
                    Box(
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 1f else 0.4f))
                            .clickable(enabled = enabled) {
                                if (drawn.isEmpty()) {
                                    drawn = deck.shuffled().take(SPREADS[spread].second.size)
                                        .map { it to (allowReversed && Math.random() < 0.5) }
                                } else send()
                            }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (drawn.isEmpty()) "抽牌" else "发送解读", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
