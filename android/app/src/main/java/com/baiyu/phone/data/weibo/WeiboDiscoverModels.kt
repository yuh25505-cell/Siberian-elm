package com.baiyu.phone.data.weibo

import org.json.JSONArray
import org.json.JSONObject

/** 热搜榜一行。tag 只有 热 / 新 / 荐 三种。 */
data class HotItem(val topic: String, val heat: String, val tag: String) {
    fun toJson(): JSONObject = JSONObject().put("topic", topic).put("heat", heat).put("tag", tag)

    companion object {
        fun fromJson(o: JSONObject) = HotItem(o.optString("topic"), o.optString("heat"), o.optString("tag"))
    }
}

data class FeedComment(val author: String, val text: String) {
    fun toJson(): JSONObject = JSONObject().put("author", author).put("text", text)

    companion object {
        fun fromJson(o: JSONObject) = FeedComment(o.optString("author"), o.optString("text"))
    }
}

/** 广场和热搜话题里的帖子：由AI一次生成，作者只有昵称。liked 是我有没有点过赞。 */
data class FeedPost(
    val author: String,
    val content: String,
    val likes: Int = 0,
    val comments: Int = 0,
    val list: List<FeedComment> = emptyList(),
    val liked: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("author", author)
        .put("content", content)
        .put("likes", likes)
        .put("comments", comments)
        .put("list", JSONArray(list.map { it.toJson() }))
        .put("liked", liked)

    companion object {
        fun fromJson(o: JSONObject): FeedPost {
            val arr = o.optJSONArray("list") ?: JSONArray()
            return FeedPost(
                o.optString("author"),
                o.optString("content"),
                o.optInt("likes"),
                o.optInt("comments"),
                List(arr.length()) { FeedComment.fromJson(arr.getJSONObject(it)) },
                o.optBoolean("liked"),
            )
        }
    }
}

/** 广场、热搜榜、各热搜话题的内容。跟微博数据放在一起，随备份进出。 */
data class WeiboDiscover(
    val hot: List<HotItem> = emptyList(),
    val plaza: List<FeedPost> = emptyList(),
    val topicFeeds: Map<String, List<FeedPost>> = emptyMap(),
) {
    fun toJson(): JSONObject {
        val topics = JSONObject()
        topicFeeds.forEach { (k, v) -> topics.put(k, JSONArray(v.map { it.toJson() })) }
        return JSONObject()
            .put("hot", JSONArray(hot.map { it.toJson() }))
            .put("plaza", JSONArray(plaza.map { it.toJson() }))
            .put("topicFeeds", topics)
    }

    companion object {
        fun fromJson(o: JSONObject): WeiboDiscover {
            val hot = o.optJSONArray("hot") ?: JSONArray()
            val plaza = o.optJSONArray("plaza") ?: JSONArray()
            val topics = o.optJSONObject("topicFeeds") ?: JSONObject()
            val feeds = linkedMapOf<String, List<FeedPost>>()
            topics.keys().forEach { k ->
                val a = topics.optJSONArray(k) ?: return@forEach
                feeds[k] = List(a.length()) { FeedPost.fromJson(a.getJSONObject(it)) }
            }
            return WeiboDiscover(
                List(hot.length()) { HotItem.fromJson(hot.getJSONObject(it)) },
                List(plaza.length()) { FeedPost.fromJson(plaza.getJSONObject(it)) },
                feeds,
            )
        }
    }
}
