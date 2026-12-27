package com.baiyu.phone.ui.music

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.data.music.MusicStore
import com.baiyu.phone.data.music.Track
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.FramedAvatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale

/** 聊天里的“一起听”页面。 */
@Composable
internal fun ListenPage(onClose: () -> Unit) {
    ListenFor(remember { AppState.openChatId.orEmpty() }, onClose)
}

/** 和指定角色一起听。返回后音乐继续放，结束才停。 */
@Composable
internal fun ListenFor(cid: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { MusicStore.get(app) }
    val scope = rememberCoroutineScope()

    // 正在和别人听歌时，先问一下要不要换人
    var allowed by remember(cid) { mutableStateOf(ListenSession.chatId == null || ListenSession.chatId == cid) }
    if (!allowed) {
        SwitchListener(ListenSession.chatId.orEmpty(), cid, onClose) { allowed = true }
        return
    }
    remember(cid) { ListenSession.open(store, cid) }

    val state by store.value.collectAsState()
    val looks by LookStore.get(app).value.collectAsState()
    val flow = remember { app.db.characterDao().observe(cid) }
    val ch by flow.collectAsState(initial = null)

    var showList by remember { mutableStateOf(false) }
    var addMode by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<Track?>(null) }
    var askLyrics by remember { mutableStateOf<String?>(null) }
    var lyricsFor by remember { mutableStateOf<String?>(null) }
    var coverFor by remember { mutableStateOf<String?>(null) }
    var coverUrlFor by remember { mutableStateOf<String?>(null) }
    var coverPicking by remember { mutableStateOf("") }
    var expired by remember { mutableStateOf<List<Track>?>(null) }
    var notice by remember { mutableStateOf<Pair<String, String>?>(null) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val id = coverPicking
        if (uri != null && id.isNotEmpty()) scope.launch {
            val ok = withContext(Dispatchers.IO) { store.setCoverFile(id, uri) }
            notice = "提示" to if (ok) "歌曲封面已更新！" else "这张图片读不出来。"
        }
    }

    val current = state.tracks.firstOrNull { it.id == ListenSession.currentId }
    val seconds = (state.seconds[cid] ?: 0L) + ListenSession.pending

    val spin = remember { Animatable(0f) }
    LaunchedEffect(ListenSession.playing) {
        while (ListenSession.playing) spin.animateTo(spin.value + 360f, tween(12000, easing = LinearEasing))
    }
    var position by remember { mutableStateOf(0.0) }
    var duration by remember { mutableStateOf(0.0) }
    LaunchedEffect(Unit) {
        while (true) {
            position = ListenSession.position()
            duration = ListenSession.duration()
            delay(500)
        }
    }

    fun cleanUp() {
        val online = state.tracks.filter { !it.local }
        if (online.isEmpty()) {
            notice = "提示" to "播放列表中没有需要检查的在线歌曲。"
            return
        }
        notice = "请稍候..." to "正在检查播放列表中所有在线歌曲的有效性..."
        scope.launch {
            val bad = withContext(Dispatchers.IO) { online.filter { isDead(it.url) } }
            if (bad.isEmpty()) {
                notice = "检查完成" to "播放列表中的所有在线歌曲当前均有效。"
            } else {
                notice = null
                expired = bad
            }
        }
    }

    val colors = MaterialTheme.colorScheme

    Dialog(
        onDismissRequest = { if (showList) showList = false else onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 40.dp)
                    .fillMaxWidth(0.8f)
                    .heightIn(min = 420.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(colors.surface.copy(alpha = 0.96f))
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 15.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TopSymbol("‹", 28, onClose)
                    TopSymbol("×", 24) {
                        ListenSession.end()
                        onClose()
                    }
                    Spacer(Modifier.weight(1f))
                    TopSymbol("☰", 22) { showList = true }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FramedAvatar(
                        ch?.avatarPath.orEmpty(), ch?.name.orEmpty(), 52.dp,
                        looks.picks[LookStore.aiFrame(cid)].orEmpty(), Modifier,
                    )
                    HeartLine()
                    FramedAvatar(
                        looks.picks[LookStore.myAvatar(cid)].orEmpty(), ch?.myName?.ifBlank { "我" } ?: "我", 52.dp,
                        looks.picks[LookStore.myFrame(cid)].orEmpty(), Modifier,
                    )
                }
                Text(
                    "已经一起听了${String.format(Locale.getDefault(), "%.1f", seconds / 3600.0)}小时",
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
                )
                Box(
                    Modifier.size(192.dp).rotate(spin.value).clip(CircleShape)
                        .background(Brush.sweepGradient(listOf(Color(0xFFFF375F), Color(0xFFBF5AF2), Color(0xFF0A84FF), Color(0xFFFF375F)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(70.dp).clip(CircleShape).background(colors.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("♪", fontSize = 32.sp, color = colors.onSurface)
                    }
                    current?.let { CoverArt(it) }
                }
                Text(
                    current?.name ?: "请添加歌曲",
                    color = colors.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 15.dp, bottom = 4.dp),
                )
                Text(current?.artist ?: "...", color = colors.onSurfaceVariant, fontSize = 14.sp)
                if (ListenSession.failed) Text("播放失败", color = colors.error, fontSize = 13.sp)
                current?.let { LyricLine(it) }
                Row(
                    Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TimeText(position)
                    Box(
                        Modifier.weight(1f).padding(horizontal = 8.dp).height(18.dp)
                            .pointerInput(Unit) {
                                detectTapGestures { ListenSession.seek(it.x / size.width) }
                            },
                        contentAlignment = Alignment.CenterStart
                    ) {
                        val done = if (duration > 0) (position / duration).toFloat().coerceIn(0f, 1f) else 0f
                        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(colors.surfaceVariant))
                        Box(Modifier.fillMaxWidth(done).height(5.dp).clip(RoundedCornerShape(3.dp)).background(colors.onSurface))
                    }
                    TimeText(duration)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ControlButton("◀\uFE0E", 18, 44) { ListenSession.skip(-1) }
                    ControlButton(
                        if (ListenSession.playing) "⏸\uFE0E" else "▶\uFE0E", 24, 60,
                        colors.onSurface.copy(alpha = 0.06f)
                    ) { ListenSession.toggle() }
                    ControlButton("▶\uFE0E", 18, 44) { ListenSession.skip(1) }
                    ControlButton(modeName(state.mode), 14, 44) { store.setMode(nextMode(state.mode)) }
                }
                Row(Modifier.padding(top = 8.dp)) { LyricsFloatSwitch() }
            }

            if (showList) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(0.7f)
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                        .background(colors.background)
                        .pointerInput(Unit) {}
                        .navigationBarsPadding()
                ) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp)) {
                        ListButton("返回", Modifier.align(Alignment.CenterStart)) { showList = false }
                        Text(
                            "播放列表", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface,
                            modifier = Modifier.align(Alignment.Center)
                        )
                        Row(Modifier.align(Alignment.CenterEnd)) {
                            ListButton("🗑\uFE0E") { cleanUp() }
                            ListButton("本地") { addMode = "file" }
                            ListButton("URL") { addMode = "url" }
                            ListButton("搜索") { addMode = "search" }
                        }
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                    if (state.tracks.isEmpty()) {
                        Text(
                            "播放列表是空的~", color = colors.onSurfaceVariant, fontSize = 15.sp,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(20.dp)
                        )
                    } else {
                        LazyColumn(Modifier.fillMaxSize()) {
                            items(state.tracks, key = { it.id }) { t ->
                                val on = t.id == ListenSession.currentId
                                Row(
                                    Modifier.fillMaxWidth()
                                        .background(if (on) colors.primary.copy(alpha = 0.1f) else Color.Transparent)
                                        .clickable { ListenSession.play(t) }
                                        .padding(horizontal = 20.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            t.name, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        Text(t.artist, color = colors.onSurfaceVariant, fontSize = 12.sp, maxLines = 1)
                                    }
                                    ListButton("封面") { coverFor = t.id }
                                    ListButton("词") { lyricsFor = t.id }
                                    Text(
                                        "×", color = Color(0xFFFF3B30), fontSize = 22.sp,
                                        modifier = Modifier.clickable { deleting = t }.padding(horizontal = 8.dp),
                                    )
                                }
                                HorizontalDivider(color = colors.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    AddSongFlow(addMode != null, onAdded = { askLyrics = it }, start = addMode.orEmpty()) { addMode = null }
    LyricsImport(lyricsFor) { lyricsFor = null }
    askLyrics?.let { id ->
        AppleDialog(
            title = "导入歌词",
            actions = listOf(
                AppleAction("取消") { askLyrics = null },
                AppleAction("导入", AppleAction.Style.Bold) {
                    askLyrics = null
                    lyricsFor = id
                },
            ),
            onDismiss = { askLyrics = null },
        )
    }
    coverFor?.let { id ->
        AppleDialog(
            title = "选择封面来源",
            actions = listOf(
                AppleAction("使用网络URL") { coverFor = null; coverUrlFor = id },
                AppleAction("从本地上传") { coverFor = null; coverPicking = id; coverPicker.launch("image/*") },
                AppleAction("取消", AppleAction.Style.Bold) { coverFor = null },
            ),
            onDismiss = { coverFor = null },
        )
    }
    coverUrlFor?.let { id ->
        AppleInputDialog(
            title = "封面URL",
            initial = "",
            confirmText = "确定",
            onConfirm = {
                coverUrlFor = null
                if (it.trim().startsWith("http")) {
                    store.setCoverUrl(id, it.trim())
                    notice = "提示" to "歌曲封面已更新！"
                } else {
                    notice = "提示" to "请输入一个有效的图片URL！"
                }
            },
            onDismiss = { coverUrlFor = null },
        )
    }
    deleting?.let { t ->
        AppleDialog(
            title = "删除歌曲",
            message = "确定要从播放列表中删除《${t.name}》吗？",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    ListenSession.removed(t.id)
                    store.delete(t)
                    deleting = null
                },
            ),
            onDismiss = { deleting = null },
        )
    }
    expired?.let { list ->
        AppleDialog(
            title = "确认清理",
            message = "检测到 ${list.size} 首已失效的在线歌曲。确定要将它们从列表中移除吗？",
            actions = listOf(
                AppleAction("取消") { expired = null },
                AppleAction("移除", AppleAction.Style.Destructive) {
                    list.forEach {
                        ListenSession.removed(it.id)
                        store.delete(it)
                    }
                    expired = null
                },
            ),
            onDismiss = { expired = null },
        )
    }
    notice?.let { (title, text) ->
        AppleDialog(
            title = title,
            message = text,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null }),
            onDismiss = { notice = null },
        )
    }
}

