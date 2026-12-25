package com.baiyu.phone.data.weibo

import org.json.JSONArray
import org.json.JSONObject

/** 微博个人资料，字段对照网页版 weibo* 设置 */
data class WeiboProfile(
    val nickname: String = "",
    val avatar: String = "",
    val avatarFrame: String = "",
    val background: String = "",
    val fansCount: String = "",
    val followingCount: String = "",
    val profession: String = "",
    val userProfession: String = "",
    val userPersona: String = "",
    val instruction: String = "",
    val personaPresets: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("nickname", nickname)
        .put("avatar", avatar)
        .put("avatarFrame", avatarFrame)
        .put("background", background)
        .put("fansCount", fansCount)
        .put("followingCount", followingCount)
        .put("profession", profession)
        .put("userProfession", userProfession)
        .put("userPersona", userPersona)
        .put("instruction", instruction)
        .put("personaPresets", personaPresets)

    companion object {
        fun fromJson(o: JSONObject) = WeiboProfile(
            nickname = o.optString("nickname"),
            avatar = o.optString("avatar"),
            avatarFrame = o.optString("avatarFrame"),
            background = o.optString("background"),
            fansCount = o.optString("fansCount"),
            followingCount = o.optString("followingCount"),
            profession = o.optString("profession"),
            userProfession = o.optString("userProfession"),
            userPersona = o.optString("userPersona"),
            instruction = o.optString("instruction"),
            personaPresets = o.optString("personaPresets"),
        )
    }
}

data class WeiboComment(
    val id: String,
    val authorId: String = "",
    val authorNickname: String,
    val text: String,
    val timestamp: Long = 0L,
    val replyToId: String = "",
    val replyToNickname: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("authorId", authorId)
        .put("authorNickname", authorNickname)
        .put("text", text)
        .put("timestamp", timestamp)
        .put("replyToId", replyToId)
        .put("replyToNickname", replyToNickname)

    companion object {
        fun fromJson(o: JSONObject) = WeiboComment(
            id = o.optString("id"),
            authorId = o.optString("authorId"),
            authorNickname = o.optString("authorNickname"),
            text = o.optString("text"),
            timestamp = o.optLong("timestamp"),
            replyToId = o.optString("replyToId"),
            replyToNickname = o.optString("replyToNickname"),
        )
    }
}

data class WeiboPost(
    val id: Long,
    val authorId: String,
    val authorType: String,
    val authorNickname: String,
    val authorAvatar: String = "",
    val authorAvatarFrame: String = "",
    val content: String,
    val imageUrl: String = "",
    val imageDescription: String = "",
    val hiddenContent: String = "",
    val postType: String = "",
    val timestamp: Long,
    val likes: List<String> = emptyList(),
    val comments: List<WeiboComment> = emptyList(),
    val baseLikesCount: Int = 0,
    val baseCommentsCount: Int = 0,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("authorId", authorId)
        .put("authorType", authorType)
        .put("authorNickname", authorNickname)
        .put("authorAvatar", authorAvatar)
        .put("authorAvatarFrame", authorAvatarFrame)
        .put("content", content)
        .put("imageUrl", imageUrl)
        .put("imageDescription", imageDescription)
        .put("hiddenContent", hiddenContent)
        .put("postType", postType)
        .put("timestamp", timestamp)
        .put("likes", JSONArray(likes))
        .put("comments", JSONArray(comments.map { it.toJson() }))
        .put("baseLikesCount", baseLikesCount)
        .put("baseCommentsCount", baseCommentsCount)

    companion object {
        fun fromJson(o: JSONObject): WeiboPost {
            val likes = o.optJSONArray("likes") ?: JSONArray()
            val comments = o.optJSONArray("comments") ?: JSONArray()
            return WeiboPost(
                id = o.optLong("id"),
                authorId = o.optString("authorId"),
                authorType = o.optString("authorType"),
                authorNickname = o.optString("authorNickname"),
                authorAvatar = o.optString("authorAvatar"),
                authorAvatarFrame = o.optString("authorAvatarFrame"),
                content = o.optString("content"),
                imageUrl = o.optString("imageUrl"),
                imageDescription = o.optString("imageDescription"),
                hiddenContent = o.optString("hiddenContent"),
                postType = o.optString("postType"),
                timestamp = o.optLong("timestamp"),
                likes = List(likes.length()) { likes.getString(it) },
                comments = List(comments.length()) { WeiboComment.fromJson(comments.getJSONObject(it)) },
                baseLikesCount = o.optInt("baseLikesCount"),
                baseCommentsCount = o.optInt("baseCommentsCount"),
            )
        }
    }
}
