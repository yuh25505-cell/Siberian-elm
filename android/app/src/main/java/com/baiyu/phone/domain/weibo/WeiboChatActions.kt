package com.baiyu.phone.domain.weibo

import com.baiyu.phone.common.newId
import com.baiyu.phone.data.weibo.WeiboComment
import com.baiyu.phone.data.weibo.WeiboPost
import com.baiyu.phone.data.weibo.WeiboStore
import org.json.JSONArray
import org.json.JSONObject

/** 角色在单聊和后台行动时发微博、评论和回复微博（指令照网页版）。 */
object WeiboChatActions {

    fun prompt(store: WeiboStore, cid: String, name: String): String = buildString {
        val state = store.value.value
        val role = state.roles[cid]
        val nick = role?.nickname.orEmpty().ifBlank { name }
        append("\n# 微博 (放进 chatResponse 数组)\n")
        append("- 发微博: {\"type\": \"weibo_post\", \"content\": \"正文\", \"baseLikesCount\": 点赞数, \"baseCommentsCount\": 评论数, \"comments\": \"昵称: 评论\\n昵称: 评论\"}\n")
        append("- 发文字图微博: {\"type\": \"weibo_post\", \"postType\": \"text_image\", \"content\": \"(可选)配文\", \"hiddenContent\": \"文字图内容\", \"baseLikesCount\": 点赞数, \"baseCommentsCount\": 评论数, \"comments\": \"昵称: 评论\\n昵称: 评论\"}\n")
        append("- 评论微博: {\"type\": \"weibo_comment\", \"postId\": 微博编号, \"commentText\": \"内容\"}\n")
        append("- 回复微博评论: {\"type\": \"weibo_reply\", \"postId\": 微博编号, \"commentId\": \"评论编号\", \"replyText\": \"内容\"}\n")
        append("- 你的微博职业: ${role?.profession.orEmpty().ifBlank { "无" }}\n")
        append("- 你的微博指令: ${role?.instruction.orEmpty().ifBlank { "无特殊指令" }}\n")
        val recent = state.posts.sortedByDescending { it.timestamp }.take(5)
        if (recent.isNotEmpty()) append("最近的微博（优先评论你还没互动过的）：\n")
        recent.forEach { p ->
            val mark = if (p.authorId == cid) "[你发的]" else if (p.comments.any { it.authorNickname == nick }) "[你已评论]" else "[你未互动]"
            append("- 编号 ${p.id} 作者: ${p.authorNickname}$mark 内容: ${p.content.ifBlank { p.hiddenContent }.take(30)}\n")
            p.comments.takeLast(3).forEach { append("  - 评论编号 ${it.id} ${it.authorNickname}: ${it.text.take(40)}\n") }
        }
    }

    /** 执行这些指令，返回做了几件。 */
    fun apply(store: WeiboStore, cid: String, name: String, avatar: String, items: List<JSONObject>): Int {
        var count = 0
        items.forEachIndexed { i, o ->
            val state = store.value.value
            val role = state.roles[cid]
            val nick = role?.nickname.orEmpty().ifBlank { name }
            val now = System.currentTimeMillis() + i
            when (o.optString("type")) {
                "weibo_post" -> {
                    val content = o.optString("content").trim()
                    val hidden = o.optString("hiddenContent").trim()
                    if (content.isEmpty() && hidden.isEmpty()) return@forEachIndexed
                    store.addPost(
                        WeiboPost(
                            id = now,
                            authorId = cid,
                            authorType = "char",
                            authorNickname = nick,
                            authorAvatar = role?.avatar.orEmpty().ifBlank { avatar },
                            content = content,
                            hiddenContent = hidden,
                            postType = if (hidden.isEmpty()) "" else "text_image",
                            timestamp = now,
                            comments = passers(o.opt("comments"), now),
                            baseLikesCount = o.optInt("baseLikesCount"),
                            baseCommentsCount = o.optInt("baseCommentsCount"),
                        )
                    )
                    count++
                }
                "weibo_comment", "weibo_reply" -> {
                    val post = state.posts.firstOrNull { it.id == o.optLong("postId") } ?: return@forEachIndexed
                    val reply = o.optString("type") == "weibo_reply"
                    val text = o.optString(if (reply) "replyText" else "commentText").trim()
                    if (text.isEmpty()) return@forEachIndexed
                    val target = if (reply) post.comments.firstOrNull { it.id == o.optString("commentId") } else null
                    store.addComment(
                        post.id,
                        WeiboComment(
                            id = newId(),
                            authorId = cid,
                            authorNickname = nick,
                            text = text,
                            timestamp = now,
                            replyToId = target?.id.orEmpty(),
                            replyToNickname = target?.authorNickname.orEmpty(),
                        )
                    )
                    count++
                }
            }
        }
        return count
    }

    /** 路人评论两种写法都认：一组 {authorNickname, commentText}，或一整段一行一条“昵称: 内容”。 */
    private fun passers(raw: Any?, now: Long): List<WeiboComment> {
        val pairs: List<Pair<String, String>> = if (raw is JSONArray) {
            (0 until raw.length()).mapNotNull { raw.optJSONObject(it) }
                .map { it.optString("authorNickname") to it.optString("commentText") }
        } else {
            (raw as? String).orEmpty().split("\n").map { line ->
                val parts = line.split(Regex("[:：]"), limit = 2)
                parts.first() to parts.getOrNull(1).orEmpty()
            }
        }
        return pairs.mapIndexedNotNull { i, (who, words) ->
            val text = words.trim()
            if (text.isEmpty()) null
            else WeiboComment(id = newId(), authorNickname = who.trim().ifEmpty { "路人" }, text = text, timestamp = now + i)
        }
    }
}
