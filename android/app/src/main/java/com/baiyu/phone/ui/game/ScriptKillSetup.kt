package com.baiyu.phone.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.domain.game.ScriptKillLibrary

internal val Case = Color(0xFFA2845E)

@Composable
internal fun ScriptKillSetup(vm: ScriptKillViewModel) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val candidates = gamePlayers(all)
    val monitors by remember { KkStore.get(app).monitors }.collectAsState()
    val scripts = vm.scripts + ScriptKillLibrary.list(monitors).map { ScriptKillLibrary.toScript(it) }
    var scriptId by rememberSaveable { mutableStateOf(vm.scripts.first().id) }
    var free by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable { mutableStateOf(listOf<String>()) }
    var managing by rememberSaveable { mutableStateOf(false) }
    val script = scripts.firstOrNull { it.id == scriptId } ?: scripts.first()

    if (managing) {
        ScriptKillManager(onClose = { managing = false })
        return
    }

    BackHandler { vm.quit() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("剧本杀", color = MaterialTheme.colorScheme.onBackground, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("剧本库", color = Case, fontSize = 17.sp, modifier = Modifier.clickable { managing = true }.padding(8.dp))
        }
        LazyRow(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(scripts, key = { it.id }) { s ->
                val on = s.id == script.id
                val color = if (on) Color.White else MaterialTheme.colorScheme.onSurface
                Column(
                    Modifier.size(width = 136.dp, height = 168.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (on) Case else MaterialTheme.colorScheme.surface)
                        .clickable { scriptId = s.id }.padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("📁", fontSize = 30.sp)
                    Text(s.name, color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("${s.roles.size}人", color = color, fontSize = 14.sp)
                }
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).padding(3.dp)) {
            listOf(false to "随机角色", true to "自选角色").forEach { (value, label) ->
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (free == value) Case else Color.Transparent)
                        .clickable { free = value }.padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = if (free == value) Color.White else MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
                }
            }
        }
        LazyColumn(Modifier.weight(1f).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(candidates, key = { it.first.id }) { (c, label) ->
                PlayerRow(c.avatarPath, label, c.id in picked) {
                    picked = if (c.id in picked) picked - c.id else picked + c.id
                }
            }
        }
        CaseButton("开始游戏 ${candidates.count { it.first.id in picked }}/${script.roles.size - 1}", Modifier.fillMaxWidth()) {
            val chosen = candidates.map { it.first }.filter { it.id in picked }
            if (chosen.size != script.roles.size - 1) {
                vm.message = "此剧本需要您邀请 ${script.roles.size - 1} 位AI或NPC玩家！"
            } else if (script.roles.none { it.isKiller }) {
                vm.message = "这个剧本还没有设置凶手"
            } else {
                vm.start(script, chosen, free)
            }
        }
    }
}

@Composable
internal fun CaseButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp)).background(if (enabled) Case else Case.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
