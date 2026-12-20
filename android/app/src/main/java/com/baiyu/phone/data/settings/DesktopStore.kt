package com.baiyu.phone.data.settings

import android.content.Context
import android.graphics.BitmapFactory
import com.baiyu.phone.data.backup.FileRefs
import com.baiyu.phone.data.files.AvatarStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * 桌面的全部自定义内容：小组件上改过的文字和图片、拖动后的位置、壁纸、文字颜色等。
 * texts：键 → 文字；images：键 → 图片路径（应用图标换图的键是 icon-应用名）；offsets：键 → 拖动后的位移（x,y，单位 dp）。
 * textColor：图标和组件文字颜色（0 表示默认）；noShadow：去掉文字阴影；showStatusBar：显示状态栏。
 * lockEnabled：打开应用时是否先显示锁屏；lockPassword：锁屏密码（空表示不用密码）；lockWallpaper：锁屏壁纸图片路径（空表示默认渐变）。
 */
data class DesktopState(
    val texts: Map<String, String> = emptyMap(),
    val images: Map<String, String> = emptyMap(),
    val offsets: Map<String, Pair<Float, Float>> = emptyMap(),
    val wallpaper: String = "",
    val textColor: Int = 0,
    val noShadow: Boolean = false,
    val showStatusBar: Boolean = true,
    val lockEnabled: Boolean = true,
    val lockPassword: String = "",
    val lockWallpaper: String = ""
)

class DesktopStore(ctx: Context, private val avatars: AvatarStore) {
    private val prefs = ctx.getSharedPreferences("desktop", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<DesktopState> = state

    /** 主屏幕预设（的存放）。备份时跟桌面数据一起进出。 */
    val presets = PresetStore(
        ctx, avatars,
        { s, ref -> encode(s, ref) },
        { o, file -> parse(o, file) }
    )

    private val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    fun setText(key: String, text: String) = update { it.copy(texts = it.texts + (key to text)) }

    fun setImage(key: String, path: String) {
        avatars.delete(state.value.images[key].orEmpty())
        update { it.copy(images = it.images + (key to path)) }
    }

    /** 去掉某一张换过的图（应用图标恢复默认）。 */
    fun clearImage(key: String) {
        avatars.delete(state.value.images[key].orEmpty())
        update { it.copy(images = it.images - key) }
    }

    /** 从网址下载一张图当作这个键的图。失败返回原因，成功返回 null。 */
    suspend fun setImageFromUrl(key: String, url: String): String? = withContext(Dispatchers.IO) {
        try {
            http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (!r.isSuccessful) return@withContext "下载失败（${r.code}）"
                val body = r.body ?: return@withContext "下载失败"
                if (body.contentLength() > MAX_IMAGE_BYTES) return@withContext "图片太大了"
                val bytes = body.bytes()
                if (bytes.size > MAX_IMAGE_BYTES) return@withContext "图片太大了"
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                if (opts.outWidth <= 0) return@withContext "这个网址不是图片"
                setImage(key, avatars.saveBytes(bytes))
                null
            }
        } catch (e: Exception) {
            "下载失败，请检查网址和网络"
        }
    }

    fun setOffset(key: String, x: Float, y: Float) =
        update { it.copy(offsets = it.offsets + (key to (x to y))) }

    fun resetLayout() = update { it.copy(offsets = emptyMap()) }

    fun setWallpaper(path: String) {
        avatars.delete(state.value.wallpaper)
        update { it.copy(wallpaper = path) }
    }

    fun setTextColor(color: Int) = update { it.copy(textColor = color) }
    fun setNoShadow(on: Boolean) = update { it.copy(noShadow = on) }
    fun setShowStatusBar(on: Boolean) = update { it.copy(showStatusBar = on) }

    fun setLockEnabled(on: Boolean) = update { it.copy(lockEnabled = on) }
    fun setLockPassword(password: String) = update { it.copy(lockPassword = password) }

    fun setLockWallpaper(path: String) {
        avatars.delete(state.value.lockWallpaper)
        update { it.copy(lockWallpaper = path) }
    }

    /** 把桌面现在的样子存成一个新预设（图片另存一份）。 */
    fun saveCurrentAsPreset(name: String) = presets.add(name, copyLook(currentLook()))

    /** 用桌面现在的样子覆盖某个预设。 */
    fun updatePreset(id: String) = presets.replace(id, copyLook(currentLook()))

