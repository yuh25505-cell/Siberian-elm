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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp

/** 结算、对局记录、选角色发送，都在这一页里切换。 */
@Composable
internal fun ScriptKillResult(vm: ScriptKillViewModel) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    var mode by remember { mutableStateOf("result") }
    // NPC 没有自己的聊天窗口，不能发复盘
    val others = vm.players.filter { p -> !p.isUser && all.any { it.id == p.id } }
    var chosen by remember { mutableStateOf(vm.players.filter { !it.isUser }.map { it.id }) }
    val sending = chosen.filter { id -> others.any { it.id == id } }

    BackHandler { if (mode == "result") vm.quit() else mode = "result" }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            when (mode) {
                "share" -> "选择要发送的玩家"
                "record" -> "对局记录"
                else -> "🔍 ${vm.winner}胜利"
            },
            color = MaterialTheme.colorScheme.onBackground, fontSize = 28.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (mode) {
                "share" -> items(others, key = { it.id }) { p ->
                    PlayerRow(p.avatar, p.name, p.id in chosen) {
                        chosen = if (p.id in chosen) chosen - p.id else chosen + p.id
                    }
                }
                "record" -> items(vm.lines) { line ->
                    Text(
                        line.speaker?.let { "${it.role.name}：${line.text}" } ?: line.text,
                        color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp,
                    )
                }
                else -> {
                    item { Sheet("本局摘要", vm.summary.orEmpty()) }
                    item { Sheet("真相", vm.script?.truth.orEmpty()) }
                    item {
                        Sheet("玩家身份", vm.players.joinToString("\n") { "${it.name}：${it.role.name}${if (it.role.isKiller) " 🔪凶手" else ""}" })
                    }
                    item { Sheet("投票详情", vm.votes.joinToString("\n") { "${it.first} → ${it.second}" }) }
                }
            }
        }
        when (mode) {
            "share" -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CaseButton(if (sending.size == others.size) "全不选" else "全选", Modifier.weight(1f)) {
                    chosen = if (sending.size == others.size) emptyList() else others.map { it.id }
                }
                CaseButton("发送", Modifier.weight(1f), sending.isNotEmpty()) { vm.share(sending) }
            }
            "record" -> CaseButton("回到结算", Modifier.fillMaxWidth()) { mode = "result" }
            else -> {
                Text(
                    "查看对局记录", color = Case, fontSize = 16.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clickable { mode = "record" }.padding(6.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (others.isNotEmpty()) CaseButton("发送复盘到聊天", Modifier.weight(1f)) { mode = "share" }
                    CaseButton("返回大厅", Modifier.weight(1f)) { vm.quit() }
                }
            }
        }
    }
}

@Composable
private fun Sheet(title: String, text: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
        Text(title, color = Case, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(text, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
    }
}
