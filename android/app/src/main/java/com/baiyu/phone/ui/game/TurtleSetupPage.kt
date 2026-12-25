package com.baiyu.phone.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.components.Avatar

internal val Sea = Color(0xFF0A9396)

@Composable
internal fun TurtleSetupPage(vm: TurtleViewModel) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val players = gamePlayers(all)
    var picked by rememberSaveable { mutableStateOf(listOf<String>()) }
    var choice by rememberSaveable { mutableStateOf(TurtleProvider.RANDOM) }
    var type by rememberSaveable { mutableStateOf("") }
    var riddle by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }

    BackHandler { vm.quit() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().imePadding()) {
        Text(
            "海龟汤",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).padding(3.dp),
            ) {
                TurtleProvider.entries.forEach { p ->
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                            .background(if (p == choice) Sea else Color.Transparent)
                            .clickable { choice = p }.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(p.label, color = if (p == choice) Color.White else MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
                    }
                }
            }
            if (choice != TurtleProvider.AI) {
                TurtleField(riddle, "谜面", 2) { riddle = it }
                TurtleField(answer, "谜底", 3) { answer = it }
            }
            if (choice != TurtleProvider.ME) TurtleField(type, "题目类型", 1) { type = it }
            if (players.isEmpty()) {
                Text("还没有可以一起玩的好友哦~", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
            }
            players.forEach { (c, label) ->
                PlayerRow(c.avatarPath, label, c.id in picked) {
                    picked = if (c.id in picked) picked - c.id else picked + c.id
                }
            }
        }
        TurtleButton("开始游戏", Modifier.navigationBarsPadding().padding(16.dp).fillMaxWidth()) {
            vm.start(players.map { it.first }.filter { it.id in picked }, choice, type, riddle, answer)
        }
    }
}

@Composable
internal fun PlayerRow(avatar: String, name: String, checked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(avatar, name, 42.dp)
        Text(name, color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, modifier = Modifier.weight(1f).padding(start = 12.dp))
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .background(if (checked) Sea else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Text("✓", color = Color.White, fontSize = 14.sp)
        }
    }
}

@Composable
internal fun TurtleField(value: String, hint: String, minLines: Int, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
        if (value.isEmpty()) Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            minLines = minLines,
            maxLines = 6,
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
            cursorBrush = SolidColor(Sea),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun TurtleButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(if (enabled) Sea else Sea.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}
