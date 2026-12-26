package com.baiyu.phone.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.Avatar

private val Ink = Color(0xFF5E5CE6)

@Composable
internal fun UndercoverScreen(vm: UndercoverViewModel) {
    if (vm.screen == "play") SpyPlay(vm) else SpySetup(vm)
}

@Composable
private fun SpySetup(vm: UndercoverViewModel) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val players = gamePlayers(all)
    var random by rememberSaveable { mutableStateOf(false) }
    var count by rememberSaveable { mutableStateOf(5) }
    var picked by rememberSaveable { mutableStateOf(listOf<String>()) }

    BackHandler { vm.quit() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        Text("谁是卧底", color = MaterialTheme.colorScheme.onBackground, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SpyChip("手动邀请", !random) { random = false }
            SpyChip("随机邀请", random) { random = true }
        }
        if (random) {
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    SpyChip("－", false) { if (count > 2) count-- }
                    Text("$count", color = MaterialTheme.colorScheme.onBackground, fontSize = 64.sp, fontWeight = FontWeight.Bold)
                    SpyChip("＋", false) { if (count < players.size) count++ }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(players, key = { it.first.id }) { (c, label) ->
                    val on = c.id in picked
                    Column(
                        Modifier.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface)
                            .border(2.dp, if (on) Ink else Color.Transparent, RoundedCornerShape(18.dp))
                            .clickable { picked = if (on) picked - c.id else picked + c.id }
                            .padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Avatar(c.avatarPath, c.name, 52.dp)
                        Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, maxLines = 2, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        SpyButton(if (vm.busy) "AI正在出题…" else "开始游戏", Modifier.fillMaxWidth().padding(top = 12.dp), !vm.busy) {
            if (random) {
                if (players.size < count) vm.message = "可用玩家不足！需要 $count 人，但只有 ${players.size} 人可选。"
                else vm.start(players.map { it.first }.shuffled().take(count))
            } else {
                vm.start(players.map { it.first }.filter { it.id in picked })
            }
        }
    }
}

@Composable
private fun SpyPlay(vm: UndercoverViewModel) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val real by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val realIds = real.filter { !it.isGroup }.map { it.id }.toSet()
    var leaving by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var showWord by remember { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    var voting by remember { mutableStateOf<SpyPlayer?>(null) }
    var passing by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val wait = vm.wait

    BackHandler { if (vm.winner != null) vm.quit() else leaving = true }
    LaunchedEffect(vm.lines.size) { if (vm.lines.isNotEmpty()) list.animateScrollToItem(vm.lines.lastIndex) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        if (vm.winner == null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.End) {
                Text(
                    "我的词语",
                    color = Ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { showWord = true }.padding(vertical = 8.dp),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            vm.players.forEach { p ->
                val dead = p.id in vm.out
                Column(
                    Modifier.width(70.dp).alpha(if (dead) 0.35f else 1f).clip(RoundedCornerShape(16.dp))
                        .background(if (vm.active == p.id) Ink.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Avatar(p.avatar, p.name, 40.dp)
                    Text(p.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, maxLines = 1)
                    if (dead) Text("淘汰", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                }
            }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = list,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(vm.lines) { i, line ->
                val p = line.speaker
                if (p == null) {
                    Text(line.text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                } else {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(p.name, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (!p.isUser && vm.winner == null) {
                                Text("↻", color = Ink, fontSize = 20.sp, modifier = Modifier.clickable(enabled = !vm.rerolling) { vm.reroll(i) })
                            }
                        }
                        Text(line.text, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                vm.winner != null -> {
                    Text(vm.words(), color = MaterialTheme.colorScheme.onBackground, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        vm.players.joinToString("　") { "${it.name}·${spyRoleName(it.role)}" },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SpyButton("返回大厅", Modifier.weight(1f)) { vm.quit() }
                        SpyButton("分享给角色", Modifier.weight(1f)) { sharing = true }
                    }
                }
                wait is SpyWait.Speak -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
                        if (input.isEmpty()) Text(wait.hint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it },
                            maxLines = 4,
                            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                            cursorBrush = SolidColor(Ink),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    SpyButton("发言") {
                        wait.done.complete(input.trim().ifEmpty { "我过。" })
                        input = ""
                    }
                }
                wait is SpyWait.Vote -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    wait.targets.forEach { t -> SpyButton("投 ${t.name}") { voting = t } }
                    if (wait.canPass) SpyChip("弃票", false) { passing = true }
                }
                else -> Text(
                    if (vm.players.any { it.isUser && it.id in vm.out }) "你已淘汰，正在观战" else "等待其他玩家…",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (wait is SpyWait.Identity) {
        AppleDialog(
            title = wait.title,
            message = wait.text,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { wait.done.complete(Unit) }),
            onDismiss = {},
        )
    }
    if (showWord) {
        vm.players.firstOrNull { it.isUser }?.let { me ->
            AppleDialog(
                title = "你的身份是：【${spyRoleName(me.role)}】",
                message = if (me.word.isNotEmpty()) "你的词语是：【${me.word}】" else "你是一个白板，需要根据他人描述猜测平民词语。",
                actions = listOf(AppleAction("好", AppleAction.Style.Bold) { showWord = false }),
                onDismiss = { showWord = false },
            )
        }
    }
    if (wait is SpyWait.Vote) {
        voting?.let { t ->
            AppleInputDialog(
                title = "投票给 ${t.name} 的理由",
                initial = "",
                confirmText = "投票",
                onConfirm = {
                    voting = null
                    wait.done.complete(t.id to it.trim().ifEmpty { "没有理由，跟着感觉走。" })
                },
                onDismiss = { voting = null },
            )
        }
        if (passing) {
            AppleInputDialog(
                title = "弃票理由",
                initial = "",
                confirmText = "弃票",
                onConfirm = {
                    passing = false
                    wait.done.complete(null to it.trim())
                },
                onDismiss = { passing = false },
            )
        }
    }
    if (leaving) {
        AppleDialog(
            title = "退出游戏",
            message = "确定要中途退出游戏吗？当前进度不会保存。",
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
        val others = vm.players.filter { !it.isUser }
        var chosen by remember { mutableStateOf(others.map { it.id }) }
        BackHandler { sharing = false }
        Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).clickable(enabled = false) {}
                .statusBarsPadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("分享给", color = MaterialTheme.colorScheme.onBackground, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(others) { _, p ->
                    PlayerRow(p.avatar, p.name, p.id in chosen) {
                        chosen = if (p.id in chosen) chosen - p.id else chosen + p.id
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SpyButton("取消", Modifier.weight(1f)) { sharing = false }
                SpyButton("分享", Modifier.weight(1f), chosen.isNotEmpty()) {
                    sharing = false
                    vm.share(chosen.filter { it in realIds })
                }
            }
        }
    }
}

@Composable
private fun SpyButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(if (enabled) Ink else Ink.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SpyChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        fontSize = 16.sp,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (selected) Ink else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp),
    )
}
