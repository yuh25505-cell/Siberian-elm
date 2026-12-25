package com.baiyu.phone.data.forum

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

data class ForumComment(val id: String, val author: String, val content: String, val timestamp: Long)

/** seriesId 不为空就是长篇连载的某一章（chapterIndex 是第几章）。 */
data class ForumPost(
    val id: String,
    val groupId: String,
    val author: String,
    val title: String,
    val content: String,
    val categories: List<String>,
    val timestamp: Long,
    val comments: List<ForumComment> = emptyList(),
    val seriesId: String = "",
    val chapterIndex: Int = 0,
)

/** 小组；icon 是图片网址或表情符号，可以留空。 */
data class ForumGroup(
    val id: String,
    val name: String,
    val description: String = "",
    val icon: String = "",
    val worldview: String = "",
    val categories: List<String> = emptyList(),
)

/** 同人长篇连载。followedAt 为 0 表示没追更（没进书架）。 */
data class ForumSeries(
    val id: String,
    val groupId: String,
    val title: String,
    val nameA: String,
    val nameB: String,
    val personaA: String,
    val personaB: String,
    val worldview: String,
    val type: String,
    val style: String,
    val wordCount: String,
    val author: String,
    val createdAt: Long,
    val updatedAt: Long,
    val lastChapterIndex: Int = 1,
    val isFinished: Boolean = false,
    val followedAt: Long = 0L,
) {
    val isFollowed get() = followedAt > 0L
    val pairing get() = "${nameA}x$nameB"
}

data class ForumChapter(
    val id: String,
    val seriesId: String,
    val index: Int,
    val title: String,
    val summary: String,
    val content: String,
    val createdAt: Long,
    val postId: String,
)

/** 同人创作的一套预设。 */
data class FanficPreset(
    val name: String,
    val char1: String,
    val char2: String,
    val wordCount: String,
    val type: String,
    val style: String,
    val worldview: String,
)

data class ForumState(
    val groups: List<ForumGroup> = emptyList(),
    val posts: List<ForumPost> = emptyList(),
    val series: List<ForumSeries> = emptyList(),
    val chapters: List<ForumChapter> = emptyList(),
    val presets: List<FanficPreset> = emptyList(),
)

