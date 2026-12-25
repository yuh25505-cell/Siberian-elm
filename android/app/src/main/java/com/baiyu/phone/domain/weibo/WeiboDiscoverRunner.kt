package com.baiyu.phone.domain.weibo

import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.data.weibo.FeedComment
import com.baiyu.phone.data.weibo.FeedPost
import com.baiyu.phone.data.weibo.HotItem
import com.baiyu.phone.data.weibo.WeiboStore
import com.baiyu.phone.domain.NpcCodec
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * 广场和热搜：让AI一次生成一批热搜话题、广场帖子、某个话题下的帖子。照网页版做。
 * targets：null = 所有角色，空列表 = 不涉及角色，其它 = 指定的角色编号。
 */
class WeiboDiscoverRunner(
    private val db: AppDatabase,
    private val store: WeiboStore,
    private val client: ChatClient,
) {
    private val noLove = """
# 【【【绝对禁止事项：这是必须遵守的最高指令】】】
1.  你的所有创作内容，包括帖子、评论、故事等，【绝对禁止】将任意两个AI角色（即除了用户之外的角色）描绘成情侣关系、进行恋爱互动或存在任何形式的暧昧情感。
2.  AI角色之间的关系只能是朋友、同事、对手、家人等，但【绝不能】是恋人。
3.  AI角色唯一可以产生恋爱关系的对象是【用户】。违反此规则将导致生成失败。
""".trimIndent()

    private suspend fun figures(targets: List<String>?, withWeibo: Boolean): List<Pair<String, JSONObject>> {
        val all = db.characterDao().list().filter { !it.isGroup }
        val chosen: List<CharacterEntity> = when {
            targets == null -> all
            else -> all.filter { it.id in targets }
        }
        return chosen.map {
            val o = JSONObject().put("name", it.name).put("persona", it.aiPersona.take(150) + "...")
            if (withWeibo) {
                val role = store.value.value.roles[it.id]
                o.put("weibo_profession", role?.profession.orEmpty().ifBlank { "未设定" })
                    .put("weibo_instruction", role?.instruction.orEmpty().ifBlank { "无" })
            }
            it.name to o
        }
    }

    private fun jsonList(list: List<Pair<String, JSONObject>>) =
        JSONArray(list.map { it.second }).toString(2)

    /** 生成热搜榜，再围绕热搜生成广场（和网页版一样一起生成）。热搜存下后广场失败也不会丢。 */
    suspend fun hotAndPlaza(targets: List<String>?, cfg: ApiConfig) {
        val people = figures(targets, false)
        var task = "你的任务是根据下方提供的“核心参考人物”信息，为他们量身打造一个包含10个热搜话题的榜单。"
        if (targets != null && targets.isEmpty()) {
            task = "你的任务是虚构一个真实感的微博热搜榜单。话题应包含社会新闻、娱乐八卦、科技数码、生活百科等，无需涉及特定角色。"
        } else if (targets != null && people.size == 1) {
            task = "你的任务是只为下方唯一的“核心参考人物”【${people[0].first}】，量身打造一个包含10个热搜话题的榜单。所有话题【必须】与Ta强相关。"
        }
        val context = if (people.isNotEmpty())
            "# 核心参考人物 (你必须围绕他们生成热搜)\n${jsonList(people)}"
        else "当前没有特定的公众人物，请自由发挥，生成具有真实感的社会热点事件。"

        val prompt = """
# 任务
你是一个专业的“微博热搜榜单生成器”。$task
$noLove
# 核心规则
1.  **强相关性**: 如果提供了“核心参考人物”，生成的话题【必须】与他们的身份、职业、人设高度相关。
2.  **【【【严禁杜撰】】】**: 绝对禁止为列表中的人物【凭空捏造】他们人设中没有的职业、身份或背景。
3.  **真实感与多样性**: 
    - 如果有核心人物，可以混合2-3个与他们无关的社会化虚拟热点。
    - 如果没有核心人物，请生成10个完全不同的、涵盖娱乐、民生、科技等领域的虚拟热点。
4.  **格式铁律**: 你的回复【必须且只能】是一个严格的JSON数组，数组中包含10个对象。每个对象【必须】包含以下三个字段:
    -   "topic": (字符串) 热搜的话题，必须用"#"符号包裹。
    -   "heat": (字符串) 热度值，例如 "345.6万"。
    -   "tag": (字符串) 一个标签，必须从 "热"、"新"、"荐" 中选择一个。
$context
""".trimIndent()

        val raw = client.complete(cfg, "", listOf("user" to prompt))
        val hot = WeiboJson.array(raw, "hot_searches").mapNotNull { o ->
            val topic = o.optString("topic").trim()
            if (topic.isEmpty()) null else HotItem(
                topic,
                o.optString("heat").trim(),
                o.optString("tag").trim().let { if (it in listOf("热", "新", "荐")) it else "荐" },
            )
        }
        if (hot.isEmpty()) throw IOException("AI没有生成有效的热搜")
        store.setHot(hot)
        plaza(targets, hot, cfg)
    }

    /** 生成广场。hot 不为空时围绕这些话题，否则随机生成日常内容。 */
    suspend fun plaza(targets: List<String>?, hot: List<HotItem>?, cfg: ApiConfig) {
        val people = figures(targets, true)
        var task = "你的任务是模拟一个真实的社交媒体广场，生成10条由不同路人发布的微博帖子。"
        if (targets != null && targets.isEmpty()) {
            task = "你的任务是模拟一个真实的社交媒体广场，生成10条完全由虚构的路人、大V或官方号发布的微博帖子，内容不需要涉及任何特定角色。"
        } else if (targets != null && people.isNotEmpty()) {
            task = "你的任务是模拟一个真实的社交媒体广场，生成10条与角色 ${people.joinToString("、") { "“${it.first}”" }} 相关的、由不同路人发布的微博帖子。"
        }
        val context = if (people.isNotEmpty())
            "# 核心参考人物 (你生成的内容【必须】围绕他们展开)\n${jsonList(people)}" else ""
        val topics = if (!hot.isNullOrEmpty())
            "请围绕以下热门话题生成内容：${hot.joinToString("、 ") { it.topic }}" else "请随机生成一些生活化的日常内容。"

        val prompt = """
# 任务
你是一个“微博广场内容生成器”。$task
$noLove
# 核心规则
1.  **身份**: 发帖者都是普通人，昵称要生活化。
2.  **内容**: 帖子内容应是生活化的日常。$topics
3.  **热度**: 赞和评论数可高可低，模拟真实世界的随机性。
4.  **【【【严禁杜撰】】】**: 如果你生成的内容提到了上方“核心参考人物”列表中的任何角色，你【绝对禁止】为他们【凭空捏造】人设中没有的职业、身份或背景。你只能根据提供的人设进行合理发挥。
5.  **格式铁律**: 你的回复【必须且只能】是一个严格的JSON数组，包含10个微博对象。每个对象包含 author, content, likes, comments, comments_list 字段。
    - "comments_list": (数组) 包含2-5条评论对象的数组，每个对象格式为 {"author": "评论者昵称", "text": "评论内容"}。
$context
""".trimIndent()

        val posts = feed(client.complete(cfg, "", listOf("user" to prompt)))
        if (posts.isEmpty()) throw IOException("AI没有生成有效的广场内容")
        store.setPlaza(posts)
    }

    /** 生成某个热搜话题下的帖子并存起来，下次打开直接显示。 */
    suspend fun topicFeed(topic: String, cfg: ApiConfig) {
        val people = figures(null, false).map { (name, o) ->
            name to JSONObject().put("name", name).put("persona", o.optString("persona").removeSuffix("...").take(100))
        }
        val npcs = db.characterDao().list().filter { !it.isGroup }
            .flatMap { NpcCodec.decode(it.groupMeta) }
            .map { it.name to JSONObject().put("name", it.name).put("persona", it.persona.take(100)) }
        val prompt = """
# 任务
你是一个“微博内容生成器”。你的任务是围绕一个给定的热搜话题，生成一批相关的微博帖子。

# 当前热搜话题
**$topic**
$noLove

# 核心规则
1.  **数量**: 生成 5 到 10 条微博。
2.  **相关性**: 所有微博内容【必须】与话题 **"$topic"** 强相关，并且【必须】在内容中包含 **$topic** 这个话题标签。
3.  **高热度**: 生成的微博必须看起来像是热搜里的内容，所以它们的 "likes" (点赞数) 和 "comments" (评论数) 【必须】非常高。点赞数应在 10000 到 500000 之间，评论数应在 800 到 20000 之间。
4.  **评论生成**: 为每条微博生成 8 到 10 条真实感的路人评论。评论内容应与微博内容相关，风格多样。
5.  **作者多样性**: 微博的作者可以是下方“可用人物列表”中的角色，也可以是你虚构的路人、大V或官方媒体。如果让列表中的角色发言，内容必须符合他的人设。
6.  **格式铁律**: 你的回复【必须且只能】是一个严格的JSON数组，数组中包含多条微博对象。每个对象【必须】包含以下字段:
    -   "author": (字符串) 作者昵称。
    -   "content": (字符串) 微博正文，必须包含话题标签 $topic。
    -   "likes": (数字) 10000到500000之间的随机高赞数。
    -   "comments": (数字) 800到20000之间的随机高评论数。
    -   "comments_list": (数组) 包含8-10个评论对象的数组，每个对象格式为 {"author": "评论者昵称", "text": "评论内容"}。

# 可用人物列表 (你可以让他们发言)
${jsonList(people + npcs)}
""".trimIndent()

        val posts = feed(client.complete(cfg, "", listOf("user" to prompt)))
        if (posts.isEmpty()) throw IOException("AI没有生成有效的内容")
        store.setTopicFeed(topic, posts)
    }

    private fun feed(raw: String): List<FeedPost> = WeiboJson.array(raw, "posts").mapNotNull { o ->
        val content = o.optString("content").trim()
        if (content.isEmpty()) return@mapNotNull null
        val list = o.optJSONArray("comments_list") ?: JSONArray()
        FeedPost(
            author = o.optString("author").trim().ifEmpty { "匿名用户" },
            content = content,
            likes = o.optInt("likes"),
            comments = o.optInt("comments"),
            list = List(list.length()) { list.optJSONObject(it) }.filterNotNull().mapNotNull {
                val text = it.optString("text").trim()
                if (text.isEmpty()) null else FeedComment(it.optString("author").trim().ifEmpty { "匿名用户" }, text)
            },
        )
    }
}