private val probe = OkHttpClient()

/** 只有服务器明确回了“没有这个文件”或回的是网页，才算失效；断网、超时不算，免得误删。 */
private fun isDead(url: String): Boolean = runCatching {
    probe.newCall(Request.Builder().url(url).header("Range", "bytes=0-1").build()).execute().use {
        it.code in listOf(403, 404, 410) || (it.isSuccessful && it.header("Content-Type").orEmpty().startsWith("text/"))
    }
}.getOrDefault(false)

private fun modeName(mode: String) = when (mode) {
    "random" -> "随机"
    "single" -> "单曲"
    else -> "顺序"
}

private fun nextMode(mode: String) = when (mode) {
    "order" -> "random"
    "random" -> "single"
    else -> "order"
}

/** 切换听歌对象的确认弹窗。 */
@Composable
private fun SwitchListener(oldId: String, newId: String, onCancel: () -> Unit, onSwitch: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val oldFlow = remember(oldId) { app.db.characterDao().observe(oldId) }
    val newFlow = remember(newId) { app.db.characterDao().observe(newId) }
    val old by oldFlow.collectAsState(initial = null)
    val new by newFlow.collectAsState(initial = null)
    AppleDialog(
        title = "切换听歌对象",
        message = "您正和「${old?.name ?: "未知"}」听歌。要结束并开始和「${new?.name ?: "当前"}」的新会话吗？",
        actions = listOf(
            AppleAction("取消", onClick = onCancel),
            AppleAction("确定", AppleAction.Style.Destructive, onSwitch),
        ),
        onDismiss = onCancel,
    )
}

