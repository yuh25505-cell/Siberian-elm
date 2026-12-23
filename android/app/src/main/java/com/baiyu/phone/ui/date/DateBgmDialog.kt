package com.baiyu.phone.ui.date

import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.baiyu.phone.ui.components.AppleInputDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 约会背景音乐播放器，单曲循环。离开约会页面要调用 stop。 */
internal class BgmPlayer {
    private var player: MediaPlayer? = null
    var currentId by mutableStateOf<String?>(null)
        private set
    var failed by mutableStateOf(false)

    fun play(id: String, source: String, volume: Float) {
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
    val scope = rememberCoroutineScope()

    var choosing by remember { mutableStateOf(false) }
    var askUrl by remember { mutableStateOf(false) }
    var url by remember { mutableStateOf<String?>(null) }
    var file by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var name by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<Track?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            fileName = context.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
                .orEmpty().substringBeforeLast('.')
            file = uri
        }
    }

    fun play(t: Track) = bgm.play(t.id, store.source(t), state.volume)

    fun reset() {
        url = null
        file = null
        name = null
    }

    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("随机播放") {
                if (state.tracks.isEmpty()) notice = "“一起听”曲库是空的，无法随机播放。" else play(state.tracks.random())
            },
            AppleAction("停止播放", AppleAction.Style.Destructive) { bgm.stop() },
            AppleAction("添加歌曲") { choosing = true },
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

    if (choosing) {
        AppleDialog(
            title = "添加歌曲",
            actions = listOf(
                AppleAction("网络链接") {
                    choosing = false
                    askUrl = true
                },
                AppleAction("本地文件") {
                    choosing = false
                    picker.launch("audio/*")
                },
                AppleAction("取消") { choosing = false },
            ),
            onDismiss = { choosing = false },
        )
    }
    if (askUrl) {
        AppleInputDialog(
            title = "歌曲链接",
            initial = "",
            confirmText = "下一步",
            onConfirm = {
                askUrl = false
                if (it.trim().startsWith("http")) url = it.trim() else notice = "请输入有效的链接"
            },
            onDismiss = { askUrl = false },
        )
    }
    if ((url != null || file != null) && name == null) {
        AppleInputDialog(
            title = "歌名",
            initial = fileName,
            confirmText = "下一步",
            onConfirm = { name = it.trim().ifBlank { "未命名" } },
            onDismiss = { reset() },
        )
    }
    name?.let { songName ->
        AppleInputDialog(
            title = "歌手",
            initial = "",
            confirmText = "添加",
            onConfirm = {
                val artist = it.trim().ifBlank { "未知歌手" }
                val link = url
                val local = file
                reset()
                fileName = ""
                if (link != null) {
                    store.addUrl(songName, artist, link)
                } else if (local != null) {
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { store.addFile(local, songName, artist) }
                        if (!ok) notice = "添加失败，单首歌曲不能超过 20MB"
                    }
                }
            },
            onDismiss = { reset() },
        )
    }
    deleting?.let { t ->
        AppleDialog(
            title = "删除“${t.name}”",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    if (bgm.currentId == t.id) bgm.stop()
                    store.delete(t)
                    deleting = null
                },
            ),
            onDismiss = { deleting = null },
        )
    }
    notice?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null }),
            onDismiss = { notice = null },
        )
    }
}
