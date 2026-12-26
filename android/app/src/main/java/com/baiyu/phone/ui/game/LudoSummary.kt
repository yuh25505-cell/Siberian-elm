package com.baiyu.phone.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.room.withTransaction
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.ui.chat.ShareLink
import com.baiyu.phone.ui.chat.ShareLinkCodec
import kotlinx.coroutines.launch

/** 从对局记录里挑出问答：每一组第一项是问题，后面是两个人的话。 */
private fun questionsOf(log: List<String>): List<List<String>> {
    val result = mutableListOf<List<String>>()
    var current: MutableList<String>? = null
    log.forEach { line ->
        if (line.startsWith("【") && line.contains("抽到的问题是")) {
            current = mutableListOf(line.substringAfter("“").substringBeforeLast("”"))
        } else if (line.startsWith("本轮问答结束")) {
            current?.let { result.add(it) }
            current = null
        } else {
            current?.add(line)
        }
    }
    return result
}

/** 飞行棋结算页。 */
@Composable
internal fun LudoSummary(vm: LudoViewModel) {
    val who = vm.who ?: return
    val winner = vm.winner ?: return
    val app = LocalContext.current.applicationContext as BaiyuApp
    val real by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    val questions = questionsOf(vm.log)

    BackHandler { vm.quit() }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("🎉", fontSize = 56.sp)
        Text("恭喜 $winner 获胜！", color = MaterialTheme.colorScheme.onBackground, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (questions.isEmpty()) {
                Text("本局没有触发任何问答。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            questions.forEachIndexed { index, qa ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Q${index + 1}: ${qa.first()}", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    qa.drop(1).forEach { Text(it, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryButton("返回大厅") { vm.quit() }
            SummaryButton("再来一局") { vm.start(who) }
            SummaryButton("转发给角色") {
                if (real.none { it.id == who.id && !it.isGroup }) {
                    vm.message = "找不到与对手的聊天窗口，无法分享。"
                } else if (!sharing) {
                    sharing = true
                    val record = questions.mapIndexed { i, qa ->
                        "Q${i + 1}: ${qa.first()}\n" + qa.drop(1).joinToString("\n")
                    }.joinToString("\n\n")
                    // 记录里的“你”对角色来说是用户
                    val name = if (winner == "你") "用户" else winner
                    val body = "飞行棋游戏结束啦！🎉\n\n胜利者: $name\n\n--- 心动问答 ---\n$record"
                    val content = "[系统指令：刚刚结束了一局飞行棋。重要：本次游戏的胜利者是【$name】。这是游戏复盘，请根据这个结果，以你的角色人设，和用户聊聊刚才的游戏。]\n\n$body"
                    val card = ShareLinkCodec.encode(ShareLink("心动飞行棋 - 游戏复盘", "点击查看详细复盘记录", "游戏中心", body))
                    scope.launch {
                        val now = System.currentTimeMillis()
                        app.db.withTransaction {
                            app.db.messageDao().save(MessageEntity(newId(), who.id, "user", content, MessageStatus.DONE, now, MessageType.TEXT, card))
                            app.db.characterDao().touch(who.id, "心动飞行棋 - 游戏复盘", now)
                        }
                        vm.message = "游戏复盘已发送至与“${who.name}”的聊天中"
                        vm.quit()
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryButton(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = Color.White,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFFF375F))
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
    )
}