    /** 把某个预设应用到桌面：文字、图片、位置、壁纸、颜色、图标图都换成预设里的，锁屏和状态栏不变。 */
    fun applyPreset(id: String) {
        val preset = presets.get(id) ?: return
        val look = copyLook(preset.look)
        val cur = state.value
        avatars.deleteAll(cur.images.values + cur.wallpaper)
        update {
            it.copy(
                texts = look.texts,
                images = look.images,
                offsets = look.offsets,
                wallpaper = look.wallpaper,
                textColor = look.textColor,
                noShadow = look.noShadow
            )
        }
    }

    private fun currentLook(): DesktopState =
        state.value.copy(lockEnabled = true, lockPassword = "", lockWallpaper = "", showStatusBar = true)

    private fun copyFile(path: String): String {
        if (path.isBlank()) return ""
        val f = File(path)
        return if (f.isFile) avatars.saveFile(f) else ""
    }

    private fun copyLook(l: DesktopState): DesktopState = l.copy(
        images = l.images.mapValues { copyFile(it.value) }.filterValues { it.isNotBlank() },
        wallpaper = copyFile(l.wallpaper)
    )

    /** 备份导出：图片换成备份里的编号。 */
    fun export(refs: FileRefs): JSONObject =
        encode(state.value) { refs.ref(it) }
            .put("presets", presets.export { refs.ref(it) })

    /** 导入备份覆盖：没有这一项就恢复成默认。 */
    fun restore(o: JSONObject?, file: (String) -> String) {
        if (o == null) {
            save(DesktopState())
            presets.restore(null) { it }
            return
        }
        save(parse(o, file))
        presets.restore(o.optJSONArray("presets"), file)
    }

    private fun update(f: (DesktopState) -> DesktopState) = save(f(state.value))

    private fun encode(s: DesktopState, ref: (String) -> Any): JSONObject =
        JSONObject()
            .put("texts", JSONObject(s.texts))
            .put("images", JSONObject().also { o -> s.images.forEach { (k, v) -> o.put(k, ref(v)) } })
            .put("offsets", JSONObject().also { o ->
                s.offsets.forEach { (k, v) -> o.put(k, org.json.JSONArray().put(v.first.toDouble()).put(v.second.toDouble())) }
            })
            .put("wallpaper", ref(s.wallpaper))
            .put("textColor", s.textColor)
            .put("noShadow", s.noShadow)
            .put("showStatusBar", s.showStatusBar)
            .put("lockEnabled", s.lockEnabled)
            .put("lockPassword", s.lockPassword)
            .put("lockWallpaper", ref(s.lockWallpaper))

    private fun save(s: DesktopState) {
        state.value = s
        prefs.edit().putString("data", encode(s) { it }.toString()).apply()
    }

    private fun read(): DesktopState {
        val raw = prefs.getString("data", null) ?: return DesktopState()
        return runCatching { parse(JSONObject(raw)) { it } }.getOrDefault(DesktopState())
    }

    private fun parse(o: JSONObject, file: (String) -> String): DesktopState {
        fun strings(name: String, map: (String) -> String): Map<String, String> {
            val j = o.optJSONObject(name) ?: return emptyMap()
            val out = LinkedHashMap<String, String>()
            j.keys().forEach { k -> out[k] = map(j.optString(k)) }
            return out
        }
        val offsets = LinkedHashMap<String, Pair<Float, Float>>()
        o.optJSONObject("offsets")?.let { j ->
            j.keys().forEach { k ->
                val a = j.optJSONArray(k)
                if (a != null && a.length() == 2) offsets[k] = a.optDouble(0).toFloat() to a.optDouble(1).toFloat()
            }
        }
        return DesktopState(
            texts = strings("texts") { it },
            images = strings("images", file).filterValues { it.isNotBlank() },
            offsets = offsets,
            wallpaper = file(o.optString("wallpaper")),
            textColor = o.optInt("textColor", 0),
            noShadow = o.optBoolean("noShadow", false),
            showStatusBar = o.optBoolean("showStatusBar", true),
            lockEnabled = o.optBoolean("lockEnabled", true),
            lockPassword = o.optString("lockPassword"),
            lockWallpaper = file(o.optString("lockWallpaper"))
        )
    }

    private companion object {
        const val MAX_IMAGE_BYTES = 10L * 1024 * 1024
    }
}
