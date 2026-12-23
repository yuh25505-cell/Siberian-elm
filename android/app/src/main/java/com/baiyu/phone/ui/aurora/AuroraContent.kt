package com.baiyu.phone.ui.aurora

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.TextureView
import android.view.Surface as VideoSurface
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.baiyu.phone.data.aurora.AuroraStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** 小说阅读：记住进度，并把屏幕中间那一段告诉角色。 */
@Composable
internal fun NovelReader(show: AuroraShow, bookId: String?, fontSize: Int, onLoaded: (String) -> Unit) {
    val ctx = LocalContext.current
    val store = AuroraStore.get(ctx)
    val colors = MaterialTheme.colorScheme
    var full by remember { mutableStateOf("") }
    var parts by remember { mutableStateOf(emptyList<String>()) }
    var starts by remember { mutableStateOf(emptyList<Int>()) }
    var failed by remember { mutableStateOf(false) }
    var restored by remember { mutableStateOf(false) }
    val list = rememberLazyListState()

    LaunchedEffect(show.key) {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val text = if (show.bookId != null) store.content(show.bookId) else readText(ctx, show.text, show.textUrl)
                val chunks = text.lines().flatMap { if (it.isEmpty()) listOf("") else it.chunked(300) }
                text to chunks
            }.getOrNull()
        }
        if (result == null) {
            failed = true
            return@LaunchedEffect
        }
        full = result.first
        parts = result.second
        var at = 0
        starts = result.second.map { p -> at.also { at += p.length + 1 } }
        onLoaded(result.first)
        val progress = store.books.value.firstOrNull { it.id == show.bookId }?.progress ?: 0f
        if (progress > 0f && starts.isNotEmpty()) {
            val target = (at * progress).toInt()
            list.scrollToItem(starts.indexOfLast { it <= target }.coerceAtLeast(0))
        }
        restored = true
    }

    LaunchedEffect(restored, list.firstVisibleItemIndex, bookId) {
        if (!restored || starts.isEmpty()) return@LaunchedEffect
        delay(500)
        val visible = list.layoutInfo.visibleItemsInfo
        val middle = visible.getOrNull(visible.size / 2)?.index ?: list.firstVisibleItemIndex
        val center = starts.getOrElse(middle) { 0 }.coerceAtMost(full.length)
        AuroraSession.segment = full.substring((center - 500).coerceAtLeast(0), (center + 500).coerceAtMost(full.length))
        if (bookId != null && full.isNotEmpty()) {
            val progress = starts.getOrElse(list.firstVisibleItemIndex) { 0 }.toFloat() / full.length
            withContext(Dispatchers.IO) { store.setProgress(bookId, progress) }
        }
    }

    if (failed) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("文档打不开", color = colors.error) }
    } else {
        LazyColumn(state = list, modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
            items(parts) { Text(it, color = colors.onSurface, fontSize = fontSize.sp, lineHeight = (fontSize * 1.7f).sp) }
        }
    }
}

/** 视频，或者图片配音频。点画面显示播放控制。 */
@Composable
internal fun MediaView(show: AuroraShow) {
    val ctx = LocalContext.current
    val player = remember { MediaPlayer() }
    var ready by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var ratio by remember { mutableStateOf(16f / 9f) }
    var controls by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableStateOf(0) }
    var cues by remember { mutableStateOf(emptyList<Cue>()) }
    var line by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        runCatching {
            player.setOnPreparedListener {
                ready = true
                it.start()
            }
            player.setOnErrorListener { _, _, _ ->
                failed = true
                true
            }
            player.setOnVideoSizeChangedListener { _, vw, vh -> if (vw > 0 && vh > 0) ratio = vw.toFloat() / vh }
            player.setDataSource(ctx, show.media!!)
            player.prepareAsync()
        }.onFailure { failed = true }
        onDispose { player.release() }
    }

    LaunchedEffect(show.key) {
        if (show.subtitle == null && show.subtitleUrl.isBlank()) return@LaunchedEffect
        cues = withContext(Dispatchers.IO) {
            runCatching { parseCues(readText(ctx, show.subtitle, show.subtitleUrl)) }.getOrDefault(emptyList())
        }
    }

    LaunchedEffect(ready, cues) {
        while (ready) {
            playing = runCatching { player.isPlaying }.getOrDefault(false)
            position = runCatching { player.currentPosition }.getOrDefault(0)
            val t = position / 1000.0
            line = cues.firstOrNull { t >= it.start && t <= it.end }?.text.orEmpty()
            AuroraSession.line = if (playing) {
                cues.firstOrNull { t >= it.start - 0.5 && t <= it.end + 0.5 }?.text.orEmpty()
            } else {
                ""
            }
            delay(300)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black).clickable { controls = !controls }, contentAlignment = Alignment.Center) {
        if (show.mode == AuroraMode.VIDEO) {
            AndroidView(
                factory = { context ->
                    TextureView(context).apply {
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                                runCatching { player.setSurface(VideoSurface(st)) }
                            }

                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {}

                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                runCatching { player.setSurface(null) }
                                return true
                            }

                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                        }
                    }
                },
                modifier = Modifier.aspectRatio(ratio)
            )
        } else {
            AsyncImage(model = show.image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (failed) Text("无法播放这个文件", color = Color.White)
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            if (line.isNotEmpty()) {
                Text(
                    line,
                    color = Color.White,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().background(Color(0x88000000)).padding(6.dp)
                )
            }
            if (controls && ready) {
                Row(Modifier.fillMaxWidth().background(Color(0xAA000000)).padding(end = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { runCatching { if (player.isPlaying) player.pause() else player.start() } }) {
                        Text(if (playing) "暂停" else "播放", color = Color.White)
                    }
                    Slider(
                        value = position.toFloat(),
                        onValueChange = {
                            position = it.toInt()
                            runCatching { player.seekTo(it.toInt()) }
                        },
                        valueRange = 0f..runCatching { player.duration }.getOrDefault(1).coerceAtLeast(1).toFloat(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
