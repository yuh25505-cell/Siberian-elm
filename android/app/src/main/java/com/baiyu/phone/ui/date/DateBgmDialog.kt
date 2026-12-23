package com.baiyu.phone.ui.date

import android.media.MediaPlayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.music.MusicStore
import com.baiyu.phone.data.music.Track
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleDialogFrame
import com.baiyu.phone.ui.music.AddSongFlow
import com.baiyu.phone.ui.music.ListenSession

/** 约会背景音乐播放器，单曲循环。离开约会页面要调用 stop。 */
internal class BgmPlayer {
    private var player: MediaPlayer? = null
    var currentId by mutableStateOf<String?>(null)
        private set
    var failed by mutableStateOf(false)

    fun play(id: String, source: String, volume: Float) {
        ListenSession.pause()
        stop()
        failed = false
        val p = MediaPlayer()
        try {
            p.setDataSource(source)
            p.isLooping = true
            p.setVolume(volume, volume)
            p.setOnPreparedListener { it.start() }
            p.setOnErrorListener { _, _, _ ->
                stop()
                failed = true
                true
            }
            p.prepareAsync()
            player = p
            currentId = id
        } catch (e: Exception) {
            p.release()
            failed = true
        }
    }

    fun setVolume(v: Float) {
        player?.setVolume(v, v)
    }

    fun stop() {
        player?.release()
        player = null
        currentId = null
    }
}

@Composable
internal fun DateBgmDialog(bgm: BgmPlayer, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember { MusicStore.get(context) }
    val state by store.value.collectAsState()

    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Track?>(null) }
    var empty by remember { mutableStateOf(false) }

    fun play(t: Track) = bgm.play(t.id, store.source(t), state.volume)

    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("随机播放") {
                if (state.tracks.isEmpty()) empty = true else play(state.tracks.random())
            },
            AppleAction("停止播放", AppleAction.Style.Destructive) { bgm.stop() },
            AppleAction("添加歌曲") { adding = true },
            AppleAction("完成", AppleAction.Style.Bold) { onDismiss() },
        ),
    ) {
        Text("背景音乐", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Column(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
            if (state.tracks.isEmpty()) {
                Text("曲库是空的", fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 16.dp))
            }
            state.tracks.forEach { t ->
                Row(
                    Modifier.fillMaxWidth().clickable { play(t) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val color = if (bgm.currentId == t.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    Column(Modifier.weight(1f)) {
                        Text(t.name, color = color, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(t.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1)
                    }
                    Text(
                        "删除",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp,
                        modifier = Modifier.clickable { deleting = t }.padding(start = 10.dp),
                    )
                }
            }
        }
        if (bgm.failed) Text("播放失败", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        Text("音量 ${(state.volume * 100).toInt()}%", fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        Slider(
            value = state.volume,
            onValueChange = {
                store.setVolume(it)
                bgm.setVolume(it)
            },
        )
    }

    AddSongFlow(adding) { adding = false }
    deleting?.let { t ->
        AppleDialog(
            title = "删除“${t.name}”",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    if (bgm.currentId == t.id) bgm.stop()
                    ListenSession.removed(t.id)
                    store.delete(t)
                    deleting = null
                },
            ),
            onDismiss = { deleting = null },
        )
    }
    if (empty) {
        AppleDialog(
            title = "“一起听”曲库是空的，无法随机播放。",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { empty = false }),
            onDismiss = { empty = false },
        )
    }
}
