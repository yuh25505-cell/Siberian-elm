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

/** 同人文的创作要求。人设是角色设定里的“人设”文字。 */
data class FanficRequest(
    val nameA: String,
    val personaA: String,
    val nameB: String,
    val personaB: String,
    val wordCount: String,
    val type: String,
    val style: String,
    val worldview: String,
)

/** 同人文小组的短篇生成：一次三篇，每篇带分类和读者评论。照网页版 generateFanfic 的短篇部分。 */
class FanficRunner(private val store: ForumStore, private val client: ChatClient) {

    suspend fun generateShort(groupId: String, r: FanficRequest, cfg: ApiConfig) {
        if (store.value.value.groups.none { it.id == groupId }) throw IOException("找不到该小组")
        if (r.nameA == r.nameB) throw IOException("请选择两个不同的角色")
        val extra = buildString {
            if (r.type.isNotBlank()) append("\n**【题材类型要求】**: 文章必须属于【${r.type}】题材。")
            if (r.style.isNotBlank()) append("\n**【文风/写作规范】**: 请严格模仿【${r.style}】的笔触和叙事风格。")
            if (r.worldview.isNotBlank()) append("\n**【剧情/世界观设定】**: ${r.worldview}")
        }
        val length = if (r.wordCount.isNotBlank()) "每篇故事字数需接近【${r.wordCount}】。" else "每篇故事不少于800字。"
        val prompt = """
你是一位专业的同人文写手。请根据以下要求，创作【三篇】关于角色A和角色B的同人故事。

# 角色信息
- 角色A (${r.nameA}): ${r.personaA.ifBlank { "一个普通人" }}
- 角色B (${r.nameB}): ${r.personaB.ifBlank { "一个普通人" }}

# 核心创作指令
$extra
$length

# 任务要求
1. **创作三篇故事**: 必须符合上述的题材类型和文风规范。
2. **原创分类**: 为每篇故事打上1-2个标签（例如：${r.type.ifBlank { "甜文" }}）。
3. **生成评论**: 为每篇故事模拟3-5条读者评论。
4. **JSON格式**: 你的回复【必须且只能】是一个纯净的JSON数组。

# JSON结构
[
  {
    "title": "故事标题1",
    "story": "故事内容1...",
    "categories": ["分类1", "分类2"],
    "comments": [
      {"author": "读者A", "content": "评论内容A..."}
    ]
  }
]
""".trimIndent()
        val raw = client.complete(cfg, "", listOf("user" to prompt))
        val s = raw.indexOf('[')
        val e = raw.lastIndexOf(']')
        val a = (if (s >= 0 && e > s) runCatching { JSONArray(raw.substring(s, e + 1)) }.getOrNull() else null)
            ?: throw IOException("AI返回了无效的格式，请重试")
        val authors = listOf("为爱发电的太太", "圈地自萌", "CP是真的", "嗑拉了", "咕咕咕")
        val now = System.currentTimeMillis()
        val posts = List(a.length()) { a.optJSONObject(it) }.filterNotNull().mapIndexedNotNull { i, o ->
            val story = o.optString("story").trim()
            if (story.isEmpty()) return@mapIndexedNotNull null
            val cats = strings(o.optJSONArray("categories")).filter { it.isNotBlank() }
            ForumPost(
                id = UUID.randomUUID().toString(),
                groupId = groupId,
                author = authors.random(),
                title = "【${r.nameA}x${r.nameB}】${o.optString("title").ifBlank { "无题" }}",
                content = story,
                categories = if ("短篇" in cats) cats else listOf("短篇") + cats,
                timestamp = now + i,
                comments = objects(o.optJSONArray("comments")).mapIndexedNotNull { j, c ->
                    val text = c.optString("content").trim()
                    if (text.isEmpty()) null
                    else ForumComment(UUID.randomUUID().toString(), c.optString("author").ifBlank { "匿名" }, text, now + i + j + 1)
                },
            )
        }
        if (posts.isEmpty()) throw IOException("AI没有写出有效的故事")
        store.addPosts(posts)
    }

    private fun objects(a: JSONArray?): List<JSONObject> =
        if (a == null) emptyList() else List(a.length()) { a.optJSONObject(it) }.filterNotNull()

    private fun strings(a: JSONArray?): List<String> = if (a == null) emptyList() else List(a.length()) { a.optString(it) }
}
