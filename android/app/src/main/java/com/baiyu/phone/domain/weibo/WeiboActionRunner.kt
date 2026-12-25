package com.baiyu.phone.domain.weibo

import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.data.weibo.WeiboComment
import com.baiyu.phone.data.weibo.WeiboPost
import com.baiyu.phone.data.weibo.WeiboStore
import com.baiyu.phone.domain.NpcCodec
import com.baiyu.phone.net.ChatClient
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

/** 微博“角色行动”：让一个角色自己发一条微博，或去评论广场最新微博 / 我的最新微博。照网页版 handleWeiboAiAction 做。 */
class WeiboActionRunner(
    private val db: AppDatabase,
    private val store: WeiboStore,
    private val client: ChatClient,
) {
    companion object {
        const val POST = "post"
        const val COMMENT_PLAZA = "comment_plaza"
        const val COMMENT_USER = "comment_user"
    }

    /** 成功返回一句提示；找不到可评论的微博或接口出错会抛出异常。 */
    suspend fun run(charId: String, type: String, hint: String, cfg: ApiConfig, npcId: String = ""): String {
        val c = db.characterDao().get(charId) ?: throw IOException("找不到这个角色")
        // npcId 不为空时让这个角色 NPC 库里的人行动，职业和微博指令沿用所属角色。
        val npc = if (npcId.isEmpty()) null
        else NpcCodec.decode(c.groupMeta).firstOrNull { it.id == npcId } ?: throw IOException("找不到这个 NPC")
        val persona = (npc?.persona ?: c.aiPersona).ifBlank { "一个普通的微博用户。" }
        val hintText = hint.trim().ifBlank { "无" }
        val posts = store.value.value.posts
        val role = store.value.value.roles[c.id]
        val name = npc?.name ?: role?.nickname.orEmpty().ifBlank { c.name }
        val avatar = npc?.avatar ?: role?.avatar.orEmpty().ifBlank { c.avatarPath }
        val actorId = npc?.id ?: c.id
        val profession = role?.profession.orEmpty().ifBlank { "未设定" }
        val instruction = role?.instruction.orEmpty().ifBlank { "无" }

        if (type == POST) {
            val prompt = """
# 任务: 角色扮演与微博创作
你现在【就是】角色“$name”。
你的任务是根据你的身份信息，创作一条全新的微博。
# 你的身份信息
- **你的名字**: $name
- **你的职业**: $profession
- **你的人设**: $persona
- **你的微博指令 (必须遵守)**: $instruction
- **用户给你的提示 (可选参考)**: $hintText
# 【【【评论生成核心规则】】】
1.  **【【【严禁使用】】】**: 绝对禁止使用 “路人甲”、“网友A”、“粉丝B” 这类代号作为评论者昵称。
2.  **昵称多样化**: 评论者的昵称必须非常真实、多样化且符合微博生态。例如：“今天也要早睡”、“可乐加冰块”、“是小王不是小张”、“理性吃瓜第一线”。
3.  **内容与人设强相关**: 评论内容必须与【你即将创作的微博内容】和【你自己的人设】高度相关。
4.  **格式铁律**: 你的回复【必须且只能】是一个严格的JSON对象，格式如下:
   {"content": "微博正文内容...", "baseLikesCount": 随机生成的点赞数, "baseCommentsCount": 随机生成的评论数, "comments": "今天也要早睡: 评论1...\n可乐加冰块: 评论2..."}
   - 点赞和评论数要符合你的身份地位。
   - "comments"字段是一个【字符串】，里面包含5-10条真实感的路人评论，每条评论用换行符'\n'分隔。
""".trimIndent()
            val o = parse(client.complete(cfg, "", listOf("user" to prompt)))
            val content = o.optString("content").trim()
            if (content.isEmpty()) throw IOException("AI没有写出微博内容")
            val now = System.currentTimeMillis()
            val comments = o.optString("comments").split("\n").mapIndexedNotNull { i, line ->
                val parts = line.split(Regex("[:：]"), limit = 2)
                val who = parts.firstOrNull().orEmpty().trim().ifEmpty { "路人" }
                val text = parts.getOrNull(1).orEmpty().trim()
                if (text.isEmpty()) null else WeiboComment(
                    id = UUID.randomUUID().toString(),
                    authorNickname = who,
                    text = text,
                    timestamp = now + i,
                )
            }
            store.addPost(
                WeiboPost(
                    id = now,
                    authorId = actorId,
                    authorType = if (npc == null) "char" else "npc",
                    authorNickname = name,
                    authorAvatar = avatar,
                    content = content,
                    timestamp = now,
                    comments = comments,
                    baseLikesCount = o.optInt("baseLikesCount"),
                    baseCommentsCount = o.optInt("baseCommentsCount"),
                )
            )
        } else {
            val target: WeiboPost
            val task: String
            if (type == COMMENT_PLAZA) {
                target = posts.firstOrNull() ?: throw IOException("广场上还没有任何微博可以评论！")
                task = "你的任务是根据你的身份信息，去评论下面这条最新的【广场微博】。"
            } else {
                target = posts.firstOrNull { it.authorId == "user" } ?: throw IOException("用户还没有发布任何微博，无法评论！")
                task = "你的任务是根据你的身份信息，去评论下面这条由【用户】发布的最新微博。"
            }
            val prompt = """
# 任务: 角色扮演与微博评论
你现在【就是】角色“$name”。
$task
# 你的身份信息
- **你的名字**: $name
- **你的职业**: $profession
- **你的人设**: $persona
- **你的微博指令 (必须遵守)**: $instruction
- **用户给你的提示 (可选参考)**: $hintText
# 被评论的微博
- 作者: ${target.authorNickname}
- 内容: ${target.content}

# 核心规则
1. **深度扮演**: 你的评论【必须】完全符合你的职业、人设和微博指令。
2. **格式铁律**: 你的回复【必须且只能】是一个严格的JSON对象，格式如下:
   {"commentText": "你的评论内容..."}
""".trimIndent()
            val text = parse(client.complete(cfg, "", listOf("user" to prompt))).optString("commentText").trim()
            if (text.isEmpty()) throw IOException("AI没有写出评论内容")
            store.addComment(
                target.id,
                WeiboComment(
                    id = UUID.randomUUID().toString(),
                    authorId = actorId,
                    authorNickname = name,
                    text = text,
                    timestamp = System.currentTimeMillis(),
                ),
            )
        }
        return "“${npc?.name ?: c.name}”已成功执行操作！"
    }

    private fun parse(raw: String): JSONObject {
        val t = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        return runCatching { JSONObject(t) }.getOrNull()
            ?: runCatching { JSONObject(t.substring(t.indexOf('{'), t.lastIndexOf('}') + 1)) }.getOrNull()
            ?: throw IOException("AI的回复格式不对，请重试")
    }
}
