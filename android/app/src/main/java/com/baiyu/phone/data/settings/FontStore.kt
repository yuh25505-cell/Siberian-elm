package com.baiyu.phone.data.settings

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.backup.FileRefs
import com.baiyu.phone.data.files.AvatarStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/** 一个字体卡槽：名字 + 字体文件在应用里的路径。 */
data class FontPreset(val id: String, val name: String, val path: String)

data class FontState(val presets: List<FontPreset> = emptyList(), val appliedId: String = "")

/**
 * 字体预设：最多 10 个卡槽，可以从网址下载或从本地文件放进来，选一个应用成全局字体。
 * 字体文件都复制进应用自己的文件夹（和头像同一处），所以能进备份。
 */
class FontStore(ctx: Context, private val avatars: AvatarStore) {
    private val prefs = ctx.getSharedPreferences("fonts", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<FontState> = state

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /** 当前全局字体，没有就是 null（用系统默认）。 */
    fun family(s: FontState): FontFamily? {
        val p = s.presets.firstOrNull { it.id == s.appliedId } ?: return null
        return runCatching {
            val f = File(p.path)
            if (f.isFile) FontFamily(Typeface.createFromFile(f)) else null
        }.getOrNull()
    }

    /** 从网址下载一个字体放进卡槽。失败返回原因，成功返回 null。 */
    suspend fun addFromUrl(name: String, url: String): String? = withContext(Dispatchers.IO) {
        if (state.value.presets.size >= MAX) return@withContext "卡槽已满"
        try {
            http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (!r.isSuccessful) return@withContext "下载失败（${r.code}）"
                val body = r.body ?: return@withContext "下载失败"
                if (body.contentLength() > MAX_BYTES) return@withContext "字体文件太大了"
                val bytes = body.bytes()
                if (bytes.size > MAX_BYTES) return@withContext "字体文件太大了"
                add(name, avatars.saveBytes(bytes))
            }
        } catch (e: Exception) {
            "下载失败，请检查网址和网络"
        }
    }

    /** 把本地选的字体文件放进卡槽。失败返回原因，成功返回 null。 */
    suspend fun addFromUri(name: String, uri: android.net.Uri): String? = withContext(Dispatchers.IO) {
        if (state.value.presets.size >= MAX) return@withContext "卡槽已满"
        val path = avatars.saveFromUri(uri) ?: return@withContext "读取失败"
        if (File(path).length() > MAX_BYTES) {
            avatars.delete(path)
            return@withContext "字体文件太大了"
        }
        add(name, path)
    }

    private fun add(name: String, path: String): String? {
        val ok = runCatching { Typeface.createFromFile(File(path)) }.isSuccess
        if (!ok) {
            avatars.delete(path)
            return "这个文件不是可用的字体"
        }
        save(state.value.copy(presets = state.value.presets + FontPreset(newId(), name, path)))
        return null
    }

    fun apply(id: String) = save(state.value.copy(appliedId = id))

    fun reset() = save(state.value.copy(appliedId = ""))

    fun delete(id: String) {
        val s = state.value
        s.presets.firstOrNull { it.id == id }?.let { avatars.delete(it.path) }
        save(FontState(s.presets.filter { it.id != id }, if (s.appliedId == id) "" else s.appliedId))
    }

    fun export(refs: FileRefs): JSONObject = JSONObject()
        .put("applied", state.value.appliedId)
        .put("presets", JSONArray().also { a ->
            state.value.presets.forEach { p ->
                a.put(JSONObject().put("id", p.id).put("name", p.name).put("path", refs.ref(p.path)))
            }
        })

    /** 导入备份覆盖：没有这一项就清空。 */
    fun restore(o: JSONObject?, file: (String) -> String) {
        val list = ArrayList<FontPreset>()
        val a = o?.optJSONArray("presets")
        if (a != null) {
            for (i in 0 until a.length()) {
                val j = a.getJSONObject(i)
                val path = file(j.optString("path"))
                if (path.isNotBlank()) list.add(FontPreset(j.optString("id"), j.optString("name"), path))
            }
        }
        val applied = o?.optString("applied").orEmpty()
        save(FontState(list, if (list.any { it.id == applied }) applied else ""))
    }

    private fun save(s: FontState) {
        state.value = s
        val a = JSONArray()
        s.presets.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("path", it.path)) }
        prefs.edit().putString("data", JSONObject().put("applied", s.appliedId).put("presets", a).toString()).apply()
    }

    private fun read(): FontState {
        val raw = prefs.getString("data", null) ?: return FontState()
        return runCatching {
            val o = JSONObject(raw)
            val a = o.getJSONArray("presets")
            FontState(
                (0 until a.length()).map {
                    val j = a.getJSONObject(it)
                    FontPreset(j.getString("id"), j.getString("name"), j.getString("path"))
                },
                o.optString("applied")
            )
        }.getOrDefault(FontState())
    }

    companion object {
        const val MAX = 10
        private const val MAX_BYTES = 30L * 1024 * 1024
    }
}
