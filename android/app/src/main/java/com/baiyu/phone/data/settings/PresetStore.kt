package com.baiyu.phone.data.settings

import android.content.Context
import android.util.Base64
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.files.AvatarStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 一个主屏幕预设：名字 + 当时桌面的样子（文字、图片、位置、壁纸、颜色、图标图）。 */
data class HomePreset(val id: String, val name: String, val look: DesktopState)

/**
 * 主屏幕预设：把桌面现在的样子存成一个预设，以后一键换回来。
 * 预设里的图片都是自己单独的一份文件，所以桌面后来怎么改都不会影响预设。
 */
class PresetStore(
    ctx: Context,
    private val avatars: AvatarStore,
    private val encode: (DesktopState, (String) -> Any) -> JSONObject,
    private val decode: (JSONObject, (String) -> String) -> DesktopState
) {
    private val prefs = ctx.getSharedPreferences("presets", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<List<HomePreset>> = state

    fun get(id: String): HomePreset? = state.value.firstOrNull { it.id == id }

    fun add(name: String, look: DesktopState) = save(state.value + HomePreset(newId(), name, look))

    fun replace(id: String, look: DesktopState) {
        get(id)?.let { deleteFiles(it.look) }
        save(state.value.map { if (it.id == id) it.copy(look = look) else it })
    }

    fun rename(id: String, name: String) =
        save(state.value.map { if (it.id == id) it.copy(name = name) else it })

    fun delete(id: String) {
        get(id)?.let { deleteFiles(it.look) }
        save(state.value.filter { it.id != id })
    }

    /** 单个预设导出成一段文字，图片直接装在里面。 */
    fun exportOne(id: String): String? {
        val p = get(id) ?: return null
        val look = encode(p.look) { path ->
            val f = File(path)
            if (path.isNotBlank() && f.isFile) DATA + Base64.encodeToString(f.readBytes(), Base64.NO_WRAP) else ""
        }
        return JSONObject().put("type", FILE_TYPE).put("name", p.name).put("look", look).toString()
    }

    /** 从导出的文件里加回一个预设；不是这种文件时抛出错误。 */
    fun importOne(text: String) {
        val o = JSONObject(text.removePrefix("\uFEFF"))
        require(o.optString("type") == FILE_TYPE) { "这不是主屏幕预设文件" }
        val look = decode(o.getJSONObject("look")) { v ->
            if (v.startsWith(DATA)) avatars.saveBytes(Base64.decode(v.removePrefix(DATA), Base64.NO_WRAP)) else ""
        }
        add(o.optString("name").ifBlank { "导入的预设" }, look)
    }

    private companion object {
        const val FILE_TYPE = "baiyu-home-preset"
        const val DATA = "data:"
    }

    /** 备份导出：图片换成备份里的编号。 */
    fun export(ref: (String) -> Any): JSONArray = toJson(state.value, ref)

    /** 导入备份覆盖：没有这一项就清空。 */
    fun restore(a: JSONArray?, file: (String) -> String) {
        val list = ArrayList<HomePreset>()
        if (a != null) {
            for (i in 0 until a.length()) {
                val j = a.getJSONObject(i)
                list.add(HomePreset(j.optString("id"), j.optString("name"), decode(j.getJSONObject("look"), file)))
            }
        }
        save(list)
    }

    private fun deleteFiles(look: DesktopState) {
        avatars.deleteAll(look.images.values + look.wallpaper)
    }

    private fun toJson(list: List<HomePreset>, ref: (String) -> Any): JSONArray {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("look", encode(it.look, ref))) }
        return a
    }

    private fun save(list: List<HomePreset>) {
        state.value = list
        prefs.edit().putString("data", toJson(list) { it }.toString()).apply()
    }

    private fun read(): List<HomePreset> {
        val raw = prefs.getString("data", null) ?: return emptyList()
        return runCatching {
            val a = JSONArray(raw)
            (0 until a.length()).map {
                val j = a.getJSONObject(it)
                HomePreset(j.getString("id"), j.getString("name"), decode(j.getJSONObject("look")) { p -> p })
            }
        }.getOrDefault(emptyList())
    }
}
