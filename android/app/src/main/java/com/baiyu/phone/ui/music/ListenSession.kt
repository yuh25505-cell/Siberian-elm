package com.baiyu.phone.ui.music

import android.media.MediaPlayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.baiyu.phone.data.music.MusicStore
import com.baiyu.phone.data.music.Track
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** “一起听”的播放会话。离开页面继续放，点“结束”才停。 */
internal object ListenSession {
    private val scope = MainScope()
    private var player: MediaPlayer? = null
    private var ready = false
    private var timer: Job? = null
    private var store: MusicStore? = null

    var chatId by mutableStateOf<String?>(null)
        private set
    var currentId by mutableStateOf<String?>(null)
        private set
    var playing by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    /** 还没写进曲库的听歌秒数。 */
    var pending by mutableStateOf(0L)
        private set

    /** 当前播到第几秒。 */
    fun position(): Double = if (ready) (player?.currentPosition ?: 0) / 1000.0 else 0.0

    /** 当前这首一共多少秒。 */
    fun duration(): Double = if (ready) (player?.duration ?: 0).coerceAtLeast(0) / 1000.0 else 0.0

    /** 点进度条跳到对应位置，fraction 是 0 到 1。 */
    fun seek(fraction: Float) {
        val p = player ?: return
        if (ready && p.duration > 0) p.seekTo((p.duration * fraction.coerceIn(0f, 1f)).toInt())
    }

    fun open(music: MusicStore, id: String) {
        if (chatId != id) end()
        store = music
        chatId = id
    }

    fun play(t: Track) {
        val music = store ?: return
        release()
        failed = false
        val p = MediaPlayer()
        try {
            p.setDataSource(music.source(t))
            val v = music.value.value.volume
            p.setVolume(v, v)
            p.setOnPreparedListener {
                ready = true
                if (playing) it.start()
            }
            // 和网页版一样：放完就跳下一首（随机模式随机挑）
            p.setOnCompletionListener { skip(1) }
            p.setOnErrorListener { _, _, _ ->
                release()
                failed = true
                true
            }
            p.prepareAsync()
            player = p
            currentId = t.id
            playing = true
            startTimer()
        } catch (e: Exception) {
            p.release()
            failed = true
        }
    }

    fun toggle() {
        val tracks = store?.value?.value?.tracks.orEmpty()
        val p = player
        when {
            p == null -> (tracks.firstOrNull { it.id == currentId } ?: tracks.firstOrNull())?.let(::play)
            playing -> pause()
            else -> {
                playing = true
                if (ready) p.start()
            }
        }
    }

    fun pause() {
        if (!playing) return
        if (ready) player?.pause()
        playing = false
        flush()
    }

    /** step 为 1 下一首，-1 上一首。 */
    fun skip(step: Int) {
        val tracks = store?.value?.value?.tracks.orEmpty()
        if (tracks.isEmpty()) return
        if (step > 0 && store?.value?.value?.mode == "random") {
            play(tracks.random())
            return
        }
        val i = tracks.indexOfFirst { it.id == currentId }
        play(tracks[if (i < 0) 0 else (i + step + tracks.size) % tracks.size])
    }

    fun removed(id: String) {
        if (id != currentId) return
        release()
        currentId = null
    }

    fun end() {
        flush()
        release()
        timer?.cancel()
        timer = null
        currentId = null
        chatId = null
        failed = false
    }

    private fun release() {
        player?.release()
        player = null
        ready = false
        playing = false
    }

    private fun startTimer() {
        if (timer != null) return
        timer = scope.launch {
            while (true) {
                delay(1000)
                if (playing && ready) {
                    pending++
                    if (pending >= 10) flush()
                }
            }
        }
    }

    private fun flush() {
        val id = chatId ?: return
        if (pending > 0) store?.addSeconds(id, pending)
        pending = 0
    }
}
