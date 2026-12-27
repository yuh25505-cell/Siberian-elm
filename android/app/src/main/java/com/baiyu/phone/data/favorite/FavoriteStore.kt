package com.baiyu.phone.data.favorite

import android.content.Context
import com.baiyu.phone.common.AppState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * 一条收藏。chatId：从哪个聊天收藏的。
 * 下面几项是动态收藏的副本：postId、body（公开文字）、images、hidden（文字图内容）、likes、comments。
 */
data class Favorite(
    val id: String,
    val source: String,
    val author: String,
    val text: String,
    val time: Long,
    val chatId: String = "",
    val postId: String = "",
    val body: String = "",
    val images: List<String> = emptyList(),
    val hidden: String = "",
    val likes: List<String> = emptyList(),
    val comments: List<String> = emptyList()
)

class FavoriteStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("favorites", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(
        parse(runCatching { JSONArray(prefs.getString("items", "[]")) }.getOrDefault(JSONArray()))
    )
    val items = state.asStateFlow()

    fun add(source: String, author: String, text: String) {
        val chat = if (source == "来自聊天") AppState.openChatId?.toString().orEmpty() else ""
        val item = Favorite(UUID.randomUUID().toString(), source, author, text, System.currentTimeMillis(), chatId = chat)
        save(listOf(item) + state.value)
    }

    /** 补上动态内容的副本，原动态以后删了，收藏里也还在。 */
    fun fill(changed: List<Favorite>) {
        if (changed.isEmpty()) return
        val byId = changed.associateBy { it.id }
        save(state.value.map { byId[it.id] ?: it })
    }

    fun remove(ids: Set<String>) = save(state.value.filterNot { it.id in ids })

    fun export(): JSONArray = JSONArray().also { a ->
        state.value.forEach {
            a.put(
                JSONObject().put("id", it.id).put("source", it.source).put("author", it.author)
                    .put("text", it.text).put("time", it.time).put("chatId", it.chatId)
                    .put("postId", it.postId).put("body", it.body).put("images", JSONArray(it.images))
                    .put("hidden", it.hidden).put("likes", JSONArray(it.likes))
                    .put("comments", JSONArray(it.comments))
            )
        }
    }

    /** 导入备份：整份覆盖。 */
    fun restore(data: JSONArray?) = save(parse(data ?: JSONArray()))

    private fun save(list: List<Favorite>) {
        state.value = list
        prefs.edit().putString("items", export().toString()).apply()
    }

    private fun strings(a: JSONArray?): List<String> =
        if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }

    private fun parse(a: JSONArray): List<Favorite> = (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        Favorite(
            o.getString("id"), o.optString("source"), o.optString("author"), o.optString("text"), o.optLong("time"),
            o.optString("chatId"), o.optString("postId"), o.optString("body"), strings(o.optJSONArray("images")),
            o.optString("hidden"), strings(o.optJSONArray("likes")), strings(o.optJSONArray("comments"))
        )
    }

    companion object {
        @Volatile private var instance: FavoriteStore? = null
        fun get(ctx: Context): FavoriteStore = instance ?: synchronized(this) {
            instance ?: FavoriteStore(ctx.applicationContext).also { instance = it }
        }
    }
}
