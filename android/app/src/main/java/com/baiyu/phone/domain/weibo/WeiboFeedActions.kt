package com.baiyu.phone.domain.weibo

import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.data.weibo.FeedComment
import com.baiyu.phone.data.weibo.FeedPost
import com.baiyu.phone.data.weibo.WeiboStore
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import org.json.JSONObject

/** 改广场和话题里的某条帖子。按作者和正文找，中途帖子顺序变了也不会改错。 */
fun WeiboStore.updateFeedPost(post: FeedPost, f: (FeedPost) -> FeedPost) {
    val d = value.value.discover
    fun same(p: FeedPost) = p.author == post.author && p.content == post.content
    if (d.plaza.any(::same)) setPlaza(d.plaza.map { if (same(it)) f(it) else it })
    d.topicFeeds.forEach { (topic, list) ->
        if (list.any(::same)) setTopicFeed(topic, list.map { if (same(it)) f(it) else it })
    }
}

/** 给广场/热搜帖子生成 3~5 条网友评论，照网页版 generateCommentsForTempPost。返回新增条数。 */
suspend fun generateFeedComments(store: WeiboStore, client: ChatClient, post: FeedPost, cfg: ApiConfig): Int {
    val myName = store.value.value.profile.nickname.ifBlank { "我" }
    val existing = post.list.joinToString("\n") { "${it.author}：${it.text}" }.take(300)
    val prompt = """
# 任务
你是一个微博评论生成器。请为下面这条【热搜/广场微博】生成 3-5 条新的网友评论。

# 微博内容
- 作者: ${post.author}
- 内容: ${post.content}
- 已有评论参考:
$existing

# 规则
1. **真实感**: 评论要像真实的微博网友，有的吃瓜，有的玩梗，有的认真讨论。
2. **格式**: 返回一个JSON数组，格式为: [{"author": "网友昵称", "text": "评论内容"}]
3. **禁止**: 不要回复用户($myName)的评论。
""".trimIndent()

    val raw = client.complete(cfg, "", listOf("user" to prompt))
    val start = raw.indexOf('[')
    val end = raw.lastIndexOf(']')
    if (start < 0 || end <= start) return 0
    val arr = runCatching { JSONArray(raw.substring(start, end + 1)) }.getOrNull() ?: return 0
    val added = List(arr.length()) { arr.optJSONObject(it) ?: JSONObject() }
        .map { FeedComment(it.optString("author").trim(), it.optString("text").trim()) }
        .filter { it.author.isNotEmpty() && it.text.isNotEmpty() && it.author != myName }
    if (added.isNotEmpty()) {
        store.updateFeedPost(post) { it.copy(list = it.list + added, comments = it.comments + added.size) }
    }
    return added.size
}
