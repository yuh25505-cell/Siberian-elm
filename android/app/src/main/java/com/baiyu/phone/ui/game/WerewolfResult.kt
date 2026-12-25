package com.baiyu.phone.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.components.Avatar

/** 结算页；点“发送复盘到聊天”后在同一页勾选角色。NPC 没有聊天窗口，可以勾但发送时会跳过。 */
@Composable
internal fun WerewolfResult(vm: WerewolfViewModel) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val real by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val realIds = real.filter { !it.isGroup }.map { it.id }.toSet()
    var sharing by remember { mutableStateOf(false) }
    val others = vm.players.filter { !it.isUser }
    var chosen by remember { mutableStateOf(others.map { it.id }) }

    BackHandler { if (sharing) sharing = false else vm.quit() }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            if (sharing) "选择要发送的玩家" else "🏆 ${vm.winner}胜利",
            color = MaterialTheme.colorScheme.onBackground, fontSize = 28.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (sharing) {
                items(others, key = { it.id }) { p ->
                    PlayerRow(p.avatar, p.name, p.id in chosen) {
                        chosen = if (p.id in chosen) chosen - p.id else chosen + p.id
                    }
                }
            } else {
                item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                        Text("游戏天数 ${vm.day} 天", color = Moon, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(vm.summary.orEmpty(), color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
                    }
                }
                items(vm.players, key = { it.id }) { p ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(p.avatar, p.name, 38.dp)
                        Text(p.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, modifier = Modifier.weight(1f).padding(start = 10.dp))
                        Text(
                            "${p.role.icon} ${p.role.label} · ${if (p.id in vm.dead) "淘汰" else "存活"}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
                        )
                    }
                }
            }
        }
        if (sharing) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WolfButton("全选", Modifier.weight(1f)) { chosen = others.map { it.id } }
                WolfButton("全不选", Modifier.weight(1f)) { chosen = emptyList() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WolfButton("取消", Modifier.weight(1f)) { sharing = false }
                WolfButton("发送", Modifier.weight(1f), chosen.isNotEmpty()) { vm.share(chosen.filter { it in realIds }) }
            }
        } else {
            Text(
                "查看对局记录", color = Moon, fontSize = 16.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clickable { vm.screen = "record" }.padding(6.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WolfButton("发送复盘到聊天", Modifier.weight(1f)) { sharing = true }
                WolfButton("返回大厅", Modifier.weight(1f)) { vm.quit() }
            }
        }
    }
}
