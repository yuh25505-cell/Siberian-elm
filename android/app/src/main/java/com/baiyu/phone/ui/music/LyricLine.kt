package com.baiyu.phone.ui.music

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.music.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

private val http = OkHttpClient()
private val timeTag = Regex("""\[(\d{2}):(\d{2})[.:](\d{2,3})]""")
private val cache = ConcurrentHashMap<String, List<Pair<Double, String>>>()
private val io = CoroutineScope(Dispatchers.IO)

private fun getJson(url: String): JSONObject? = runCatching {
    http.newCall(Request.Builder().url(url).build()).execute().use { JSONObject(it.body!!.string()) }
}.getOrNull()

private fun parse(lrc: String): List<Pair<Double, String>> = lrc.lines().flatMap { line ->
    val text = line.replace(timeTag, "").trim()
    if (text.isEmpty()) emptyList() else timeTag.findAll(line).map { m ->
        val (min, sec, ms) = m.destructured
        (min.toInt() * 60 + sec.toInt() + ms.padEnd(3, '0').toInt() / 1000.0) to text
    }.toList()
}

private fun fetch(t: Track): List<Pair<Double, String>> {
    val word = URLEncoder.encode("${t.name} ${t.artist}", "UTF-8")
    for (source in listOf("netease", "tencent")) {
        val base = "https://api.vkeys.cn/v2/music/$source"
        val id = getJson("$base?word=$word")?.optJSONArray("data")?.optJSONObject(0)?.optString("id") ?: continue
        val data = getJson("$base/lyric?id=$id")?.optJSONObject("data") ?: continue
        val lrc = data.optString("lrc").ifBlank { data.optString("lyric") }
        val trans = data.optString("trans").ifBlank { data.optString("tlyric") }
        // 同一时间的原文排在翻译前面
        val lines = (parse(lrc) + parse(trans)).sortedBy { it.first }
        if (lines.isNotEmpty()) return lines
    }
    return emptyList()
}

internal fun load(t: Track): List<Pair<Double, String>> = when {
    // 手动导入的歌词优先；本地歌曲不联网找
    t.lrc.isNotBlank() -> parse(t.lrc).sortedBy { it.first }
    t.local -> emptyList()
    else -> cache[t.id] ?: fetch(t).also { if (it.isNotEmpty()) cache[t.id] = it }
}

/** 给角色看的当前歌词和后两句。还没抓到时先在后台抓，下一次回复就能带上。 */
internal fun lyricContext(t: Track): String {
    val lines = if (t.lrc.isNotBlank() || t.local) load(t).ifEmpty { return "" } else cache[t.id]
    if (lines == null) {
        io.launch { load(t) }
        return ""
    }
    val now = ListenSession.position()
    val time = lines.lastOrNull { it.first <= now }?.first ?: return ""
    val current = lines.filter { it.first == time }.joinToString(" / ") { it.second }
    val next = lines.filter { it.first > time }.take(2)
    return "- **当前歌词**: \"$current\"\n" +
        if (next.isEmpty()) "" else "- **即将演唱**: ${next.joinToString(" / ") { "\"${it.second}\"" }}\n"
}

/** 滚动歌词，当前句高亮。本地歌曲只显示手动导入的歌词。 */
@Composable
internal fun LyricLine(track: Track) {
    if (track.local && track.lrc.isBlank()) return
    var lines by remember(track.id, track.lrc) { mutableStateOf(emptyList<Pair<Double, String>>()) }
    var index by remember(track.id, track.lrc) { mutableStateOf(-1) }
    val list = rememberLazyListState()
    LaunchedEffect(track.id, track.lrc) {
        list.scrollToItem(0)
        lines = withContext(Dispatchers.IO) { load(track) }
        while (lines.isNotEmpty()) {
            val now = ListenSession.position()
            index = lines.indexOfLast { it.first <= now }
            delay(300)
        }
    }
    LaunchedEffect(index) {
        if (index >= 0) list.animateScrollToItem((index - 2).coerceAtLeast(0))
    }
    if (lines.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val time = lines.getOrNull(index)?.first
    LazyColumn(
        Modifier.fillMaxWidth().padding(top = 14.dp).height(150.dp),
        state = list,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        itemsIndexed(lines) { _, line ->
            val now = line.first == time
            Text(
                line.second,
                color = if (now) colors.primary else colors.onSurfaceVariant,
                fontSize = if (now) 16.sp else 14.sp,
                fontWeight = if (now) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
    }
}
