package com.baiyu.phone.data.weibo

import android.content.Context
import com.baiyu.phone.data.backup.FileRefs
import com.baiyu.phone.data.files.AvatarStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 角色在微博上的资料；空着的项沿用角色本身。 */
data class WeiboRole(
    val nickname: String = "",
    val avatar: String = "",
    val profession: String = "",
    val instruction: String = "",
    val background: String = "",
    val fansCount: String = "",
    val followingCount: String = "",
)

data class WeiboState(
    val profile: WeiboProfile = WeiboProfile(),
    val posts: List<WeiboPost> = emptyList(),
    val discover: WeiboDiscover = WeiboDiscover(),
    val roles: Map<String, WeiboRole> = emptyMap(),
    val dms: List<FanChat> = emptyList(),
    val roleDms: Map<String, List<FanChat>> = emptyMap(),
)

/** 微博的全部数据：个人资料、帖子、广场和热搜、角色资料、私信。备份时跟设置一起进出。 */
class WeiboStore(ctx: Context, private val avatars: AvatarStore) {
    private val prefs = ctx.getSharedPreferences("weibo", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<WeiboState> = state

    fun updateProfile(f: (WeiboProfile) -> WeiboProfile) {
        val s = state.value
        val old = s.profile
        val new = f(old)
        listOf(
            old.avatar to new.avatar,
            old.avatarFrame to new.avatarFrame,
            old.background to new.background,
        ).forEach { (a, b) -> if (a != b) remove(a) }
        save(s.copy(profile = new))
    }

    fun setRole(charId: String, role: WeiboRole) {
        val s = state.value
        val old = s.roles[charId] ?: WeiboRole()
        if (old.avatar != role.avatar) remove(old.avatar)
        if (old.background != role.background) remove(old.background)
        save(s.copy(roles = s.roles + (charId to role)))
    }

    fun updateDms(f: (List<FanChat>) -> List<FanChat>) {
        val s = state.value
        save(s.copy(dms = f(s.dms)))
    }

    /** 某个角色收到的粉丝私信。 */
    fun updateRoleDms(charId: String, f: (List<FanChat>) -> List<FanChat>) {
        val s = state.value
        save(s.copy(roleDms = s.roleDms + (charId to f(s.roleDms[charId].orEmpty()))))
    }

    /** 帖子里的头像单独复制一份，角色换头像或被删掉也不影响旧帖子。 */
    fun addPost(post: WeiboPost) {
        val s = state.value
        val saved = post.copy(
            authorAvatar = copy(post.authorAvatar),
            authorAvatarFrame = copy(post.authorAvatarFrame),
        )
        save(s.copy(posts = listOf(saved) + s.posts))
    }

    fun deletePost(id: Long) {
        val s = state.value
        val post = s.posts.firstOrNull { it.id == id } ?: return
        remove(post.authorAvatar)
        remove(post.authorAvatarFrame)
        remove(post.imageUrl)
        save(s.copy(posts = s.posts.filter { it.id != id }))
    }

    fun toggleLike(id: Long, name: String) = edit(id) {
        it.copy(likes = if (name in it.likes) it.likes - name else it.likes + name)
    }

    fun addComment(id: Long, comment: WeiboComment) = edit(id) {
        it.copy(comments = it.comments + comment)
    }

    /** AI生成的一批评论，顺便把点赞数涨一点（和网页版一样）。 */
    fun addComments(id: Long, list: List<WeiboComment>, moreLikes: Int) = edit(id) {
        it.copy(comments = it.comments + list, baseLikesCount = it.baseLikesCount + moreLikes)
    }

    fun deleteComment(postId: Long, commentId: String) = edit(postId) {
        it.copy(comments = it.comments.filter { c -> c.id != commentId })
    }

    fun setHot(list: List<HotItem>) = editDiscover { it.copy(hot = list) }

    fun setPlaza(list: List<FeedPost>) = editDiscover { it.copy(plaza = list) }

    fun setTopicFeed(topic: String, list: List<FeedPost>) =
        editDiscover { it.copy(topicFeeds = it.topicFeeds + (topic to list)) }

    /** topic 为空就是广场里的帖子，否则是该话题里的帖子。 */
    fun deleteFeedPost(topic: String?, index: Int) = editDiscover { d ->
        if (topic == null) {
            d.copy(plaza = d.plaza.filterIndexed { i, _ -> i != index })
        } else {
            val old = d.topicFeeds[topic] ?: return@editDiscover d
            d.copy(topicFeeds = d.topicFeeds + (topic to old.filterIndexed { i, _ -> i != index }))
        }
    }

    fun export(refs: FileRefs): JSONObject = encode(state.value) { refs.ref(it) }

    /** 导入备份覆盖：没有这一项就清空成初始。 */
    fun restore(o: JSONObject?, file: (String) -> String) {
        save(if (o == null) WeiboState() else decode(o, file))
    }

    private fun edit(id: Long, f: (WeiboPost) -> WeiboPost) {
        val s = state.value
        save(s.copy(posts = s.posts.map { if (it.id == id) f(it) else it }))
    }

    private fun editDiscover(f: (WeiboDiscover) -> WeiboDiscover) {
        val s = state.value
        save(s.copy(discover = f(s.discover)))
    }

    private fun isLocal(x: String) = x.isNotBlank() && !x.startsWith("http") && !x.startsWith("data:")

    private fun copy(path: String): String {
        if (!isLocal(path)) return path
        val f = File(path)
        return if (f.isFile) avatars.saveFile(f) else ""
    }

    private fun remove(path: String) {
        if (isLocal(path)) avatars.delete(path)
    }

    private fun save(s: WeiboState) {
        state.value = s
        prefs.edit().putString("data", encode(s) { it }.toString()).apply()
    }

    private fun read(): WeiboState {
        val raw = prefs.getString("data", null) ?: return WeiboState()
        return runCatching { decode(JSONObject(raw)) { it } }.getOrDefault(WeiboState())
    }

    private fun encode(s: WeiboState, ref: (String) -> Any): JSONObject {
        fun p(x: String): Any = if (isLocal(x)) ref(x) else x
        val profile = s.profile.toJson()
            .put("avatar", p(s.profile.avatar))
            .put("avatarFrame", p(s.profile.avatarFrame))
            .put("background", p(s.profile.background))
        val posts = JSONArray()
        s.posts.forEach {
            posts.put(
                it.toJson()
                    .put("authorAvatar", p(it.authorAvatar))
                    .put("authorAvatarFrame", p(it.authorAvatarFrame))
                    .put("imageUrl", p(it.imageUrl))
            )
        }
        val roles = JSONObject()
        s.roles.forEach { (id, r) ->
            roles.put(
                id,
                JSONObject().put("nickname", r.nickname).put("avatar", p(r.avatar))
                    .put("profession", r.profession).put("instruction", r.instruction)
                    .put("background", p(r.background))
                    .put("fansCount", r.fansCount).put("followingCount", r.followingCount)
            )
        }
        val roleDms = JSONObject()
        s.roleDms.forEach { (id, l) -> roleDms.put(id, JSONArray(l.map { it.toJson() })) }
        return JSONObject().put("profile", profile).put("posts", posts)
            .put("discover", s.discover.toJson()).put("roles", roles)
            .put("dms", JSONArray(s.dms.map { it.toJson() }))
            .put("roleDms", roleDms)
    }

    private fun chats(a: JSONArray) = List(a.length()) { FanChat.fromJson(a.getJSONObject(it)) }

    private fun decode(o: JSONObject, file: (String) -> String): WeiboState {
        val profile = o.optJSONObject("profile")?.let { WeiboProfile.fromJson(it) } ?: WeiboProfile()
        val posts = o.optJSONArray("posts") ?: JSONArray()
        val rolesJson = o.optJSONObject("roles") ?: JSONObject()
        val roles = linkedMapOf<String, WeiboRole>()
        rolesJson.keys().forEach { id ->
            val r = rolesJson.getJSONObject(id)
            roles[id] = WeiboRole(
                r.optString("nickname"),
                file(r.optString("avatar")),
                r.optString("profession"),
                r.optString("instruction"),
                file(r.optString("background")),
                r.optString("fansCount"),
                r.optString("followingCount"),
            )
        }
        val roleDmsJson = o.optJSONObject("roleDms") ?: JSONObject()
        val roleDms = linkedMapOf<String, List<FanChat>>()
        roleDmsJson.keys().forEach { id -> roleDms[id] = chats(roleDmsJson.getJSONArray(id)) }
        return WeiboState(
            profile = profile.copy(
                avatar = file(profile.avatar),
                avatarFrame = file(profile.avatarFrame),
                background = file(profile.background),
            ),
            posts = List(posts.length()) { i ->
                val p = WeiboPost.fromJson(posts.getJSONObject(i))
                p.copy(
                    authorAvatar = file(p.authorAvatar),
                    authorAvatarFrame = file(p.authorAvatarFrame),
                    imageUrl = file(p.imageUrl),
                )
            },
            discover = o.optJSONObject("discover")?.let { WeiboDiscover.fromJson(it) } ?: WeiboDiscover(),
            roles = roles,
            dms = chats(o.optJSONArray("dms") ?: JSONArray()),
            roleDms = roleDms,
        )
    }
}
