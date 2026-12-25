package com.baiyu.phone.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.domain.game.wolfConfigs
import com.baiyu.phone.ui.components.Avatar

internal val Moon = Color(0xFF5856D6)

@Composable
internal fun WerewolfSetup(vm: WerewolfViewModel) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val players = gamePlayers(all)
    var total by rememberSaveable { mutableStateOf(6) }
    var picked by rememberSaveable { mutableStateOf(listOf<String>()) }

    BackHandler { vm.quit() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        Text("狼人杀", color = MaterialTheme.colorScheme.onBackground, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            wolfConfigs.forEach { (n, roles) ->
                val on = n == total
                val color = if (on) Color.White else MaterialTheme.colorScheme.onSurface
                Column(
                    Modifier.weight(1f).height(112.dp).clip(RoundedCornerShape(20.dp))
                        .background(if (on) Moon else MaterialTheme.colorScheme.surface)
                        .clickable { total = n }.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("${n}人", color = color, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    roles.entries.chunked(3).forEach { row ->
                        Text(row.joinToString(" ") { "${it.key.icon}${it.value}" }, color = color, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(players, key = { it.first.id }) { (c, label) ->
                val on = c.id in picked
                Column(
                    Modifier.clickable { picked = if (on) picked - c.id else if (picked.size < total - 1) picked + c.id else picked },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.border(3.dp, if (on) Moon else Color.Transparent, CircleShape).padding(5.dp)) {
                        Avatar(c.avatarPath, c.name, 56.dp)
                    }
                    Text(label, color = if (on) Moon else MaterialTheme.colorScheme.onBackground, fontSize = 12.sp, maxLines = 2, textAlign = TextAlign.Center)
                }
            }
        }
        Box(
            Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(Moon)
                .clickable { vm.start(total, players.map { it.first }.filter { it.id in picked }) }.padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "开始游戏 ${players.count { it.first.id in picked }}/${total - 1}",
                color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