/** 论坛的全部数据。备份时跟设置一起进出。全应用只用一份，用 get 取。 */
class ForumStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("forum", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<ForumState> = state

    /** 有同编号的小组就替换，没有就新增。 */
    fun saveGroup(g: ForumGroup) {
        val s = state.value
        val groups = if (s.groups.any { it.id == g.id }) s.groups.map { if (it.id == g.id) g else it } else s.groups + g
        save(s.copy(groups = groups))
    }

    fun deleteGroup(id: String) {
        val s = state.value
        val gone = s.series.filter { it.groupId == id }.map { it.id }.toSet()
        save(
            s.copy(
                groups = s.groups.filter { it.id != id },
                posts = s.posts.filter { it.groupId != id },
                series = s.series.filter { it.groupId != id },
                chapters = s.chapters.filter { it.seriesId !in gone },
            )
        )
    }

    fun addPosts(list: List<ForumPost>) = save(state.value.copy(posts = list + state.value.posts))

    fun deletePost(id: String) = save(state.value.copy(posts = state.value.posts.filter { it.id != id }))

    fun addComments(postId: String, list: List<ForumComment>) = save(
        state.value.copy(posts = state.value.posts.map { if (it.id == postId) it.copy(comments = it.comments + list) else it })
    )

    /** 写好一章：连载记录（有就替换，没有就新增）、章节、章节帖子一起存。 */
    fun addChapter(series: ForumSeries, chapter: ForumChapter, post: ForumPost) {
        val s = state.value
        val all = if (s.series.any { it.id == series.id }) s.series.map { if (it.id == series.id) series else it } else s.series + series
        save(s.copy(series = all, chapters = s.chapters + chapter, posts = listOf(post) + s.posts))
    }

    /** 追更：加入书架。 */
    fun follow(seriesId: String) = save(
        state.value.copy(series = state.value.series.map { if (it.id == seriesId) it.copy(followedAt = System.currentTimeMillis()) else it })
    )

    fun addPreset(p: FanficPreset) = save(state.value.copy(presets = state.value.presets + p))

    fun deletePreset(index: Int) = save(state.value.copy(presets = state.value.presets.filterIndexed { i, _ -> i != index }))

    fun export(): JSONObject = encode(state.value)

    /** 导入备份覆盖：备份里没有就清空。 */
    fun restore(o: JSONObject?) = save(if (o == null) ForumState() else decode(o))

    private fun save(s: ForumState) {
        state.value = s
        prefs.edit().putString("data", encode(s).toString()).apply()
    }

    private fun read(): ForumState {
        val raw = prefs.getString("data", null) ?: return ForumState()
        return runCatching { decode(JSONObject(raw)) }.getOrDefault(ForumState())
    }

    private fun encode(s: ForumState): JSONObject {
        val groups = s.groups.map {
            JSONObject().put("id", it.id).put("name", it.name).put("description", it.description)
                .put("icon", it.icon).put("worldview", it.worldview).put("categories", JSONArray(it.categories))
        }
        val posts = s.posts.map { p ->
            val comments = p.comments.map {
                JSONObject().put("id", it.id).put("author", it.author).put("content", it.content).put("timestamp", it.timestamp)
            }
            JSONObject().put("id", p.id).put("groupId", p.groupId).put("author", p.author).put("title", p.title)
                .put("content", p.content).put("categories", JSONArray(p.categories))
                .put("timestamp", p.timestamp).put("comments", JSONArray(comments))
                .put("seriesId", p.seriesId).put("chapterIndex", p.chapterIndex)
        }
        val series = s.series.map {
            JSONObject().put("id", it.id).put("groupId", it.groupId).put("title", it.title)
                .put("nameA", it.nameA).put("nameB", it.nameB).put("personaA", it.personaA).put("personaB", it.personaB)
                .put("worldview", it.worldview).put("type", it.type).put("style", it.style).put("wordCount", it.wordCount)
                .put("author", it.author).put("createdAt", it.createdAt).put("updatedAt", it.updatedAt)
                .put("lastChapterIndex", it.lastChapterIndex).put("isFinished", it.isFinished).put("followedAt", it.followedAt)
        }
        val chapters = s.chapters.map {
            JSONObject().put("id", it.id).put("seriesId", it.seriesId).put("index", it.index).put("title", it.title)
                .put("summary", it.summary).put("content", it.content).put("createdAt", it.createdAt).put("postId", it.postId)
        }
        val presets = s.presets.map {
            JSONObject().put("name", it.name).put("char1", it.char1).put("char2", it.char2).put("wordCount", it.wordCount)
                .put("type", it.type).put("style", it.style).put("worldview", it.worldview)
        }
        return JSONObject().put("groups", JSONArray(groups)).put("posts", JSONArray(posts))
            .put("series", JSONArray(series)).put("chapters", JSONArray(chapters)).put("presets", JSONArray(presets))
    }

    private fun decode(o: JSONObject) = ForumState(
        objects(o.optJSONArray("groups")).map {
            ForumGroup(
                it.optString("id"), it.optString("name"), it.optString("description"),
                it.optString("icon"), it.optString("worldview"), strings(it.optJSONArray("categories")),
            )
        },
        objects(o.optJSONArray("posts")).map { p ->
            ForumPost(
                p.optString("id"), p.optString("groupId"), p.optString("author"), p.optString("title"),
                p.optString("content"), strings(p.optJSONArray("categories")), p.optLong("timestamp"),
                objects(p.optJSONArray("comments")).map {
                    ForumComment(it.optString("id"), it.optString("author"), it.optString("content"), it.optLong("timestamp"))
                },
                p.optString("seriesId"), p.optInt("chapterIndex"),
            )
        },
        objects(o.optJSONArray("series")).map {
            ForumSeries(
                it.optString("id"), it.optString("groupId"), it.optString("title"), it.optString("nameA"), it.optString("nameB"),
                it.optString("personaA"), it.optString("personaB"), it.optString("worldview"), it.optString("type"),
                it.optString("style"), it.optString("wordCount"), it.optString("author"), it.optLong("createdAt"),
                it.optLong("updatedAt"), it.optInt("lastChapterIndex", 1), it.optBoolean("isFinished"), it.optLong("followedAt"),
            )
        },
        objects(o.optJSONArray("chapters")).map {
            ForumChapter(
                it.optString("id"), it.optString("seriesId"), it.optInt("index"), it.optString("title"),
                it.optString("summary"), it.optString("content"), it.optLong("createdAt"), it.optString("postId"),
            )
        },
        objects(o.optJSONArray("presets")).map {
            FanficPreset(
                it.optString("name"), it.optString("char1"), it.optString("char2"), it.optString("wordCount"),
                it.optString("type"), it.optString("style"), it.optString("worldview"),
            )
        },
    )

    private fun objects(a: JSONArray?) = if (a == null) emptyList() else List(a.length()) { a.getJSONObject(it) }

    private fun strings(a: JSONArray?) = if (a == null) emptyList() else List(a.length()) { a.optString(it) }

    companion object {
        @Volatile
        private var instance: ForumStore? = null

        fun get(ctx: Context): ForumStore = instance ?: synchronized(this) {
            instance ?: ForumStore(ctx.applicationContext).also { instance = it }
        }
    }
}
