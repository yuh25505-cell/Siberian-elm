package com.baiyu.phone.data.aurora

import android.content.Context
import com.baiyu.phone.common.newId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 书架上的一本小说。正文单独存成文件，这里只记目录和阅读进度。 */
data class AuroraBook(val id: String, val title: String, val addedAt: Long, val progress: Float)

class AuroraStore private constructor(ctx: Context) {
    private val dir = File(ctx.filesDir, "aurora").apply { mkdirs() }
    private val index = File(dir, "index.json")
    private val state = MutableStateFlow(load())
    val books: StateFlow<List<AuroraBook>> = state

    private fun text(id: String) = File(dir, "$id.txt")

    private fun load(): List<AuroraBook> = runCatching {
        val a = JSONArray(index.readText())
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            AuroraBook(o.getString("id"), o.optString("title"), o.optLong("addedAt"), o.optDouble("progress", 0.0).toFloat())
        }
    }.getOrDefault(emptyList())

    private fun json(b: AuroraBook) = JSONObject()
        .put("id", b.id).put("title", b.title).put("addedAt", b.addedAt).put("progress", b.progress.toDouble())

    private fun save(list: List<AuroraBook>) {
        state.value = list.sortedByDescending { it.addedAt }
        val a = JSONArray()
        state.value.forEach { a.put(json(it)) }
        index.writeText(a.toString())
    }

    fun content(id: String): String = runCatching { text(id).readText() }.getOrDefault("")

    @Synchronized
    fun add(title: String, content: String): String {
        state.value.firstOrNull { it.title == title }?.let { return it.id }
        val id = newId()
        text(id).writeText(content)
        save(state.value + AuroraBook(id, title, System.currentTimeMillis(), 0f))
        return id
    }

    @Synchronized
    fun remove(id: String) {
        text(id).delete()
        save(state.value.filterNot { it.id == id })
    }

    @Synchronized
    fun setProgress(id: String, progress: Float) {
        save(state.value.map { if (it.id == id) it.copy(progress = progress.coerceIn(0f, 1f)) else it })
    }

    /** 备份用：目录连正文一起带走。 */
    fun export(): JSONArray {
        val a = JSONArray()
        state.value.forEach { a.put(json(it).put("content", content(it.id))) }
        return a
    }

    /** 导入备份覆盖：先清空，备份里没有就是空书架。 */
    @Synchronized
    fun restore(a: JSONArray?) {
        dir.listFiles()?.forEach { it.delete() }
        val list = ArrayList<AuroraBook>()
        if (a != null) {
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val id = newId()
                text(id).writeText(o.optString("content"))
                list.add(AuroraBook(id, o.optString("title"), o.optLong("addedAt"), o.optDouble("progress", 0.0).toFloat()))
            }
        }
        save(list)
    }

    companion object {
        @Volatile
        private var instance: AuroraStore? = null

        fun get(ctx: Context): AuroraStore = instance ?: synchronized(this) {
            instance ?: AuroraStore(ctx.applicationContext).also { instance = it }
        }
    }
}
