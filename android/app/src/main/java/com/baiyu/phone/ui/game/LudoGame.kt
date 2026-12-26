package com.baiyu.phone.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.game.LudoBankStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar

private val Pink = Color(0xFFFF375F)
private val Blue = Color(0xFF0A84FF)

@Composable
internal fun LudoScreen(vm: LudoViewModel) {
    if (vm.screen == "play") LudoPlay(vm) else LudoSetup(vm)
}

@Composable
private fun LudoSetup(vm: LudoViewModel) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val players = gamePlayers(all)
    var picked by remember { mutableStateOf("") }
    val who = (players.firstOrNull { it.first.id == picked } ?: players.firstOrNull())?.first
    val banks = remember { LudoBankStore.get(app).load() }
    val chosen = banks.firstOrNull { it.id == vm.bankId }?.id.orEmpty()

    BackHandler { vm.quit() }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
    ) {
        Text("🎲", fontSize = 72.sp)
        Text("心动飞行棋", color = MaterialTheme.colorScheme.onBackground, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            players.forEach { (c, label) ->
                Column(Modifier.width(76.dp).clickable { picked = c.id }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.border(3.dp, if (who?.id == c.id) Pink else Color.Transparent, CircleShape).padding(5.dp)) {
                        Avatar(c.avatarPath, c.name, 54.dp)
                    }
                    Text(label, color = MaterialTheme.colorScheme.onBackground, fontSize = 12.sp, maxLines = 2, textAlign = TextAlign.Center)
                }
            }
        }
        if (players.isEmpty()) Text("还没有可以一起玩的好友哦~", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf("" to "默认题库") + banks.map { it.id to it.name }).forEach { (id, name) ->
                Text(
                    name,
                    color = if (chosen == id) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(if (chosen == id) Pink else MaterialTheme.colorScheme.surface)
                        .clickable { vm.bankId = id }.padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }
        LudoButton("开始", true) { vm.start(who) }
    }
}

@Composable
private fun LudoPlay(vm: LudoViewModel) {
    val who = vm.who ?: return
    var leaving by remember { mutableStateOf(false) }
    var restarting by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    val list = rememberLazyListState()

    BackHandler { if (vm.winner != null) vm.quit() else leaving = true }
    LaunchedEffect(vm.log.size) { if (vm.log.isNotEmpty()) list.animateScrollToItem(vm.log.lastIndex) }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()
            .imePadding().padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (vm.winner == null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    "重新开始",
                    color = Pink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { restarting = true }.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // 蛇形棋盘：横排走到头，下一行掉头
            (0..LUDO_END).chunked(7).forEachIndexed { row, cells ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (if (row % 2 == 0) cells else cells.reversed()).forEach { i ->
                        Box(
                            Modifier.weight(1f).aspectRatio(1.2f).clip(RoundedCornerShape(10.dp))
                                .background(if (i == LUDO_END) Pink.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center,
                        ) {
                            val here = (if (vm.mine == i) "🔵" else "") + (if (vm.his == i) "🔴" else "")
                            val empty = if (i == LUDO_END) "🏁" else if (vm.hasQuestion(i)) "❓" else ""
                            Text(here.ifEmpty { empty }, fontSize = if (vm.mine == i && vm.his == i) 12.sp else 18.sp)
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Text("🔵 你${if (vm.mine < 0) " · 待起飞" else ""}", color = Blue, fontWeight = FontWeight.SemiBold)
            Text("🔴 ${who.name}${if (vm.his < 0) " · 待起飞" else ""}", color = Pink, fontWeight = FontWeight.SemiBold)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(vm.log) { index, line ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(line, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    if (vm.canReroll(index)) {
                        Text(
                            if (vm.rerolling == index) "…" else "↻",
                            color = Pink,
                            fontSize = 20.sp,
                            modifier = Modifier.clickable(enabled = vm.rerolling == null) { vm.reroll(index) }
                                .padding(start = 12.dp),
                        )
                    }
                }
            }
        }
        val asking = vm.asking
        when {
            vm.winner != null -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LudoButton("返回大厅", true) { vm.quit() }
                LudoButton("再来一局", !vm.busy) { vm.start(who) }
            }
            asking != null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    if (text.isEmpty()) Text(asking, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        maxLines = 4,
                        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                        cursorBrush = SolidColor(Pink),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                LudoButton("发送", text.isNotBlank()) {
                    vm.submit(text.trim())
                    text = ""
                }
            }
            else -> LudoButton(if (vm.myTurn && !vm.busy) "🎲 掷骰子" else "请稍候…", vm.myTurn && !vm.busy) { vm.roll() }
        }
    }

    if (restarting) {
        AppleDialog(
            title = "重新开始",
            message = "确定要重新开始这一局吗？",
            actions = listOf(
                AppleAction("取消") { restarting = false },
                AppleAction("确定", AppleAction.Style.Destructive) {
                    restarting = false
                    text = ""
                    vm.start(who)
                },
            ),
            onDismiss = { restarting = false },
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
}

@Composable
private fun LudoButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = Color.White,
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (enabled) Pink else Pink.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 28.dp, vertical = 13.dp),
    )
}