@Composable
private fun TopSymbol(symbol: String, size: Int, onClick: () -> Unit) {
    Text(
        symbol,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = size.sp,
        modifier = Modifier.clip(CircleShape).clickable(onClick = onClick).padding(horizontal = 8.dp),
    )
}

/** 两个头像中间的心跳线。 */
@Composable
private fun HeartLine() {
    val line = MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.width(80.dp).height(30.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val u = size.width / 80f
            val path = Path().apply {
                moveTo(5 * u, 15 * u)
                quadraticTo(20 * u, 0f, 30 * u, 15 * u)
                quadraticTo(40 * u, 30 * u, 55 * u, 15 * u)
                lineTo(75 * u, 15 * u)
            }
            drawPath(path, line, style = Stroke(width = 1.5f * u))
        }
        Text("♥", color = Color(0xFFFF375F), fontSize = 14.sp)
    }
}

@Composable
private fun TimeText(seconds: Double) {
    val s = seconds.toInt()
    Text(
        String.format(Locale.US, "%d:%02d", s / 60, s % 60),
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ListButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        text,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 15.sp,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun ControlButton(symbol: String, font: Int, box: Int, fill: Color = Color.Transparent, onClick: () -> Unit) {
    Box(
        Modifier.size(box.dp).clip(CircleShape).background(fill).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = MaterialTheme.colorScheme.onSurface, fontSize = font.sp, fontWeight = FontWeight.Bold)
    }
}
