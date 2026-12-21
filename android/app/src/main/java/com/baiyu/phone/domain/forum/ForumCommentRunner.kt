package com.baiyu.phone.domain.forum

import com.baiyu.phone.data.forum.ForumComment
import com.baiyu.phone.data.forum.ForumStore
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import java.io.IOException
import java.util.UUID

/** 给一条帖子生成5条网友评论。照网页版 generateForumComments。publicNames 是不能拿来当评论者的角色名。 */
class ForumCommentRunner(private val store: ForumStore, private val client: ChatClient) {

    suspend fun generate(postId: String, publicNames: List<String>, cfg: ApiConfig) {
        val post = store.value.value.posts.firstOrNull { it.id == postId } ?: throw IOException("找不到这条帖子")
        val group = store.value.value.groups.firstOrNull { it.id == post.groupId }?.name.orEmpty()
        val old = post.comments.joinToString("\n") { "- ${it.author}: ${it.content}" }.ifBlank { "(暂无评论)" }
        val prompt = """
# 任务
你是一个专业的“豆瓣小组资深用户模拟器”。为名为“$group”的论坛小组里的一个帖子，生成5条全新的、非常“豆瓣风格”的评论。
# 帖子信息
- 标题: ${post.title}
- 内容: ${post.content.take(300)}
- 已有评论:
$old
# 核心规则
1. 语言符合真实豆瓣网友习惯，大量使用黑话和网络用语（马了、蹲一个后续、码住、插眼等）。
2. 评论之间要有互动，可以回复楼主（${post.author}）或其他网友。
3. 评论者昵称必须是虚构的生活化路人昵称，禁止使用这些公众人物的名字: ${publicNames.joinToString("、")}
4. 只返回一个JSON数组，5个对象: {"author": "昵称", "content": "评论", "replyTo": "被回复者昵称，可不写"}
""".trimIndent()
        val raw = client.complete(cfg, "", listOf("user" to prompt))
        val s = raw.indexOf('[')
        val e = raw.lastIndexOf(']')
        val a = (if (s >= 0 && e > s) runCatching { JSONArray(raw.substring(s, e + 1)) }.getOrNull() else null)
            ?: throw IOException("AI的回复格式不对，请重试")
        val now = System.currentTimeMillis()
        val list = List(a.length()) { a.optJSONObject(it) }.filterNotNull().mapIndexedNotNull { i, o ->
            val text = o.optString("content").trim()
            val to = if (o.isNull("replyTo")) "" else o.optString("replyTo").trim()
            if (text.isEmpty()) null else ForumComment(
                UUID.randomUUID().toString(),
                o.optString("author").ifBlank { "路人" },
                if (to.isEmpty()) text else "回复 @$to：$text",
                now + i,
            )
        }
        if (list.isEmpty()) throw IOException("AI没有写出评论")
        store.addComments(postId, list)
    }
}
