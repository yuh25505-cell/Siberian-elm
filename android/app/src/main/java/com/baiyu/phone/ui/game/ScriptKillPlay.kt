package com.baiyu.phone.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar

@Composable
internal fun ScriptKillPlay(vm: ScriptKillViewModel) {
    var leaving by remember { mutableStateOf(false) }
    var dossier by remember { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    val wait = vm.wait
    val list = rememberLazyListState()

    BackHandler { leaving = true }
    LaunchedEffect(vm.lines.size) { if (vm.lines.isNotEmpty()) list.animateScrollToItem(vm.lines.lastIndex) }

    when {
        wait is SkWait.ChooseRole -> Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().padding(16.dp),
        ) {
            Text("选择你的角色", color = MaterialTheme.colorScheme.onBackground, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            LazyColumn(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(vm.script?.roles.orEmpty()) { i, r ->
                    Paper(r.name, r.description, Modifier.clickable { wait.done.complete(i) })
                }
            }
        }
        wait is SkWait.Ready -> Dossier(vm, "进入游戏") { wait.done.complete(Unit) }
        dossier -> {
            BackHandler { dossier = false }
            Dossier(vm, "合上档案") { dossier = false }
        }
        else -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("退出", color = Case, fontSize = 16.sp, modifier = Modifier.clickable { leaving = true })
                Text(
                    "${vm.script?.name} · ${vm.phase}", color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
                Text("档案", color = Case, fontSize = 16.sp, modifier = Modifier.clickable { dossier = true })
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                vm.players.forEach { p ->
                    Column(Modifier.width(62.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.border(2.dp, if (vm.speaking == p.id) Case else Color.Transparent, CircleShape).padding(3.dp)) {
                            Avatar(p.avatar, p.name, 42.dp)
                        }
                        Text(p.role.name, color = MaterialTheme.colorScheme.onBackground, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(), state = list,
                contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(vm.lines) { i, line ->
                    val p = line.speaker
                    if (p == null) {
                        Text(line.text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    } else {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface).padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${p.role.name}（${p.name}）", color = Case, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (!p.isUser && vm.winner == null) {
                                    Text("↻", color = Case, fontSize = 20.sp, modifier = Modifier.clickable(enabled = !vm.rerolling) { vm.reroll(i) })
                                }
                            }
                            Text(line.text, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                when (wait) {
                    is SkWait.Speak -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
                            if (input.isEmpty()) Text(wait.hint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
                            BasicTextField(
                                value = input, onValueChange = { input = it }, maxLines = 4,
                                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                                cursorBrush = SolidColor(Case), modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        CaseButton("发言") {
                            wait.done.complete(input.trim().ifEmpty { "我没什么好说的，过。" })
                            input = ""
                        }
                    }
                    is SkWait.Search -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CaseButton("搜证 ${wait.left}/${wait.total}", Modifier.weight(1f), wait.left > 0) { wait.done.complete(true) }
                        CaseButton(wait.next, Modifier.weight(1f)) { wait.done.complete(false) }
                    }
                    is SkWait.Vote -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        vm.players.forEach { p -> CaseButton("投 ${p.role.name}") { wait.done.complete(p.id) } }
                        CaseButton("弃票") { wait.done.complete(null) }
                    }
                    else -> Text("等待其他玩家…", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }

    if (wait is SkWait.Reveal) {
        AppleDialog(
            title = "发现个人线索",
            message = wait.clue.description,
            actions = listOf(
                AppleAction("隐藏") { wait.done.complete(false) },
                AppleAction("公开", AppleAction.Style.Bold) { wait.done.complete(true) },
            ),
            onDismiss = {},
        )
    }
    if (wait is SkWait.Found) {
        AppleDialog(
            title = "搜证结果",
            message = wait.text,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { wait.done.complete(Unit) }),
            onDismiss = {},
        )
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
}

@Composable
private fun Paper(title: String, text: String, modifier: Modifier = Modifier) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface).then(modifier).padding(16.dp)) {
        Text(title, color = Case, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(text, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** 我的角色和搜到的线索。 */
@Composable
private fun Dossier(vm: ScriptKillViewModel, button: String, onClose: () -> Unit) {
    val role = vm.me?.role ?: return
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        Text("你的角色：${role.name}", color = MaterialTheme.colorScheme.onBackground, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        LazyColumn(Modifier.weight(1f).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Paper("角色介绍", role.description) }
            item { Paper("你的时间线", role.storyline.replace("**", "").ifEmpty { "（暂无时间线信息）" }) }
            item { Paper("你的任务", role.tasks) }
            items(vm.myClues) { Paper("线索 · ${it.source}", it.description) }
        }
        CaseButton(button, Modifier.fillMaxWidth(), onClick = onClose)
    }
}
