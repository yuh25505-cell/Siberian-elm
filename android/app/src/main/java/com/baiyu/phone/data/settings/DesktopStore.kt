package com.baiyu.phone.data.settings

import android.content.Context
import com.baiyu.phone.data.backup.FileRefs
import com.baiyu.phone.data.files.AvatarStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File

/**
 * 桌面的全部自定义内容：小组件上改过的文字和图片、拖动后的位置、壁纸、文字颜色等。
 * texts：键 → 文字；images：键 → 图片路径；offsets：键 → 拖动后的位移（x,y，单位 dp）。
 * textColor：图标和组件文字颜色（0 表示默认）；noShadow：去掉文字阴影；showStatusBar：显示状态栏。
 */
data class DesktopState(
    val texts: Map<String, String> = emptyMap(),
    val images: Map<String, String> = emptyMap(),
    val offsets: Map<String, Pair<Float, Float>> = emptyMap(),
    val wallpaper: String = "",
    val textColor: Int = 0,
    val noShadow: Boolean = false,
    val showStatusBar: Boolean = true
)

class DesktopStore(ctx: Context, private val avatars: AvatarStore) {
    private val prefs = ctx.getSharedPreferences("desktop", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<DesktopState> = state

    fun setText(key: String, text: String) = update { it.copy(texts = it.texts + (key to text)) }

    fun setImage(key: String, path: String) {
        avatars.delete(state.value.images[key].orEmpty())
        update { it.copy(images = it.images + (key to path)) }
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

    /** 备份导出：图片换成备份里的编号。 */
    fun export(refs: FileRefs): JSONObject {
        val s = state.value
        return JSONObject()
            .put("texts", JSONObject(s.texts))
            .put("images", JSONObject().also { o -> s.images.forEach { (k, v) -> o.put(k, refs.ref(v)) } })
            .put("offsets", JSONObject().also { o ->
                s.offsets.forEach { (k, v) -> o.put(k, org.json.JSONArray().put(v.first.toDouble()).put(v.second.toDouble())) }
            })
            .put("wallpaper", refs.ref(s.wallpaper))
            .put("textColor", s.textColor)
            .put("noShadow", s.noShadow)
            .put("showStatusBar", s.showStatusBar)
    }

    /** 导入备份覆盖：没有这一项就恢复成默认。 */
    fun restore(o: JSONObject?, file: (String) -> String) {
        if (o == null) {
            save(DesktopState())
            return
        }
        save(parse(o, file))
    }

    private fun update(f: (DesktopState) -> DesktopState) = save(f(state.value))

    private fun save(s: DesktopState) {
        state.value = s
        val o = JSONObject()
            .put("texts", JSONObject(s.texts))
            .put("images", JSONObject(s.images))
            .put("offsets", JSONObject().also { j ->
                s.offsets.forEach { (k, v) -> j.put(k, org.json.JSONArray().put(v.first.toDouble()).put(v.second.toDouble())) }
            })
            .put("wallpaper", s.wallpaper)
            .put("textColor", s.textColor)
            .put("noShadow", s.noShadow)
            .put("showStatusBar", s.showStatusBar)
        prefs.edit().putString("data", o.toString()).apply()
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
            showStatusBar = o.optBoolean("showStatusBar", true)
        )
    }
}
