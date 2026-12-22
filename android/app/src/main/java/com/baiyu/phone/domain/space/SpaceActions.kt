package com.baiyu.phone.domain.space

import com.baiyu.phone.common.newId
import com.baiyu.phone.data.space.PostType
import com.baiyu.phone.data.space.Space
import com.baiyu.phone.data.space.SpaceComment
import com.baiyu.phone.data.space.SpacePost
import com.baiyu.phone.data.space.SpaceStore
import org.json.JSONObject

/** 聊天时角色主动发动态、评论、点赞（指令照网页版）。 */
object SpaceActions {

    fun prompt(space: Space, cid: String, name: String): String = buildString {
        append("\n# 好友动态 (只在合适的时候用，放进 chatResponse 数组)\n")
        append("- 发说说: {\"type\": \"qzone_post\", \"postType\": \"shuoshuo\", \"content\": \"内容\"}\n")
        append("- 发文字图: {\"type\": \"qzone_post\", \"postType\": \"text_image\", \"publicText\": \"公开文字\", \"hiddenContent\": \"图片描述\"}\n")
        append("- 评论或回复: {\"type\": \"qzone_comment\", \"postId\": \"动态编号\", \"commentText\": \"内容\", \"replyTo\": \"回复谁，可不填\"}\n")
        append("- 点赞: {\"type\": \"qzone_like\", \"postId\": \"动态编号\"}\n")
        val recent = space.posts.filter { space.canSee(it, cid) }.sortedByDescending { it.at }.take(5)
        if (recent.isNotEmpty()) append("最近的动态（用户发的、你还没互动过的，优先评论）：\n")
        recent.forEach { p ->
            val who = when (p.author) {
                "user" -> "用户"
                cid -> "你"
                else -> "其他好友"
            }
            val done = name in p.likes || p.comments.any { it.name == name }
            val mark = if (p.author == cid) "" else if (done) "[你已互动]" else "[你未互动]"
            append("- 编号 ${p.id} $who$mark: ${p.text.take(100)} ${p.desc.take(100)}\n")
            p.comments.takeLast(3).forEach { append("  - ${it.name}: ${it.text.take(60)}\n") }
        }
    }

    /** 执行这些指令，返回做了几件。 */
    fun apply(store: SpaceStore, cid: String, name: String, items: List<JSONObject>): Int {
        var count = 0
        items.forEachIndexed { i, o ->
            val next = change(store.value.value, o, cid, name, System.currentTimeMillis() + i) ?: return@forEachIndexed
            store.update { next.copy(unread = next.unread + 1) }
            count++
        }
        return count
    }

    private fun change(s: Space, o: JSONObject, cid: String, name: String, now: Long): Space? {
        val id = o.optString("postId")
        return when (o.optString("type")) {
            "qzone_post" -> {
                val picture = o.optString("postType") == PostType.TEXT_IMAGE
                val text = o.optString(if (picture) "publicText" else "content").trim()
                val desc = if (picture) o.optString("hiddenContent").trim() else ""
                if (text.isEmpty() && desc.isEmpty()) return null
                val type = if (picture) PostType.TEXT_IMAGE else PostType.SHUOSHUO
                s.copy(posts = listOf(SpacePost(newId(), cid, type, text, desc = desc, at = now)) + s.posts)
            }
            "qzone_comment" -> {
                val words = o.optString("commentText").trim()
                if (words.isEmpty() || s.posts.none { it.id == id && it.commentsOn && s.canSee(it, cid) }) return null
                val comment = SpaceComment(newId(), name, words, o.optString("replyTo").trim())
                s.copy(posts = s.posts.map { if (it.id == id) it.copy(comments = it.comments + comment) else it })
            }
            "qzone_like" -> {
                if (s.posts.none { it.id == id && name !in it.likes && s.canSee(it, cid) }) return null
                s.copy(posts = s.posts.map { if (it.id == id) it.copy(likes = it.likes + name) else it })
            }
            else -> null
        }
    }
}
