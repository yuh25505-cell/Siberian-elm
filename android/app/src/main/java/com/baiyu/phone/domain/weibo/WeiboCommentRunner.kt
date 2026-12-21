package com.baiyu.phone.domain.weibo

import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.data.weibo.WeiboComment
import com.baiyu.phone.data.weibo.WeiboStore
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

/** 微博“生成评论”：让AI扮演网友，给一条微博写一批评论。照网页版 generateWeiboComments 做。 */
class WeiboCommentRunner(
    private val db: AppDatabase,
    private val store: WeiboStore,
    private val client: ChatClient,
) {

    /** 返回新增的评论条数，0 表示AI没给出有效评论；接口出错会抛出异常。 */
    suspend fun generate(postId: Long, cfg: ApiConfig): Int {
        val state = store.value.value
        val post = state.posts.firstOrNull { it.id == postId } ?: throw IOException("找不到这条微博")
        val profile = state.profile
        val myName = profile.nickname.ifBlank { "我" }
        val chars = db.characterDao().list().filter { !it.isGroup }

        val authorName: String
        var authorPersona = "一个普通用户。"
        var authorProfession = "未设定"
        if (post.authorId == "user") {
            authorName = myName
            authorPersona = profile.userPersona.ifBlank { "一个普通的微博用户。" }
            authorProfession = profile.userProfession.ifBlank { profile.profession }.ifBlank { "未设定" }
        } else {
            authorName = post.authorNickname
            chars.firstOrNull { it.id == post.authorId }?.let {
                authorPersona = it.aiPersona.ifBlank { "无" }
            }
        }

        val postContent = post.content.take(200)
        val existing = post.comments.takeLast(5).joinToString("\n") { "${it.authorNickname}: ${it.text}" }

        val imageContext = when {
            post.imageUrl.isNotBlank() && post.imageDescription.isNotBlank() ->
                "\n- **图片内容**: 这条微博配有一张图片，描述为：“${post.imageDescription}”"
            post.postType == "text_image" && post.hiddenContent.isNotBlank() ->
                "\n- **图片内容**: 这是一张文字图，上面的内容是：“${post.hiddenContent}”"
            else -> ""
        }

        val personas = linkedMapOf(authorName to "[职业: $authorProfession] [人设: ${authorPersona.take(400)}]")
        post.comments.forEach { c ->
            if (c.authorNickname in personas) return@forEach
            chars.firstOrNull { it.name == c.authorNickname }?.let {
                personas[c.authorNickname] = "[职业: 未设定] [人设: ${it.aiPersona.ifBlank { "无" }.take(200)}]"
            }
        }
        val personaText = if (personas.isEmpty()) "" else
            "\n# 评论区已有角色人设 (供你回复时参考)\n" +
                personas.entries.joinToString("") { "- **${it.key}**: ${it.value}\n" }

        val prompt = """
# 任务
你是一个专业的“社交媒体模拟器”。你的任务是根据一个特定角色的“人设”，为他/她发布的一条微博生成一批真实的、符合情景的网友评论。

# 微博情景
- **作者**: $authorName
- **微博文字**: ${postContent.ifBlank { "(该微博没有配文)" }}
$imageContext
- **已有评论 (你可以回复他们)**:
${existing.ifBlank { "(暂无评论)" }}

$personaText

# 【【【评论生成核心规则】】】
1.  **【【【回复禁令】】】**: 绝对禁止回复昵称为“**$myName**”的任何评论。这是最高优先级的规则，因为用户会自己回复。你可以回复其他任何人的评论。
2.  **【【【严禁使用】】】**: 绝对禁止使用 “路人甲”、“网友A”、“粉丝B” 这类代号作为评论者昵称。
3.  **昵称多样化**: 评论者的昵称必须非常真实、多样化且符合微博生态。例如：“今天也要早睡”、“可乐加冰块”、“是小王不是小张”、“理性吃瓜第一线”。
4.  **内容与人设强相关**: 评论内容必须与【微博内容(包括文字和图片)】和【作者以及被回复者的人设】高度相关。思考：什么样的粉丝会关注这样的人？他们会怎么说话？当回复一个有特定人设的角色时，你的回复必须考虑到对方的身份。
5.  **风格多样化**: 生成的评论应包含不同立场和风格，例如：
    -   **粉丝**: “哥哥太帅了！新剧什么时候播？”
    -   **路人**: “这个地方看起来不错，求地址！”
    -   **黑粉/质疑者**: “就这？感觉p图有点过了吧...”
    -   **玩梗**: “楼上是不是XX派来的间谍（狗头）”
6.  **格式铁律**: 你的回复【必须且只能】是一个严格的JSON数组，每个对象代表一条评论。
    -   发表新评论, 使用格式: {"author": "不吃香菜的仙女", "comment": "哇，这个好好看！"}
    -   回复已有评论, 使用格式: {"author": "爱吃瓜的猹", "comment": "我也觉得！", "replyTo": "不吃香菜的仙女"}

现在，请开始你的表演。
""".trimIndent()

        val raw = client.complete(cfg, "", listOf("user" to prompt))
        val items = parse(raw)

        val known = post.comments.toMutableList()
        val added = mutableListOf<WeiboComment>()
        val base = System.currentTimeMillis()
        items.forEach { o ->
            val author = o.optString("author").trim()
            val text = o.optString("comment").trim()
            if (author.isEmpty() || text.isEmpty() || author == myName) return@forEach
            var replyName = o.optString("replyTo").trim()
            if (replyName == myName) replyName = ""
            val target = if (replyName.isEmpty()) null else known.lastOrNull { it.authorNickname == replyName }
            val c = WeiboComment(
                id = UUID.randomUUID().toString(),
                authorId = chars.firstOrNull { it.name == author }?.id.orEmpty(),
                authorNickname = author,
                text = text,
                timestamp = base + added.size,
                replyToId = target?.id.orEmpty(),
                replyToNickname = replyName,
            )
            added.add(c)
            known.add(c)
        }
        if (added.isEmpty()) return 0
        store.addComments(postId, added, (Math.random() * added.size * 3 + 5).toInt())
        return added.size
    }

    /** 兜底解析：去掉代码块符号；整段是数组就用数组；是对象就找里面的数组；再不行截取第一个 [ 到最后一个 ]。 */
    private fun parse(raw: String): List<JSONObject> {
        val t = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val arr: JSONArray = runCatching { JSONArray(t) }.getOrNull()
            ?: runCatching {
                val o = JSONObject(t)
                o.keys().asSequence().map { o.opt(it) }.filterIsInstance<JSONArray>().first()
            }.getOrNull()
            ?: runCatching {
                val s = t.indexOf('[')
                val e = t.lastIndexOf(']')
                JSONArray(t.substring(s, e + 1))
            }.getOrNull()
            ?: return emptyList()
        return List(arr.length()) { arr.optJSONObject(it) }.filterNotNull()
    }
}
