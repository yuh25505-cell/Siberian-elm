package com.baiyu.phone.ui.lovers

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.lovers.LoversStore
import com.baiyu.phone.data.lovers.Share
import com.baiyu.phone.data.music.MusicStore
import com.baiyu.phone.data.music.Track
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.music.ListenSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

private fun icon(kind: String) = when (kind) {
    "movie" -> "🎬"
    "book" -> "📖"
    "game" -> "🎮"
    else -> "🎵"
}

private val http = OkHttpClient()

private fun getJson(url: String): JSONObject? = runCatching {
    http.newCall(Request.Builder().url(url).build()).execute().use { JSONObject(it.body!!.string()) }
}.getOrNull()

/** 和网页版一样：先搜网易云，搜不到再搜QQ音乐。返回 歌名、歌手、播放链接。 */
private fun findSong(title: String, artist: String): Triple<String, String, String>? {
    val name = title.filterNot { it.isWhitespace() }
    val singer = artist.filterNot { it.isWhitespace() }
    val tries = listOf("netease" to "$name $singer".trim(), "tencent" to name)
    for ((source, word) in tries) {
        val base = "https://api.vkeys.cn/v2/music/$source"
        val hit = getJson("$base?word=${URLEncoder.encode(word, "UTF-8")}")
            ?.optJSONArray("data")?.optJSONObject(0) ?: continue
        val url = getJson("$base?id=${hit.optString("id")}")?.optJSONObject("data")?.optString("url").orEmpty()
        if (url.startsWith("http")) {
            return Triple(hit.optString("song"), hit.optString("singer"), url.replaceFirst("http://", "https://"))
        }
    }
    return null
}

/** 对方分享的东西：两列卡片墙，点开看详情（歌曲可以播放），长按删除。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShareWall(shares: List<Share>, onDelete: (Share) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var viewing by remember { mutableStateOf<Share?>(null) }
    var listening by remember { mutableStateOf<Track?>(null) }
    var searching by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun listen(s: Share) {
        val chatId = LoversStore.get(context).spaces.value.entries
            .firstOrNull { e -> e.value.shares.any { it.id == s.id } }?.key ?: return
        val music = MusicStore.get(context)
        searching = true
        scope.launch {
            var track = music.value.value.tracks.firstOrNull { it.name == s.title }
            if (track == null) {
                val found = withContext(Dispatchers.IO) { findSong(s.title, s.summary) }
                if (found != null) {
                    music.addUrl(found.first, found.second, found.third)
                    track = music.value.value.tracks.lastOrNull()
                }
            }
            searching = false
            val ready = track
            if (ready == null) {
                failed = true
            } else {
                ListenSession.open(music, chatId)
                ListenSession.play(ready)
                listening = ready
            }
        }
    }

    if (shares.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
            Text("还没有分享", color = colors.onSurfaceVariant)
        }
    } else LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 40.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(shares, key = { it.id }) { s ->
            Column(
                Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(22.dp)).background(colors.surface)
                    .combinedClickable(onClick = { viewing = s }, onLongClick = { onDelete(s) }).padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(icon(s.kind), fontSize = 34.sp)
                Column {
                    Text(s.title, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (s.kind == "song" && s.summary.isNotBlank()) {
                        Text(s.summary, fontSize = 12.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    viewing?.let { s ->
        val close = AppleAction("关闭", AppleAction.Style.Bold) { viewing = null }
        AppleDialog(
            title = "${icon(s.kind)} ${s.title}",
            message = listOf(s.summary, s.thoughts).filter { it.isNotBlank() }.joinToString("\n\n").ifBlank { null },
            onDismiss = { viewing = null },
            actions = if (s.kind == "song") listOf(close, AppleAction("播放") { viewing = null; listen(s) }) else listOf(close)
        )
    }
    listening?.let { t ->
        AppleDialog(
            title = "🎵 ${t.name}",
            message = if (ListenSession.failed) "播放失败" else t.artist,
            onDismiss = { listening = null },
            actions = listOf(
                AppleAction(if (ListenSession.playing) "暂停" else "继续") { ListenSession.toggle() },
                AppleAction("停止", AppleAction.Style.Destructive) { ListenSession.end(); listening = null },
                AppleAction("收起", AppleAction.Style.Bold) { listening = null }
            )
        )
    }
    if (searching) AppleProgressDialog("正在找歌…")
    if (failed) AppleDialog(
        title = "没找到能播放的版本",
        onDismiss = { failed = false },
        actions = listOf(AppleAction("好", AppleAction.Style.Bold) { failed = false })
    )
}
