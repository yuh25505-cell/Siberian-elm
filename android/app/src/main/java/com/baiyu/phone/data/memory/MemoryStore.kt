package com.baiyu.phone.data.memory

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** target 大于 0 是约定（倒计时），否则是普通回忆。 */
data class Memory(
    val id: String,
    val text: String,
    val author: String,
    val time: Long,
    val target: Long
)

class MemoryStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("memories", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(
        parse(runCatching { JSONArray(prefs.getString("items", "[]")) }.getOrDefault(JSONArray()))
    )
    val items = state.asStateFlow()

    fun add(text: String, author: String = "", target: Long = 0L) =
        save(listOf(Memory(UUID.randomUUID().toString(), text, author, System.currentTimeMillis(), target)) + state.value)

    fun remove(id: String) = save(state.value.filterNot { it.id == id })

    fun export(): JSONArray = JSONArray().also { a ->
        state.value.forEach {
            a.put(
                JSONObject().put("id", it.id).put("text", it.text).put("author", it.author)
                    .put("time", it.time).put("target", it.target)
            )
        }
    }

    /** 导入备份：整份覆盖。 */
    fun restore(data: JSONArray?) = save(parse(data ?: JSONArray()))

    private fun save(list: List<Memory>) {
        state.value = list
        prefs.edit().putString("items", export().toString()).apply()
    }

    private fun parse(a: JSONArray) = (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        Memory(o.getString("id"), o.optString("text"), o.optString("author"), o.optLong("time"), o.optLong("target"))
    }

    companion object {
        @Volatile private var instance: MemoryStore? = null
        fun get(ctx: Context): MemoryStore = instance ?: synchronized(this) {
            instance ?: MemoryStore(ctx.applicationContext).also { instance = it }
        }

        /** 给拿不到 Context 的地方用（应用启动时已经建好）。 */
        fun current(): List<Memory> = instance?.items?.value.orEmpty()
    }
}
