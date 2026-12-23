package com.baiyu.phone.ui.music

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.baiyu.phone.data.music.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

private val http = OkHttpClient()

private fun findCover(t: Track): String? {
    val word = URLEncoder.encode("${t.name} ${t.artist}", "UTF-8")
    for (source in listOf("netease", "tencent")) {
        val cover = runCatching {
            val request = Request.Builder().url("https://api.vkeys.cn/v2/music/$source?word=$word").build()
            http.newCall(request).execute().use {
                JSONObject(it.body!!.string()).getJSONArray("data").getJSONObject(0).optString("cover")
            }
        }.getOrNull()
        if (cover != null && cover.startsWith("http")) return cover.replaceFirst("http://", "https://")
    }
    return null
}

/** 唱片上的封面。本地歌曲和找不到封面时不显示，露出原来的彩色唱片。 */
@Composable
internal fun CoverArt(track: Track) {
    if (track.local) return
    var url by remember(track.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(track.id) { url = withContext(Dispatchers.IO) { findCover(track) } }
    url?.let {
        AsyncImage(model = it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}
