package com.baiyu.phone.ui.kk

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.kk.KkComputer
import com.baiyu.phone.data.kk.KkHouse
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

private val Screen = Brush.verticalGradient(listOf(Color(0xFF3A4A6B), Color(0xFF1F2A40)))

/** 角色的电脑：一台显示器，桌面上是图标，点开是一个窗口。 */
@Composable
internal fun KkComputerPage(vm: KkViewModel, house: KkHouse) {
    val pc = house.computer
    var secretAsk by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Int?>(null) }

    Column(Modifier.fillMaxSize()) {
        KkHeader("${vm.who?.name.orEmpty()}的电脑", onBack = {
            if (vm.window.isEmpty()) vm.page = "area" else vm.window = ""
        }) {
            if (vm.window == "steam") KkPill("添加") { vm.moreGames() }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(18.dp)).background(Color(0xFF111114)).padding(8.dp),
        ) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(Screen)) {
                when {
                    pc == null -> Text("找不到电脑数据", color = Color.White, modifier = Modifier.align(Alignment.Center))
                    vm.window.isEmpty() -> Desktop(pc, open = { vm.window = it }, secret = { secretAsk = true })
                    else -> Window(vm, pc, onDelete = { deleting = it })
                }
            }
        }
        Box(Modifier.align(Alignment.CenterHorizontally).width(70.dp).height(22.dp).background(Color(0xFF8E8E93)))
        Box(
            Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp).width(150.dp).height(8.dp)
                .clip(RoundedCornerShape(4.dp)).background(Color(0xFF8E8E93)),
        )
    }

    val secret = pc?.secret
    if (secretAsk && secret != null) {
        AppleDialog(
            title = "打开加密文件夹“${secret.fileName}”？",
            actions = listOf(
                AppleAction("取消") { secretAsk = false },
                AppleAction("访问", AppleAction.Style.Bold) {
                    secretAsk = false
                    vm.find = KkFind(secret.fileName, secret.content, "电脑", "加密文件夹 - ${secret.fileName}")
                },
            ),
            onDismiss = { secretAsk = false },
        )
    }
    deleting?.let { i ->
        AppleDialog(
            title = "删除这条游戏记录？",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    vm.deleteGame(i)
                    deleting = null
                },
            ),
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun Desktop(pc: KkComputer, open: (String) -> Unit, secret: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Icon("🌐", "浏览器", Modifier.weight(1f)) { open("browser") }
            Icon("🎞️", "电影", Modifier.weight(1f)) { open("movies") }
            Icon("📁", "私人文件", Modifier.weight(1f)) { open("files") }
        }
        Row(Modifier.fillMaxWidth()) {
            Icon("🔒", pc.secret?.fileName ?: "加密文件夹", Modifier.weight(1f)) { secret() }
            Icon("🎮", "Steam", Modifier.weight(1f)) { open("steam") }
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Icon(emoji: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable { onClick() }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 40.sp)
        Text(label, color = Color.White, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** 一行：主文字、右边可选的小字（游戏时长），点一下看内容。 */
private data class Line(val title: String, val tail: String, val find: KkFind)

private fun lines(window: String, pc: KkComputer): List<Line> {
    fun short(s: String) = if (s.length > 10) s.take(10) + "..." else s
    fun plain(s: String, from: String) = Line(s, "", KkFind("分享：${short(s)}", s, "电脑", "$from - ${short(s)}"))
    return when (window) {
        "browser" -> pc.browser.map { plain(it, "浏览器") }
        "movies" -> pc.movies.map { plain(it, "D盘") }
        "files" -> pc.files.map {
            val body = it.content.ifBlank { "（文件内容为空）" }
            Line(it.fileName, "", KkFind(it.fileName, body, "电脑", "电脑私人文件 - ${it.fileName}"))
        }
        else -> pc.games.map {
            Line(it.name, it.playtime, KkFind("分享：${it.name}", "游玩时长: ${it.playtime}", "电脑", "Steam游戏库 - ${it.name}"))
        }
    }
}

@Composable
private fun Window(vm: KkViewModel, pc: KkComputer, onDelete: (Int) -> Unit) {
    val title = when (vm.window) {
        "browser" -> "浏览器历史"
        "movies" -> "D盘电影"
        "files" -> "私人文件"
        else -> "Steam"
    }
    val steam = vm.window == "steam"
    val all = lines(vm.window, pc).mapIndexed { i, l -> i to l }
    // 游戏按时长从多到少排；删除时用原来的位置
    val shown = if (!steam) all else all.sortedByDescending { (_, l) ->
        Regex("\\d+(\\.\\d+)?").find(l.tail.replace(",", ""))?.value?.toDoubleOrNull() ?: 0.0
    }
    Column(Modifier.fillMaxSize().padding(10.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface)) {
        Text(
            title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(10.dp),
        )
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("空空如也", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn {
                itemsIndexed(shown) { _, (index, line) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.find = line.find }.padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(line.title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        if (line.tail.isNotBlank()) {
                            Text(line.tail, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        }
                        if (steam) {
                            Text("✕", color = MaterialTheme.colorScheme.error, fontSize = 15.sp, modifier = Modifier.clickable { onDelete(index) }.padding(start = 14.dp))
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}
