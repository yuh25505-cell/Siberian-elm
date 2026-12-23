package com.baiyu.phone.ui.music

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.music.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

private val http = OkHttpClient()
private val timeTag = Regex("""\[(\d{2}):(\d{2})[.:](\d{2,3})]""")

private fun getJson(url: String): JSONObject? = runCatching {
    http.newCall(Request.Builder().url(url).build()).execute().use { JSONObject(it.body!!.string()) }
}.getOrNull()

private fun fetch(t: Track): List<Pair<Double, String>> {
    val word = URLEncoder.encode("${t.name} ${t.artist}", "UTF-8")
    for (source in listOf("netease", "tencent")) {
        val base = "https://api.vkeys.cn/v2/music/$source"
        val id = getJson("$base?word=$word")?.optJSONArray("data")?.optJSONObject(0)?.optString("id") ?: continue
        val data = getJson("$base/lyric?id=$id")?.optJSONObject("data") ?: continue
        val lines = data.optString("lrc").ifBlank { data.optString("lyric") }.lines().flatMap { line ->
            val text = line.replace(timeTag, "").trim()
            if (text.isEmpty()) emptyList() else timeTag.findAll(line).map { m ->
                val (min, sec, ms) = m.destructured
                (min.toInt() * 60 + sec.toInt() + ms.padEnd(3, '0').toInt() / 1000.0) to text
            }.toList()
        }.sortedBy { it.first }
        if (lines.isNotEmpty()) return lines
    }
    return emptyList()
}

/** 当前这句和下一句歌词。本地歌曲不联网找歌词。 */
@Composable
internal fun LyricLine(track: Track) {
    if (track.local) return
    var lines by remember(track.id) { mutableStateOf(emptyList<Pair<Double, String>>()) }
    var index by remember(track.id) { mutableStateOf(-1) }
    LaunchedEffect(track.id) {
        lines = withContext(Dispatchers.IO) { fetch(track) }
        while (lines.isNotEmpty()) {
            val now = ListenSession.position()
            index = lines.indexOfLast { it.first <= now }
            delay(300)
        }
    }
    if (lines.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            lines.getOrNull(index)?.second ?: "♪",
            color = MaterialTheme.colorScheme.primary,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
        )
        Text(
            lines.getOrNull(index + 1)?.second.orEmpty(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
    }
}
