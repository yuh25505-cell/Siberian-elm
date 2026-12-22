package com.baiyu.phone.data.favorite

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Favorite(
    val id: String,
    val source: String,
    val author: String,
    val text: String,
    val time: Long
)

class FavoriteStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("favorites", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(
        parse(runCatching { JSONArray(prefs.getString("items", "[]")) }.getOrDefault(JSONArray()))
    )
    val items = state.asStateFlow()

    fun add(source: String, author: String, text: String) =
        save(listOf(Favorite(UUID.randomUUID().toString(), source, author, text, System.currentTimeMillis())) + state.value)

    fun remove(ids: Set<String>) = save(state.value.filterNot { it.id in ids })

    fun export(): JSONArray = JSONArray().also { a ->
        state.value.forEach {
            a.put(
                JSONObject().put("id", it.id).put("source", it.source).put("author", it.author)
                    .put("text", it.text).put("time", it.time)
            )
        }
    }

    /** 导入备份：整份覆盖。 */
    fun restore(data: JSONArray?) = save(parse(data ?: JSONArray()))

    private fun save(list: List<Favorite>) {
        state.value = list
        prefs.edit().putString("items", export().toString()).apply()
    }

    private fun parse(a: JSONArray) = (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        Favorite(o.getString("id"), o.optString("source"), o.optString("author"), o.optString("text"), o.optLong("time"))
    }

    companion object {
        @Volatile private var instance: FavoriteStore? = null
        fun get(ctx: Context): FavoriteStore = instance ?: synchronized(this) {
            instance ?: FavoriteStore(ctx.applicationContext).also { instance = it }
        }
    }
}
