package com.baiyu.phone.ui.music

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import com.baiyu.phone.ui.components.FramedAvatar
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

    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Track?>(null) }
    var askLyrics by remember { mutableStateOf<String?>(null) }
    var lyricsFor by remember { mutableStateOf<String?>(null) }

    val current = state.tracks.firstOrNull { it.id == ListenSession.currentId }
    val seconds = (state.seconds[cid] ?: 0L) + ListenSession.pending

    val spin = remember { Animatable(0f) }
    LaunchedEffect(ListenSession.playing) {
        while (ListenSession.playing) spin.animateTo(spin.value + 360f, tween(12000, easing = LinearEasing))
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            LazyColumn(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            ) {
                item {
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            "返回",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 17.sp,
                            modifier = Modifier.clickable(onClick = onClose).padding(vertical = 8.dp),
                        )
                        Spacer(Modifier.weight(1f))
                        LyricsFloatSwitch()
                        Spacer(Modifier.width(20.dp))
                        Text(
                            "结束",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 17.sp,
                            modifier = Modifier.clickable {
                                ListenSession.end()
                                onClose()
                            }.padding(vertical = 8.dp),
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                        FramedAvatar(
                            ch?.avatarPath.orEmpty(), ch?.name.orEmpty(), 52.dp,
                            looks.picks[LookStore.aiFrame(cid)].orEmpty(), Modifier,
                        )
                        FramedAvatar(
                            looks.picks[LookStore.myAvatar(cid)].orEmpty(), ch?.myName?.ifBlank { "我" } ?: "我", 52.dp,
                            looks.picks[LookStore.myFrame(cid)].orEmpty(), Modifier,
                        )
                    }
                    Text(
                        "已经一起听了${String.format(Locale.getDefault(), "%.1f", seconds / 3600.0)}小时",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                item {
                    Box(
                        Modifier.padding(top = 24.dp).size(220.dp).rotate(spin.value).clip(CircleShape)
                            .background(Brush.sweepGradient(listOf(Color(0xFFFF375F), Color(0xFFBF5AF2), Color(0xFF0A84FF), Color(0xFFFF375F)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(76.dp).clip(CircleShape).background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("♪", fontSize = 34.sp, color = MaterialTheme.colorScheme.onBackground)
                        }
                        current?.let { CoverArt(it) }
                    }
                    Text(
                        current?.name ?: "请添加歌曲",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 18.dp),
                    )
                    Text(current?.artist ?: "…", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                    if (ListenSession.failed) Text("播放失败", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    current?.let { LyricLine(it) }
                }
                item {
                    Row(
                        Modifier.padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            modeName(state.mode),
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 15.sp,
                            modifier = Modifier.clip(RoundedCornerShape(50))
                                .clickable { store.setMode(nextMode(state.mode)) }.padding(8.dp),
                        )
                        ControlButton("⏮\uFE0E", 30) { ListenSession.skip(-1) }
                        ControlButton(if (ListenSession.playing) "⏸\uFE0E" else "▶\uFE0E", 44) { ListenSession.toggle() }
                        ControlButton("⏭\uFE0E", 30) { ListenSession.skip(1) }
                    }
                    Text(
                        "添加歌曲",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surface)
                            .clickable { adding = true }.padding(horizontal = 22.dp, vertical = 10.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                }
                items(state.tracks, key = { it.id }) { t ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { ListenSession.play(t) }.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val color = if (t.id == ListenSession.currentId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        Column(Modifier.weight(1f)) {
                            Text(t.name, color = color, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
                        }
                        Text(
                            "歌词",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 14.sp,
                            modifier = Modifier.clickable { lyricsFor = t.id }.padding(start = 10.dp),
                        )
                        Text(
                            "删除",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 14.sp,
                            modifier = Modifier.clickable { deleting = t }.padding(start = 10.dp),
                        )
                    }
                }
            }
        }
    }

    AddSongFlow(adding, onAdded = { askLyrics = it }) { adding = false }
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
    deleting?.let { t ->
        AppleDialog(
            title = "删除“${t.name}”",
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
}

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
private fun ControlButton(symbol: String, size: Int, onClick: () -> Unit) {
    Text(
        symbol,
        color = MaterialTheme.colorScheme.onBackground,
        fontSize = size.sp,
        modifier = Modifier.clip(CircleShape).clickable(onClick = onClick).padding(8.dp),
    )
}
