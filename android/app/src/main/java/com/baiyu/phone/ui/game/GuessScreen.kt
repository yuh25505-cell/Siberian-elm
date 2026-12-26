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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar

private val Sun = Color(0xFFFF9500)

@Composable
internal fun GuessScreen(vm: GuessViewModel) {
    if (vm.screen == "play") GuessPlay(vm) else GuessSetup(vm)
}

@Composable
private fun GuessSetup(vm: GuessViewModel) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val players = gamePlayers(all)
    var picked by rememberSaveable { mutableStateOf("") }
    var giving by rememberSaveable { mutableStateOf(true) }
    var word by rememberSaveable { mutableStateOf("") }
    val who = (players.firstOrNull { it.first.id == picked } ?: players.firstOrNull())?.first

    BackHandler { vm.quit() }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()
            .imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text("你说我猜", color = MaterialTheme.colorScheme.onBackground, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            players.forEach { (c, label) ->
                Column(
                    Modifier.width(76.dp).clickable { picked = c.id },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.border(3.dp, if (who?.id == c.id) Sun else Color.Transparent, CircleShape).padding(5.dp)) {
                        Avatar(c.avatarPath, c.name, 54.dp)
                    }
                    Text(label, color = MaterialTheme.colorScheme.onBackground, fontSize = 12.sp, maxLines = 2, textAlign = TextAlign.Center)
                }
            }
        }
        if (players.isEmpty()) Text("还没有可以一起玩的好友哦~", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(true to "我出题", false to "AI出题").forEach { (mine, label) ->
                Box(
                    Modifier.weight(1f).height(90.dp).clip(RoundedCornerShape(22.dp))
                        .background(if (giving == mine) Sun else MaterialTheme.colorScheme.surface)
                        .clickable { giving = mine },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = if (giving == mine) Color.White else MaterialTheme.colorScheme.onSurface,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        if (giving) GuessInput(word, "你要出的词", Modifier.fillMaxWidth()) { word = it }
        GuessButton(if (vm.busy) "准备中…" else "开始", Modifier.fillMaxWidth(), enabled = !vm.busy) {
            vm.start(who, giving, word)
        }
    }
}

@Composable
private fun GuessPlay(vm: GuessViewModel) {
    val who = vm.opponent ?: return
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val canShare = all.any { it.id == who.id && !it.isGroup }
    var input by rememberSaveable { mutableStateOf("") }
    var leaving by remember { mutableStateOf(false) }
    val list = rememberLazyListState()

    BackHandler { if (vm.result != null) vm.quit() else leaving = true }
    LaunchedEffect(vm.lines.size) { if (vm.lines.isNotEmpty()) list.animateScrollToItem(vm.lines.lastIndex) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        if (vm.result == null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.End) {
                Text(
                    "放弃",
                    color = Sun,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { vm.end("玩家放弃了游戏。") }.padding(vertical = 8.dp),
                )
            }
        }
        Column(
            Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Sun).padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("与 ${who.name}", color = Color.White, fontSize = 14.sp)
            Text(
                if (vm.iGive || vm.result != null) vm.word else "？".repeat(vm.word.length),
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = list,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(vm.lines) { i, line ->
                if (line.speaker == null) {
                    Text(
                        line.text,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (line.fromUser) Arrangement.End else Arrangement.Start) {
                        if (!line.fromUser) Avatar(who.avatarPath, who.name, 34.dp)
                        Column(Modifier.weight(1f, fill = false).padding(horizontal = 8.dp)) {
                            Text(
                                line.text,
                                color = if (line.fromUser) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 16.sp,
                                modifier = Modifier.clip(RoundedCornerShape(18.dp))
                                    .background(if (line.fromUser) Sun else MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                            )
                            if (!line.fromUser && vm.result == null && vm.lines.getOrNull(i - 1)?.fromUser == true) {
                                Text("↻", color = Sun, fontSize = 20.sp, modifier = Modifier.clickable { vm.reroll(i) }.padding(6.dp))
                            }
                        }
                        if (line.fromUser) Avatar(vm.myAvatar, vm.myName, 34.dp)
                    }
                }
            }
        }
        val result = vm.result
        if (result != null) {
            Column(
                Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surface).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(result, color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GuessButton("返回大厅", Modifier.weight(1f)) { vm.quit() }
                    if (canShare) GuessButton("转发给角色", Modifier.weight(1f)) { vm.share() }
                }
            }
        } else {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GuessInput(input, if (vm.busy) "等待回应…" else if (vm.iGive) "给提示" else "猜一猜", Modifier.weight(1f)) { input = it }
                GuessButton("发送", enabled = !vm.busy && input.isNotBlank()) {
                    vm.send(input.trim())
                    input = ""
                }
            }
        }
    }

    if (leaving) {
        AppleDialog(
            title = "退出游戏",
            message = "确定要中途退出游戏吗？谜底将会揭晓。",
            actions = listOf(
                AppleAction("取消") { leaving = false },
                AppleAction("退出", AppleAction.Style.Destructive) {
                    leaving = false
                    vm.end("游戏被中途放弃。")
                },
            ),
            onDismiss = { leaving = false },
        )
    }
}

@Composable
private fun GuessInput(value: String, hint: String, modifier: Modifier, onChange: (String) -> Unit) {
    Box(modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 18.dp, vertical = 12.dp)) {
        if (value.isEmpty()) Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            maxLines = 4,
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
            cursorBrush = SolidColor(Sun),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun GuessButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(if (enabled) Sun else Sun.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}
