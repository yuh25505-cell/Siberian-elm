package com.baiyu.phone.domain.forum

import com.baiyu.phone.data.forum.ForumChapter
import com.baiyu.phone.data.forum.ForumComment
import com.baiyu.phone.data.forum.ForumPost
import com.baiyu.phone.data.forum.ForumSeries
import com.baiyu.phone.data.forum.ForumStore
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

/** 同人文的创作要求。人设是角色设定里的“人设”文字。long 为真就是开长篇连载。 */
data class FanficRequest(
    val nameA: String,
    val personaA: String,
    val nameB: String,
    val personaB: String,
    val wordCount: String,
    val type: String,
    val style: String,
    val worldview: String,
    val long: Boolean = false,
)

/** 同人文小组的创作：短篇一次三篇；长篇先开坑写第一章，追更时续写下一章。照网页版 generateFanfic 系列。 */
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
                comments = comments(o.optJSONArray("comments"), now + i + 1, "匿名"),
            )
        }
        if (posts.isEmpty()) throw IOException("AI没有写出有效的故事")
        store.addPosts(posts)
    }

    /** 长篇开坑：写第一章，建连载、章节、章节帖子。 */
    suspend fun startLong(groupId: String, r: FanficRequest, cfg: ApiConfig) {
        if (store.value.value.groups.none { it.id == groupId }) throw IOException("找不到该小组")
        if (r.nameA == r.nameB) throw IOException("请选择两个不同的角色")
        val extra = buildString {
            if (r.type.isNotBlank()) append("- 题材/类型：${r.type}\n")
            if (r.style.isNotBlank()) append("- 文风/写作规范：${r.style}\n")
            if (r.worldview.isNotBlank()) append("- 世界观/剧情设定：${r.worldview}\n")
        }.ifBlank { "- 自由发挥，但保持连载节奏，注意人物成长与悬念。\n" }
        val length = if (r.wordCount.isNotBlank()) "第一章的长度尽量接近【${r.wordCount}】，允许略有浮动。" else "第一章至少1200字，并埋下后续伏笔。"
        val prompt = """
你是一位专业的同人连载作者。请为角色A和角色B创作一部【长篇连载】，先写出完整的第一章，并给出简短摘要，方便后续续写。

# 角色与人设
- 角色A (${r.nameA}): ${r.personaA.ifBlank { "一个普通人" }}
- 角色B (${r.nameB}): ${r.personaB.ifBlank { "一个普通人" }}

# 写作要求
$extra- $length
- 第一章需要有清晰的开篇冲突或吸引点，同时保留未解的线索。
- 评论：为本章生成 5-8 条读者评论/弹幕，语言自然有代入感。

# 输出格式 (严格JSON对象，务必包含 5-8 条评论)
{
  "seriesTitle": "连载主标题",
  "chapterTitle": "第一章标题",
  "chapterSummary": "用3-5句概括本章，供后续追更时提供给AI作为摘要",
  "chapterContent": "第一章正文",
  "categories": ["标签1","标签2"],
  "comments": [
    {"author": "读者A", "content": "短评或弹幕"}
  ]
}

请仅输出纯净的JSON对象，不要添加额外说明。
""".trimIndent()
        val p = parseObject(client.complete(cfg, "", listOf("user" to prompt)))
        val title = p.optString("seriesTitle").ifBlank { "${r.nameA}x${r.nameB}的连载" }
        val chapterTitle = p.optString("chapterTitle").ifBlank { "第一章" }
        val content = content(p) ?: throw IOException("这一章的正文生成失败，请重试")
        val now = System.currentTimeMillis()
        val author = listOf("隔壁文手", "星河写手", "匿名太太", "笔名未定", "拾字人").random()
        val series = ForumSeries(
            id = UUID.randomUUID().toString(), groupId = groupId, title = title,
            nameA = r.nameA, nameB = r.nameB, personaA = r.personaA, personaB = r.personaB,
            worldview = r.worldview, type = r.type, style = r.style, wordCount = r.wordCount,
            author = author, createdAt = now, updatedAt = now, lastChapterIndex = 1,
        )
        saveChapter(series, 1, chapterTitle, p, content, listOf("长篇", "连载"), "【连载】$title - $chapterTitle", now)
    }

    /** 追更：续写下一章。同一时间只写一章。 */
    suspend fun nextChapter(seriesId: String, cfg: ApiConfig) {
        val series = store.value.value.series.firstOrNull { it.id == seriesId } ?: throw IOException("未找到对应的连载")
        val chapters = store.value.value.chapters.filter { it.seriesId == seriesId }.sortedBy { it.index }
        val last = chapters.lastOrNull() ?: throw IOException("还没有章节可以续写")
        if (series.isFinished) throw IOException("《${series.title}》已标记完结，不能继续追更")
        synchronized(ongoing) {
            if (!ongoing.add(seriesId)) throw IOException("上一章还在生成中，请稍等")
        }
        try {
            val next = maxOf(series.lastChapterIndex, last.index) + 1
            val summaries = chapters.joinToString("\n") {
                "第${it.index}章《${it.title}》：${it.summary.ifBlank { it.content.take(120).ifBlank { "（暂无摘要）" } }}"
            }
            val length = if (series.wordCount.isNotBlank()) "本章的篇幅尽量接近【${series.wordCount}】。" else "本章不少于1000字。"
            val prompt = """
你是连载小说作者，请继续创作《${series.title}》的第${next}章。

# 角色与人设
- 角色A (${series.nameA}): ${series.personaA.ifBlank { "一个普通人" }}
- 角色B (${series.nameB}): ${series.personaB.ifBlank { "一个普通人" }}

# 写作要求
- 题材/类型: ${series.type.ifBlank { "沿用前文" }}
- 文风: ${series.style.ifBlank { "保持前文一致" }}
- 世界观/剧情设定: ${series.worldview.ifBlank { "沿用既定设定" }}
- $length
- 评论：为本章生成 5-8 条读者评论/弹幕，语言自然有代入感。
- 完结判断：如果本章已经收束主要矛盾、故事完结，请将 isFinished 设为 true；否则为 false，并继续保留可追更的悬念。

# 已发布章节摘要 (供你掌握主线)
$summaries

# 上一章全文 (供衔接)
${last.content}

# 输出格式 (严格JSON对象，包含 5-8 条评论，并用 isFinished 标记是否完结)
{
  "chapterTitle": "第${next}章 标题",
  "chapterSummary": "本章摘要，3-5句",
  "chapterContent": "完整正文",
  "categories": ["标签1","标签2"],
  "comments": [
    {"author": "读者A", "content": "弹幕或短评"}
  ],
  "isFinished": false
}
仅输出JSON。
""".trimIndent()
            val p = parseObject(client.complete(cfg, "", listOf("user" to prompt)))
            val chapterTitle = p.optString("chapterTitle").ifBlank { "第${next}章" }
            val content = content(p) ?: throw IOException("本章生成失败，请重试")
            val now = System.currentTimeMillis()
            val shown = chapterTitle.replace(Regex("^第\\d+章\\s*"), "")
            val updated = series.copy(updatedAt = now, lastChapterIndex = next, isFinished = p.optBoolean("isFinished"))
            saveChapter(updated, next, chapterTitle, p, content, listOf("长篇", "连载", "追更"), "【连载】${series.title} - 第${next}章 $shown", now)
        } finally {
            synchronized(ongoing) { ongoing.remove(seriesId) }
        }
    }

    private fun saveChapter(
        series: ForumSeries, index: Int, chapterTitle: String, p: JSONObject, content: String,
        baseTags: List<String>, postTitle: String, now: Long,
    ) {
        val tags = (baseTags + strings(p.optJSONArray("categories")).filter { it.isNotBlank() }).distinct()
        val postId = UUID.randomUUID().toString()
        val post = ForumPost(
            id = postId, groupId = series.groupId, author = series.author, title = postTitle, content = content,
            categories = tags, timestamp = now, comments = comments(p.optJSONArray("comments"), now + 1, "路人"),
            seriesId = series.id, chapterIndex = index,
        )
        val chapter = ForumChapter(
            UUID.randomUUID().toString(), series.id, index, chapterTitle, p.optString("chapterSummary"), content, now, postId,
        )
        store.addChapter(series, chapter, post)
    }

    private fun parseObject(raw: String): JSONObject {
        val s = raw.indexOf('{')
        val e = raw.lastIndexOf('}')
        return (if (s >= 0 && e > s) runCatching { JSONObject(raw.substring(s, e + 1)) }.getOrNull() else null)
            ?: throw IOException("AI返回了无效的格式，请重试")
    }

    private fun content(p: JSONObject): String? =
        listOf("chapterContent", "story", "content").map { p.optString(it).trim() }.firstOrNull { it.isNotEmpty() }

    private fun comments(a: JSONArray?, from: Long, fallback: String): List<ForumComment> =
        objects(a).mapIndexedNotNull { i, c ->
            val text = c.optString("content").trim()
            if (text.isEmpty()) null else ForumComment(UUID.randomUUID().toString(), c.optString("author").ifBlank { fallback }, text, from + i)
        }

    private fun objects(a: JSONArray?): List<JSONObject> =
        if (a == null) emptyList() else List(a.length()) { a.optJSONObject(it) }.filterNotNull()

    private fun strings(a: JSONArray?): List<String> = if (a == null) emptyList() else List(a.length()) { a.optString(it) }

    private companion object {
        val ongoing = mutableSetOf<String>()
    }
}
