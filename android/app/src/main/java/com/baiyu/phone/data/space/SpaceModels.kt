package com.baiyu.phone.data.space

import org.json.JSONArray
import org.json.JSONObject

/** 点赞名单里代表“我”的记号。 */
const val ME = "user"

object PostType {
    const val SHUOSHUO = "shuoshuo"
    const val IMAGE = "image_post"
    const val TEXT_IMAGE = "text_image"
}

data class SpaceComment(val id: String, val name: String, val text: String, val replyTo: String = "")

/** author："user" 或角色编号。text：公开文字。image：图片；more：第二张起的图片；desc：图片描述或文字图内容。visibleTo：只给这些分组看，空就是所有人。 */
data class SpacePost(
    val id: String,
    val author: String,
    val type: String,
    val text: String,
    val image: String = "",
    val desc: String = "",
    val at: Long,
    val commentsOn: Boolean = true,
    val likes: List<String> = emptyList(),
    val comments: List<SpaceComment> = emptyList(),
    val visibleTo: List<String> = emptyList(),
    val more: List<String> = emptyList()
)

data class Album(val id: String, val name: String, val photos: List<String> = emptyList())

/** 好友分组。members 是角色编号，一个角色只在一个分组里。 */
data class FriendGroup(val id: String, val name: String, val members: List<String> = emptyList())

data class Space(
    val nickname: String = "",
    val avatar: String = "",
    val cover: String = "",
    val posts: List<SpacePost> = emptyList(),
    val albums: List<Album> = emptyList(),
    val unread: Int = 0,
    val groups: List<FriendGroup> = emptyList()
) {
    /** 这个角色能不能看到这条动态（照网页版）。 */
    fun canSee(p: SpacePost, cid: String): Boolean {
        if (p.author == cid) return true
        if (p.author == ME) {
            return p.visibleTo.isEmpty() || groups.any { it.id in p.visibleTo && cid in it.members }
        }
        val own = groups.firstOrNull { p.author in it.members } ?: return true
        return cid in own.members
    }

    /** 用到的本地图片文件。 */
    fun files(): Set<String> =
        (listOf(avatar, cover) + posts.flatMap { listOf(it.image) + it.more } + albums.flatMap { it.photos })
            .filter { it.isNotBlank() && !it.startsWith("http") }
            .toSet()
}

object SpaceJson {
    fun write(s: Space, ref: (String) -> String): JSONObject {
        val posts = JSONArray()
        s.posts.forEach { p ->
            val comments = JSONArray()
            p.comments.forEach {
                comments.put(JSONObject().put("id", it.id).put("name", it.name).put("text", it.text).put("replyTo", it.replyTo))
            }
            posts.put(
                JSONObject().put("id", p.id).put("author", p.author).put("type", p.type).put("text", p.text)
                    .put("image", ref(p.image)).put("desc", p.desc).put("at", p.at).put("commentsOn", p.commentsOn)
                    .put("likes", JSONArray(p.likes)).put("comments", comments).put("visibleTo", JSONArray(p.visibleTo))
                    .put("more", JSONArray(p.more.map(ref)))
            )
        }
        val albums = JSONArray()
        s.albums.forEach { a ->
            albums.put(JSONObject().put("id", a.id).put("name", a.name).put("photos", JSONArray(a.photos.map(ref))))
        }
        val groups = JSONArray()
        s.groups.forEach {
            groups.put(JSONObject().put("id", it.id).put("name", it.name).put("members", JSONArray(it.members)))
        }
        return JSONObject().put("nickname", s.nickname).put("avatar", ref(s.avatar)).put("cover", ref(s.cover))
            .put("posts", posts).put("albums", albums).put("unread", s.unread).put("groups", groups)
    }

    fun read(o: JSONObject?, file: (String) -> String): Space {
        if (o == null) return Space()
        return Space(
            nickname = o.optString("nickname"),
            avatar = file(o.optString("avatar")),
            cover = file(o.optString("cover")),
            posts = objects(o.optJSONArray("posts")).map { p ->
                SpacePost(
                    id = p.optString("id"),
                    author = p.optString("author"),
                    type = p.optString("type"),
                    text = p.optString("text"),
                    image = file(p.optString("image")),
                    desc = p.optString("desc"),
                    at = p.optLong("at"),
                    commentsOn = p.optBoolean("commentsOn", true),
                    likes = strings(p.optJSONArray("likes")),
                    comments = objects(p.optJSONArray("comments")).map {
                        SpaceComment(it.optString("id"), it.optString("name"), it.optString("text"), it.optString("replyTo"))
                    },
                    visibleTo = strings(p.optJSONArray("visibleTo")),
                    more = strings(p.optJSONArray("more")).map(file).filter { it.isNotBlank() }
                )
            },
            unread = o.optInt("unread"),
            albums = objects(o.optJSONArray("albums")).map { a ->
                Album(
                    a.optString("id"),
                    a.optString("name"),
                    strings(a.optJSONArray("photos")).map(file).filter { it.isNotBlank() }
                )
            },
            groups = objects(o.optJSONArray("groups")).map {
                FriendGroup(it.optString("id"), it.optString("name"), strings(it.optJSONArray("members")))
            }
        )
    }

    private fun objects(a: JSONArray?): List<JSONObject> =
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONObject(it) }

    private fun strings(a: JSONArray?): List<String> =
        if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }
}
