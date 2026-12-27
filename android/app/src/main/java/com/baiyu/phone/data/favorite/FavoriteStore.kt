package com.baiyu.phone.data.favorite

import android.content.Context
import android.util.Base64
import com.baiyu.phone.common.AppState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** 备份里直接带着图片内容的记号。 */
private const val FILE = "favfile:"

/**
 * 一条收藏。chatId：从哪个聊天收藏的。
 * postId、body（公开文字）、images、hidden（文字图内容）、likes、comments 是动态收藏的副本。
 * 聊天里的图片、表情收藏：images 放图，body 记原消息编号（用来判断有没有收藏过）。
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
    /** 收藏自己留一份图片，原消息删了也还在。 */
    private val dir = File(ctx.filesDir, "favorites")
    private val state = MutableStateFlow(
        parse(runCatching { JSONArray(prefs.getString("items", "[]")) }.getOrDefault(JSONArray()))
    )
    val items = state.asStateFlow()

    fun add(source: String, author: String, text: String, images: List<String> = emptyList(), key: String = "") {
        val chat = if (source == "来自聊天") AppState.openChatId?.toString().orEmpty() else ""
        val item = Favorite(
            UUID.randomUUID().toString(), source, author, text, System.currentTimeMillis(),
            chatId = chat, body = key, images = images.map(::keep)
        )
        save(listOf(item) + state.value)
    }

    /** 补上动态内容的副本，原动态以后删了，收藏里也还在。 */
    fun fill(changed: List<Favorite>) {
        if (changed.isEmpty()) return
        val byId = changed.associate { it.id to it.copy(images = it.images.map(::keep)) }
        save(state.value.map { byId[it.id] ?: it })
    }

    fun remove(ids: Set<String>) {
        state.value.filter { it.id in ids }.flatMap { it.images }
            .map(::File).filter { it.parentFile == dir }.forEach { it.delete() }
        save(state.value.filterNot { it.id in ids })
    }

    /** 备份用：本地图片的内容直接写进去。 */
    fun export(): JSONArray = encode(::pack)

    /** 导入备份：整份覆盖。 */
    fun restore(data: JSONArray?) {
        dir.deleteRecursively()
        save(parse(data ?: JSONArray()))
    }

    private fun keep(path: String): String {
        val f = File(path)
        if (!path.startsWith("/") || !f.isFile || f.parentFile == dir) return path
        dir.mkdirs()
        val copy = File(dir, UUID.randomUUID().toString() + "." + f.extension.ifBlank { "jpg" })
        return runCatching { f.copyTo(copy).path }.getOrDefault(path)
    }

    private fun pack(path: String): String {
        val f = File(path)
        if (!path.startsWith("/") || !f.isFile) return path
        return FILE + f.extension.ifBlank { "jpg" } + ":" + Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
    }

    private fun unpack(value: String): String {
        if (!value.startsWith(FILE)) return value
        val parts = value.removePrefix(FILE).split(':', limit = 2)
        val ext = parts[0].filter { it.isLetterOrDigit() }
        return runCatching {
            dir.mkdirs()
            File(dir, UUID.randomUUID().toString() + "." + ext)
                .apply { writeBytes(Base64.decode(parts[1], Base64.NO_WRAP)) }.path
        }.getOrDefault("")
    }

    private fun encode(image: (String) -> String): JSONArray = JSONArray().also { a ->
        state.value.forEach {
            a.put(
                JSONObject().put("id", it.id).put("source", it.source).put("author", it.author)
                    .put("text", it.text).put("time", it.time).put("chatId", it.chatId)
                    .put("postId", it.postId).put("body", it.body).put("images", JSONArray(it.images.map(image)))
                    .put("hidden", it.hidden).put("likes", JSONArray(it.likes))
                    .put("comments", JSONArray(it.comments))
            )
        }
    }

    private fun save(list: List<Favorite>) {
        state.value = list
        prefs.edit().putString("items", encode { it }.toString()).apply()
    }

    private fun strings(a: JSONArray?): List<String> =
        if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }

    private fun parse(a: JSONArray): List<Favorite> = (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        Favorite(
            o.getString("id"), o.optString("source"), o.optString("author"), o.optString("text"), o.optLong("time"),
            o.optString("chatId"), o.optString("postId"), o.optString("body"),
            strings(o.optJSONArray("images")).map(::unpack).filter { it.isNotBlank() },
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
