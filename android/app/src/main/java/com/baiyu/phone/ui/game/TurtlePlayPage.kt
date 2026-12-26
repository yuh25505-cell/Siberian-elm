package com.baiyu.phone.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar

@Composable
internal fun TurtlePlayPage(vm: TurtleViewModel) {
    var input by rememberSaveable { mutableStateOf("") }
    var leaving by remember { mutableStateOf(false) }
    var revealing by remember { mutableStateOf(false) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    val host = vm.provider ?: return
    val app = LocalContext.current.applicationContext as BaiyuApp
    val real by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val realIds = real.filter { !it.isGroup }.map { it.id }.toSet()

    BackHandler { if (vm.revealed) vm.quit() else leaving = true }
    LaunchedEffect(vm.log.size) { if (vm.log.isNotEmpty()) list.animateScrollToItem(vm.log.lastIndex) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        if (!vm.revealed) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.End) {
                Text(
                    "揭晓答案",
                    color = Sea,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { revealing = true }.padding(vertical = 8.dp),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            vm.players.forEach { p ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(56.dp)) {
                    Box(Modifier.border(2.dp, if (vm.active == p.id) Sea else Color.Transparent, CircleShape).padding(3.dp)) {
                        Avatar(p.avatar, p.name, 44.dp)
                    }
                    Text(
                        (if (p.id == host.id) "👑" else "") + p.name,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
            }
        }
        Column(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().heightIn(max = 150.dp).clip(RoundedCornerShape(18.dp))
                .background(Sea.copy(alpha = 0.14f)).verticalScroll(rememberScrollState()).padding(14.dp),
        ) {
            Text(vm.riddle, color = MaterialTheme.colorScheme.onBackground, fontSize = 16.sp, lineHeight = 23.sp)
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = list,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(vm.log) { LogRow(it) }
        }
        if (vm.revealed) {
            Column(
                Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surface).padding(16.dp),
            ) {
                Text("谜底", color = Sea, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    vm.solution,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(vertical = 10.dp).heightIn(max = 160.dp).verticalScroll(rememberScrollState()),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TurtleButton("返回大厅", Modifier.weight(1f)) { vm.quit() }
                    TurtleButton("分享给角色", Modifier.weight(1f)) { sharing = true }
                }
            }
        } else {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (host.isUser) {
                    TurtleButton("下一轮", Modifier.fillMaxWidth(), enabled = !vm.busy) { vm.nextRound() }
                } else {
                    TurtleField(input, "提问或猜谜底", 1) { input = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TurtleButton("重来", Modifier.weight(1f), enabled = !vm.busy) { vm.reroll() }
                    if (!host.isUser) {
                        val ready = !vm.busy && input.isNotBlank()
                        TurtleButton("猜谜底", Modifier.weight(1f), enabled = ready) {
                            vm.guess(input.trim())
                            input = ""
                        }
                        TurtleButton("提问", Modifier.weight(1f), enabled = ready) {
                            vm.ask(input.trim())
                            input = ""
                        }
                    }
                }
            }
        }
    }

    vm.pendingAsk?.let { ask ->
        val options = if (ask.guess) listOf("对", "不对") else listOf("是", "否", "无关")
        AppleDialog(
            title = ask.title,
            message = ask.text,
            actions = options.map { o -> AppleAction(o) { ask.reply.complete(o) } },
            onDismiss = {},
        )
    }
    if (revealing) {
        AppleDialog(
            title = "揭晓答案",
            message = "确定要提前揭晓答案并结束游戏吗？",
            actions = listOf(
                AppleAction("取消") { revealing = false },
                AppleAction("确定", AppleAction.Style.Destructive) {
                    revealing = false
                    vm.reveal()
                },
            ),
            onDismiss = { revealing = false },
        )
    }
    if (leaving) {
        AppleDialog(
            title = "退出游戏",
            message = "确定要中途退出游戏吗？",
            actions = listOf(
                AppleAction("取消") { leaving = false },
                AppleAction("退出", AppleAction.Style.Destructive) {
                    leaving = false
                    vm.quit()
                },
            ),
            onDismiss = { leaving = false },
        )
    }
    if (sharing) {
        ShareSheet(vm.players.filter { !it.isUser && it.id != host.id }, onCancel = { sharing = false }) {
            sharing = false
            vm.share(it.filter { id -> id in realIds })
        }
    }
}

@Composable
private fun LogRow(log: TurtleLog) {
    val who = log.who
    if (who == null) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(log.text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
        return
    }
    val answer = log.kind == TurtleLogKind.ANSWER
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (answer) Arrangement.End else Arrangement.Start) {
        if (!answer) Avatar(who.avatar, who.name, 34.dp)
        Column(Modifier.padding(horizontal = 8.dp).weight(1f, fill = false)) {
            if (!answer) Text(who.name, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Text(
                log.text,
                color = if (answer) Color.White else MaterialTheme.colorScheme.onSurface,
                fontSize = 16.sp,
                modifier = Modifier.clip(RoundedCornerShape(16.dp))
                    .background(
                        when {
                            answer -> Sea
                            log.kind == TurtleLogKind.GUESS -> Color(0xFFFF9F0A).copy(alpha = 0.25f)
                            else -> MaterialTheme.colorScheme.surface
                        }
                    ).padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        if (answer) Avatar(who.avatar, who.name, 34.dp)
    }
}

@Composable
private fun ShareSheet(players: List<TurtlePlayer>, onCancel: () -> Unit, onConfirm: (List<String>) -> Unit) {
    var picked by remember { mutableStateOf(players.map { it.id }) }
    BackHandler(onBack = onCancel)
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Text(
            "分享给",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(20.dp),
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            players.forEach { p ->
                PlayerRow(p.avatar, p.name, p.id in picked) {
                    picked = if (p.id in picked) picked - p.id else picked + p.id
                }
            }
        }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TurtleButton("全选", Modifier.weight(1f)) { picked = players.map { it.id } }
            TurtleButton("全不选", Modifier.weight(1f)) { picked = emptyList() }
        }
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TurtleButton("取消", Modifier.weight(1f), onClick = onCancel)
            TurtleButton("分享", Modifier.weight(1f), enabled = picked.isNotEmpty()) { onConfirm(picked) }
        }
    }
}
