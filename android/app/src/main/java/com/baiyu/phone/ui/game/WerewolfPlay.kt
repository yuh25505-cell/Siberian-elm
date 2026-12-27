package com.baiyu.phone.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.domain.game.WolfRole
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar

/** 对局页：两边是座位，中间是记录，点座位选人。 */
@Composable
internal fun WerewolfPlay(vm: WerewolfViewModel) {
    var leaving by remember { mutableStateOf(false) }
    var showRole by remember { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    val wait = vm.wait
    var picked by remember(wait) { mutableStateOf<String?>(null) }
    val list = rememberLazyListState()

    BackHandler { leaving = true }
    LaunchedEffect(vm.lines.size) { if (vm.lines.isNotEmpty()) list.animateScrollToItem(vm.lines.lastIndex) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).navigationBarsPadding().imePadding()) {
        val sky = if (vm.night) listOf(Color(0xFF14143A), Color(0xFF3A3A8C)) else listOf(Color(0xFFE8710A), Color(0xFFF2A93B))
        Row(
            Modifier.fillMaxWidth().background(Brush.horizontalGradient(sky)).statusBarsPadding().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("退出", color = Color.White, fontSize = 16.sp, modifier = Modifier.clickable { leaving = true })
            Text(
                (if (vm.night) "🌙 " else "☀️ ") + "第 ${vm.day.coerceAtLeast(1)} " + (if (vm.night) "夜" else "天"),
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
            Text("身份", color = Color.White, fontSize = 16.sp, modifier = Modifier.clickable { showRole = true })
        }
        val pickWait = wait as? WolfWait.Pick
        val half = (vm.players.size + 1) / 2
        Row(Modifier.weight(1f).fillMaxWidth()) {
            @Composable
            fun Seats(from: Int, seats: List<WolfPlayer>) {
                Column(Modifier.width(68.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
                    seats.forEachIndexed { i, p ->
                        val out = p.id in vm.dead
                        val canPick = pickWait != null && p.id in pickWait.targets
                        val mate = vm.me?.role == WolfRole.WOLF && p.role == WolfRole.WOLF
                        val ring = when {
                            picked == p.id -> Color(0xFFFF3B30)
                            vm.speaking == p.id -> Color(0xFF34C759)
                            canPick -> Moon
                            else -> Color.Transparent
                        }
                        Column(
                            Modifier.fillMaxWidth().alpha(if (out) 0.35f else 1f).clickable(enabled = canPick) { picked = p.id },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.border(2.dp, ring, CircleShape).padding(3.dp)) {
                                Avatar(p.avatar, p.name, if (vm.players.size > 9) 34.dp else 42.dp)
                            }
                            Text(
                                (if (out) "✕" else if (mate) "🐺" else "${from + i}") + " ${p.name}",
                                color = MaterialTheme.colorScheme.onBackground, fontSize = 11.sp, maxLines = 1,
                            )
                        }
                    }
                }
            }
            Seats(1, vm.players.take(half))
            LazyColumn(
                Modifier.weight(1f).fillMaxHeight(),
                state = list,
                contentPadding = PaddingValues(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(vm.lines) { i, line ->
                    val p = line.speaker
                    if (p == null) {
                        Text(line.text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    } else {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(p.name, color = Moon, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (!p.isUser && p.id !in vm.dead && vm.winner == null) {
                                    Text("↻", color = Moon, fontSize = 20.sp, modifier = Modifier.clickable(enabled = !vm.rerolling) { vm.reroll(i) })
                                }
                            }
                            Text(line.text, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
                        }
                    }
                }
            }
            Seats(half + 1, vm.players.drop(half))
        }
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (wait) {
                is WolfWait.Speak -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
                        if (input.isEmpty()) Text("请输入你的发言...", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it },
                            maxLines = 4,
                            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                            cursorBrush = SolidColor(Moon),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    WolfButton("结束发言") {
                        wait.done.complete(input.trim().ifEmpty { "我过麦。" })
                        input = ""
                    }
                }
                is WolfWait.Pick -> {
                    Text(wait.title, color = MaterialTheme.colorScheme.onBackground, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        wait.passText?.let { WolfButton(it, Modifier.weight(1f)) { wait.done.complete(null) } }
                        val name = vm.players.firstOrNull { it.id == picked }?.name
                        WolfButton(if (name == null) "确定" else "确定 $name", Modifier.weight(1f), name != null) {
                            wait.done.complete(picked)
                        }
                    }
                }
                is WolfWait.Witch -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    wait.saveName?.let { WolfButton("使用解药救 $it", Modifier.fillMaxWidth()) { wait.done.complete("save") } }
                    if (wait.canPoison) WolfButton("使用毒药", Modifier.fillMaxWidth()) { wait.done.complete("poison") }
                    WolfButton("跳过", Modifier.fillMaxWidth()) { wait.done.complete("none") }
                }
                else -> Text(
                    if (vm.me?.id in vm.dead) "你已淘汰，正在观战" else "等待其他玩家…",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (wait is WolfWait.Notice) {
        AppleDialog(
            title = wait.title,
            message = wait.text,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { wait.done.complete(Unit) }),
            onDismiss = {},
        )
    }
    if (showRole) {
        AppleDialog(
            title = "${vm.me?.role?.icon} ${vm.me?.role?.label}",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { showRole = false }),
            onDismiss = { showRole = false },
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
internal fun WolfButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(if (enabled) Moon else Moon.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
