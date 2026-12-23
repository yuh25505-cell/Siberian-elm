package com.baiyu.phone.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.data.music.MusicStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

private data class Found(val source: String, val id: String, val name: String, val artist: String)

private val http = OkHttpClient()

private fun getJson(url: String): JSONObject? = runCatching {
    http.newCall(Request.Builder().url(url).build()).execute().use { JSONObject(it.body!!.string()) }
}.getOrNull()

private fun base(source: String) = "https://api.vkeys.cn/v2/music/$source"

/** 和网页版一样：网易云取前 15 首，QQ音乐取前 5 首。 */
private fun search(word: String): List<Found> = listOf("netease" to 15, "tencent" to 5).flatMap { (source, max) ->
    val data = getJson("${base(source)}?word=${URLEncoder.encode(word, "UTF-8")}")?.optJSONArray("data")
    (0 until minOf(data?.length() ?: 0, max)).mapNotNull { data?.optJSONObject(it) }.map {
        Found(source, it.optString("id"), it.optString("song"), it.optString("singer"))
    }
}

/** 搜索结果页，点一首就加进曲库。 */
@Composable
internal fun SongResults(word: String, store: MusicStore, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var results by remember { mutableStateOf<List<Found>?>(null) }
    var adding by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(word) { results = withContext(Dispatchers.IO) { search(word) } }

    fun pick(f: Found) {
        adding = true
        scope.launch {
            val url = withContext(Dispatchers.IO) {
                getJson("${base(f.source)}?id=${f.id}")?.optJSONObject("data")?.optString("url").orEmpty()
            }
            adding = false
            if (url.startsWith("http")) {
                store.addUrl(f.name, f.artist, url.replaceFirst("http://", "https://"))
                onClose()
            } else {
                failed = true
            }
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = colors.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
                Text(
                    "取消",
                    color = colors.primary,
                    fontSize = 17.sp,
                    modifier = Modifier.clickable(onClick = onClose).padding(vertical = 12.dp),
                )
                if (results?.isEmpty() == true) Text("没有结果", color = colors.onSurfaceVariant)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(results.orEmpty()) { f ->
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surface)
                                .clickable(enabled = !adding) { pick(f) }.padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(f.name, color = colors.onSurface, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(f.artist, color = colors.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
    if (results == null) AppleProgressDialog("正在搜索…")
    if (adding) AppleProgressDialog("正在添加…")
    if (failed) AppleDialog(
        title = "这首歌放不了",
        onDismiss = { failed = false },
        actions = listOf(AppleAction("好", AppleAction.Style.Bold) { failed = false }),
    )
}
