package com.baiyu.phone.domain.forum

import com.baiyu.phone.data.forum.ForumComment
import com.baiyu.phone.data.forum.ForumPost
import com.baiyu.phone.data.forum.ForumStore
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

/** 给小组生成一批帖子和评论。照网页版 generateForumContentWithAPI。 */
class ForumRunner(private val store: ForumStore, private val client: ChatClient) {

    suspend fun generate(groupId: String, cfg: ApiConfig) {
        val group = store.value.value.groups.firstOrNull { it.id == groupId } ?: throw IOException("找不到该小组")
        val world = if (group.worldview.isBlank()) "" else "# 小组专属世界观 (你必须严格遵守)\n${group.worldview}"
        val prompt = """
# 任务
你是一个专业的“论坛内容生成器”。你的任务是为名为“${group.name}”的论坛小组，生成【5条】全新的、有趣的、符合小组主题的帖子，并为每条帖子生成2-3条符合情景的评论。
$world
# 核心规则
1. **主题相关**: 所有帖子的标题、内容和评论都必须与小组主题“${group.name}”高度相关。
2. **分类铁律**: 你【必须】为每一条帖子根据具体内容原创1-2个分类标签，不要使用固定的分类列表。
3. **作者随机**: 每条帖子的作者都必须是你虚构的、符合小组氛围的路人网友。
4. **格式铁律**: 只返回一个JSON数组，包含5个对象: {"author": "昵称", "title": "标题", "content": "正文", "categories": ["分类"], "comments": [{"author": "昵称", "content": "评论"}]}
""".trimIndent()
        val raw = client.complete(cfg, "", listOf("user" to prompt))
        val s = raw.indexOf('[')
        val e = raw.lastIndexOf(']')
        val a = (if (s >= 0 && e > s) runCatching { JSONArray(raw.substring(s, e + 1)) }.getOrNull() else null)
            ?: throw IOException("AI的回复格式不对，请重试")
        val now = System.currentTimeMillis()
        val posts = objects(a).mapIndexedNotNull { i, o ->
            val title = o.optString("title").trim()
            val content = o.optString("content").trim()
            if (title.isEmpty() || content.isEmpty()) return@mapIndexedNotNull null
            val cats = o.optJSONArray("categories")
            ForumPost(
                id = UUID.randomUUID().toString(),
                groupId = groupId,
                author = o.optString("author").ifBlank { "路人" },
                title = title,
                content = content,
                categories = if (cats == null) emptyList() else List(cats.length()) { cats.optString(it) },
                timestamp = now - i,
                comments = objects(o.optJSONArray("comments")).map {
                    ForumComment(
                        UUID.randomUUID().toString(), it.optString("author").ifBlank { "路人" },
                        it.optString("content"), now,
                    )
                },
            )
        }
        if (posts.isEmpty()) throw IOException("AI没有生成有效的帖子")
        store.addPosts(posts)
    }

    private fun objects(a: JSONArray?): List<JSONObject> =
        if (a == null) emptyList() else List(a.length()) { a.optJSONObject(it) }.filterNotNull()
}
