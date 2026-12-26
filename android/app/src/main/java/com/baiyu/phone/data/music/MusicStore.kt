package com.baiyu.phone.data.music

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.baiyu.phone.common.newId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 一首歌。local 为 true 时 url 是应用里保存的文件名，否则是网络链接。 */
data class Track(val id: String, val name: String, val artist: String, val url: String, val local: Boolean, val lrc: String = "")

/** 悬浮歌词条设置。color 为空表示跟随日间/夜间。 */
data class LyricsBar(
    val fontSize: Int = 14,
    val bgOpacity: Int = 0,
    val color: String = "",
    val show: Boolean = true,
)

/** seconds 是每个聊天“一起听”的累计秒数。mode：order 顺序 / random 随机 / single 单曲。 */
data class MusicState(
    val tracks: List<Track> = emptyList(),
    val volume: Float = 1f,
    val seconds: Map<String, Long> = emptyMap(),
    val bar: LyricsBar = LyricsBar(),
    val mode: String = "order",
)

/** “一起听”曲库。备份时随约会数据一起进出。 */
class MusicStore private constructor(private val context: Context) {
    private val prefs = context.getSharedPreferences("music_app", Context.MODE_PRIVATE)
    private val dir = File(context.filesDir, "music")
    private val state = MutableStateFlow(read())
    val value: StateFlow<MusicState> = state

    /** 播放器要用的地址。 */
    fun source(t: Track): String = if (t.local) File(dir, t.url).absolutePath else t.url

    fun addUrl(name: String, artist: String, url: String): String {
        val id = newId()
        save(state.value.copy(tracks = state.value.tracks + Track(id, name, artist, url, false)))
        return id
    }

    fun setLyrics(id: String, lrc: String) =
        save(state.value.copy(tracks = state.value.tracks.map { if (it.id == id) it.copy(lrc = lrc) else it }))

    fun setMode(mode: String) = save(state.value.copy(mode = mode))

    /** 把选中的本地歌曲复制进应用，返回歌曲编号；超过 20MB 或读不出来返回 null。要在后台线程调用。 */
    fun addFile(uri: Uri, name: String, artist: String): String? {
        val id = newId()
        val file = File(dir, id)
        val ok = runCatching {
            dir.mkdirs()
            context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
            file.length() in 1..MAX_BYTES
        }.getOrDefault(false)
        if (!ok) {
            file.delete()
            return null
        }
        save(state.value.copy(tracks = state.value.tracks + Track(id, name, artist, id, true)))
        return id
    }

    fun delete(t: Track) {
        if (t.local) File(dir, t.url).delete()
        save(state.value.copy(tracks = state.value.tracks.filter { it.id != t.id }))
    }

    fun setVolume(v: Float) = save(state.value.copy(volume = v.coerceIn(0f, 1f)))

    fun setBar(bar: LyricsBar) = save(state.value.copy(bar = bar))

    fun addSeconds(chatId: String, n: Long) {
        val map = state.value.seconds
        save(state.value.copy(seconds = map + (chatId to (map[chatId] ?: 0L) + n)))
    }

    /** 备份：本地歌曲连文件内容一起带走。 */
    fun export(): JSONObject {
        val o = encode(state.value)
        val arr = o.getJSONArray("tracks")
        for (i in 0 until arr.length()) {
            val t = arr.getJSONObject(i)
            if (!t.optBoolean("local")) continue
            val file = File(dir, t.optString("url"))
            if (file.exists()) t.put("data", Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
        }
        return o
    }

    /** 导入备份覆盖：原来的歌全部清掉，备份里没有就是空的。 */
    fun restore(o: JSONObject?) {
        dir.deleteRecursively()
        if (o == null) {
            save(MusicState())
            return
        }
        dir.mkdirs()
        val arr = o.optJSONArray("tracks") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val t = arr.optJSONObject(i) ?: continue
            val data = t.optString("data")
            if (t.optBoolean("local") && data.isNotEmpty()) {
                runCatching { File(dir, File(t.optString("url")).name).writeBytes(Base64.decode(data, Base64.NO_WRAP)) }
            }
        }
        save(decode(o))
    }

    private fun save(s: MusicState) {
        state.value = s
        prefs.edit().putString("data", encode(s).toString()).apply()
    }

    private fun read(): MusicState {
        val raw = prefs.getString("data", null) ?: return MusicState()
        return runCatching { decode(JSONObject(raw)) }.getOrDefault(MusicState())
    }

    private fun encode(s: MusicState): JSONObject {
        val tracks = s.tracks.map {
            JSONObject().put("id", it.id).put("name", it.name).put("artist", it.artist).put("url", it.url).put("local", it.local).put("lrc", it.lrc)
        }
        val seconds = JSONObject()
        s.seconds.forEach { (k, v) -> seconds.put(k, v) }
        val bar = JSONObject().put("fontSize", s.bar.fontSize).put("bgOpacity", s.bar.bgOpacity)
            .put("color", s.bar.color).put("show", s.bar.show)
        return JSONObject().put("tracks", JSONArray(tracks)).put("volume", s.volume.toDouble()).put("seconds", seconds)
            .put("bar", bar).put("mode", s.mode)
    }

    private fun decode(o: JSONObject): MusicState {
        val arr = o.optJSONArray("tracks") ?: JSONArray()
        val tracks = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map {
            Track(it.optString("id"), it.optString("name"), it.optString("artist"), it.optString("url"), it.optBoolean("local"), it.optString("lrc"))
        }
        val sec = o.optJSONObject("seconds") ?: JSONObject()
        val seconds = sec.keys().asSequence().associateWith { sec.optLong(it) }
        val b = o.optJSONObject("bar") ?: JSONObject()
        val bar = LyricsBar(
            b.optInt("fontSize", 14), b.optInt("bgOpacity", 0), b.optString("color"), b.optBoolean("show", true),
        )
        return MusicState(tracks, o.optDouble("volume", 1.0).toFloat(), seconds, bar, o.optString("mode", "order"))
    }

    companion object {
        private const val MAX_BYTES = 20L * 1024 * 1024

        @Volatile
        private var instance: MusicStore? = null

        fun get(ctx: Context): MusicStore = instance ?: synchronized(this) {
            instance ?: MusicStore(ctx.applicationContext).also { instance = it }
        }
    }
}
