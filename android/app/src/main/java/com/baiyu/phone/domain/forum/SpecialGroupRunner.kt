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

/** 娱乐小组里被讨论的公众人物（角色）：名字、职业、人设摘要。 */
data class PublicFigure(val name: String, val profession: String, val persona: String)

/** 梦角小组、娱乐小组的专用生成。照网页版 generateDreamPost、generateEntertainmentGroupContent。 */
class SpecialGroupRunner(private val store: ForumStore, private val client: ChatClient) {

    /** 娱乐小组：围绕微博热搜（没有热搜就围绕角色的职业人设）一次生成5个路人视角的帖子和评论。 */
    suspend fun generateEntertainment(groupId: String, figures: List<PublicFigure>, hot: List<String>, cfg: ApiConfig) {
        val topics = if (hot.isNotEmpty()) {
            "请围绕以下【当前最新的微博热搜话题】展开讨论：\n" + hot.joinToString("\n") { "- $it" }
        } else {
            "请你根据下方“公众人物列表”中各个角色的【职业和人设】，为他们创造一些符合身份的、可能引发讨论的娱乐新闻或八卦事件作为讨论主题。"
        }
        val list = JSONArray(
            figures.map { JSONObject().put("name", it.name).put("profession", it.profession).put("persona", it.persona) }
        ).toString(2)
        val prompt = """
# 任务
你是一个专业的“豆瓣娱乐小组资深用户模拟器”。你的任务是根据一个热门娱乐主题，生成5个帖子和对应的评论，模拟小组内的真实讨论氛围。

# 当前讨论主题
$topics

# 核心规则
1.  **豆瓣风格铁律**: 所有帖子的标题、内容和评论都【必须】是地道的“豆瓣小组”风格。
2.  **分类铁律**: 你【必须】为每一个帖子，根据其八卦内容，【原创】1-2个高度相关的分类标签。绝对不要使用任何预设列表。例如，如果帖子是关于恋情的，分类可以是 ["恋情瓜"]。
3.  **角色扮演铁律**: 你生成的帖子内容可以【讨论或提及】下方的公众人物，但【不能扮演他们】亲自发帖。所有帖子都必须是路人视角。
4.  **格式铁律**: 你的回复【必须且只能】是一个严格的JSON数组，包含5个帖子对象。每个对象【必须】包含 "author", "title", "content", "categories", 和 "comments" 字段。
    - "categories" 字段【必须】是你为这篇帖子原创的分类数组。

# 公众人物列表 (他们是讨论的对象，但不是发帖人)
$list

# JSON输出格式示例:
[
  {
    "author": "momo",
    "title": "不懂就问，最近那个热搜上的剧真的好看吗？",
    "content": "首页天天刷到，有点好奇但又怕踩雷...",
    "categories": ["新剧讨论"],
    "comments": [
      {"author": "已注销", "content": "不好看，别去。"}
    ]
  }
]
""".trimIndent()
        val raw = client.complete(cfg, "", listOf("user" to prompt))
        val s = raw.indexOf('[')
        val e = raw.lastIndexOf(']')
        val a = (if (s >= 0 && e > s) runCatching { JSONArray(raw.substring(s, e + 1)) }.getOrNull() else null)
            ?: throw IOException("AI返回的数据格式不正确，请重试")
        val now = System.currentTimeMillis()
        val posts = List(a.length()) { a.optJSONObject(it) }.filterNotNull()
            .mapIndexedNotNull { i, o -> post(groupId, o, o.optString("author").ifBlank { "路人" }, now + i) }
        if (posts.isEmpty()) throw IOException("AI没有生成有效的帖子")
        store.addPosts(posts)
    }

    /** 梦角小组：一个角色用第一人称发一条对“我”的爱意或幻想，并带2-3条评论。 */
    suspend fun generateDream(
        groupId: String, charName: String, charPersona: String,
        userName: String, userPersona: String, cfg: ApiConfig,
    ) {
        val prompt = """
# 任务：角色扮演与帖子创作（带评论和分类）
你现在【就是】角色“$charName”。你正在一个名为“梦角小组”的秘密论坛里。
这个小组是你们这些角色，偷偷向彼此炫耀、倾诉对你们的共同爱人——用户“$userName”——的爱意和幻想的地方。

# 核心规则
1.  **第一人称视角**: 你【必须】使用角色“$charName”的第一人称视角来写作帖子正文。
2.  **帖子主题**: 你的帖子内容是你对你的爱人“$userName”的爱意表达或幻想。
3.  **分类铁律**: 你【必须】根据梦境的具体内容，为这篇帖子【原创】1-2个高度相关的分类标签。绝对不要使用任何预设列表。例如，如果内容是甜蜜的日常，分类可以是 ["甜蜜日常"]。
4.  **评论生成**: 在创作完帖子后，你还需要立刻切换到“其他小组成员”的视角，为这篇帖子生成【2-3条】符合情景的评论。
5.  **格式铁律**: 你的回复【必须且只能】是一个严格的JSON对象，包含 "title", "content", "categories", 和 "comments" 字段。

# 你的信息
-   你的名字: $charName
-   你的人设: ${charPersona.ifBlank { "一个普通的角色" }}

# 你的爱人信息
-   爱人的名字: $userName
-   爱人的人设: $userPersona

# JSON输出格式示例:
{
  "title": "关于他睡觉时的小习惯",
  "content": "偷偷告诉你们，${userName}睡觉的时候喜欢抱着枕头的一角...",
  "categories": ["甜蜜日常", "小习惯"],
  "comments": [
    {"author": "路人A", "content": "哇，好甜！"}
  ]
}
""".trimIndent()
        val raw = client.complete(cfg, "", listOf("user" to prompt))
        val s = raw.indexOf('{')
        val e = raw.lastIndexOf('}')
        val o = (if (s >= 0 && e > s) runCatching { JSONObject(raw.substring(s, e + 1)) }.getOrNull() else null)
            ?: throw IOException("AI返回的数据格式不正确，请重试")
        val p = post(groupId, o, charName, System.currentTimeMillis())
            ?: throw IOException("AI返回的数据格式不正确，请重试")
        store.addPosts(listOf(p))
    }

    private fun post(groupId: String, o: JSONObject, author: String, time: Long): ForumPost? {
        val title = o.optString("title").trim()
        val content = o.optString("content").trim()
        if (title.isEmpty() || content.isEmpty()) return null
        val cats = o.optJSONArray("categories")
        val cm = o.optJSONArray("comments")
        return ForumPost(
            id = UUID.randomUUID().toString(),
            groupId = groupId,
            author = author,
            title = title,
            content = content,
            categories = if (cats == null) emptyList() else List(cats.length()) { cats.optString(it) }.filter { it.isNotBlank() },
            timestamp = time,
            comments = if (cm == null) emptyList() else List(cm.length()) { cm.optJSONObject(it) }.filterNotNull().mapIndexedNotNull { i, c ->
                val text = c.optString("content").trim()
                if (text.isEmpty()) null else ForumComment(UUID.randomUUID().toString(), c.optString("author").ifBlank { "路人" }, text, time + i + 1)
            },
        )
    }
}
