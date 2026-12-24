package com.baiyu.phone.domain.space

import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.data.space.PostType
import com.baiyu.phone.data.space.SpaceComment
import com.baiyu.phone.data.space.SpacePost
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.domain.NpcCodec
import com.baiyu.phone.domain.weibo.WeiboJson
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** 让角色在动态里发帖、点赞、评论。离开页面也会继续生成。 */
object SpaceRunner {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val busy = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)

    fun react(app: BaiyuApp, postId: String) = start(app) { cfg, everyone ->
        val store = SpaceStore.get(app)
        val space = store.value.value
        val post = space.posts.firstOrNull { it.id == postId } ?: return@start
        val people = everyone.filter { space.canSee(post, it.id) }.take(8)
        check(people.isNotEmpty()) { "没有能看到这条动态的好友" }
        val me = space.nickname.ifBlank { "我" }
        val author = if (post.author == "user") me else everyone.firstOrNull { it.id == post.author }?.name.orEmpty()
        val old = post.comments.joinToString("\n") {
            it.name + (if (it.replyTo.isBlank()) "" else " 回复 " + it.replyTo) + "：" + it.text
        }
        val prompt = """
下面是一条好友动态，请扮演这些角色，按各自人设决定要不要点赞、评论或回复。作者本人只回复别人的评论。
# 角色
${describe(people)}
# 动态
作者：$author
文字：${post.text}
图片内容：${post.desc}
已有评论：
$old
# 输出
只返回JSON数组，每项：{"name":"角色本名","like":true,"comment":"没有就留空","replyTo":"回复谁，没有就留空"}
""".trimIndent()
        val list = WeiboJson.array(ChatClient().complete(cfg, "", listOf("user" to prompt)), "items")
        val names = people.map { it.name }.toSet()
        val valid = list.filter { it.optString("name") in names }
        check(valid.isNotEmpty()) { "AI的回复格式不对，请重试" }
        store.updatePost(postId) { p ->
            val likes = valid.filter { it.optBoolean("like") }.map { it.optString("name") }
            val comments = valid.filter { p.commentsOn && it.optString("comment").isNotBlank() }.map {
                SpaceComment(newId(), it.optString("name"), it.optString("comment").trim(), it.optString("replyTo").trim())
            }
            p.copy(likes = (p.likes + likes).distinct(), comments = p.comments + comments)
        }
    }

    /** 召唤 NPC 评论一条动态。ownerId 为空表示召唤所有角色的 NPC。 */
    fun summon(app: BaiyuApp, postId: String, ownerId: String?) = start(app) { cfg, everyone ->
        val store = SpaceStore.get(app)
        val space = store.value.value
        val post = space.posts.firstOrNull { it.id == postId } ?: return@start
        val owner = everyone.firstOrNull { it.id == ownerId }
        val pool = if (ownerId == null) everyone else listOfNotNull(owner)
        val npcs = pool.flatMap { NpcCodec.decode(it.groupMeta) }.distinctBy { it.id }.shuffled().take(5)
        check(npcs.isNotEmpty()) {
            if (owner != null) "角色“${owner.name}”还没有自己的NPC朋友哦！" else "当前没有任何角色拥有NPC库。"
        }
        val author = if (post.author == "user") space.nickname.ifBlank { "我" }
        else everyone.firstOrNull { it.id == post.author }?.name ?: "未知作者"
        val content = post.text.ifBlank { post.desc }.ifBlank { "(图片动态)" }.take(150)
        val old = post.comments.takeLast(3).joinToString("\n") { it.name + ": " + it.text }.ifBlank { "(暂无评论)" }
        val relation = if (owner == null) "" else """
# NPC归属与关系 (重要背景)
- 你将要扮演的这些NPC都是角色“${owner.name}”的朋友或关联人物。
- “${owner.name}”的人设是: ${owner.aiPersona}
- 你在发表评论时，需要体现出你(作为NPC)与“${owner.name}”的关系，并以此视角来看待动态作者“$author”。
"""
        val list = npcs.joinToString("\n") { "- ${it.name} (人设: ${it.persona})" }
        val prompt = """
# 任务
你是一个多角色扮演AI。现在有一条动态需要你扮演指定的NPC角色进行评论或回复。
$relation
# 动态信息
- 作者: $author
- 内容摘要: $content...
- 最近的评论 (你可以回复他们):
$old
# 你需要扮演的NPC列表 (及他们的人设)
$list
# 核心规则
1. 你【必须】从上面的NPC列表中，选择1到3个最合适的角色进行评论或回复。
2. 评论/回复内容【必须】严格符合该NPC的人设和口吻，并与动态内容或已有评论相关。
3. 你的回复【必须且只能】是一个严格的JSON数组，每个对象代表一条评论或回复。
4. 格式: [{"commenterName": "NPC名字", "commentText": "评论内容", "replyTo": "(可选)被回复者名字"}]
"""
        val comments = WeiboJson.array(ChatClient().complete(cfg, "", listOf("user" to prompt)), "chatResponse")
            .filter { it.optString("commenterName").isNotBlank() && it.optString("commentText").isNotBlank() }
            .map {
                SpaceComment(
                    newId(), it.optString("commenterName"), it.optString("commentText").trim(),
                    it.optString("replyTo").trim()
                )
            }
        if (comments.isEmpty()) {
            error.value = "NPC们似乎没什么想说的。"
        } else {
            store.updatePost(postId) { it.copy(comments = it.comments + comments) }
            error.value = "NPC们评论成功！"
        }
    }

    fun newPosts(app: BaiyuApp) = start(app) { cfg, everyone ->
        val people = everyone.take(8)
        val prompt = """
请扮演下面的角色，挑1到3个，各发一条符合人设的好友动态。
# 角色
${describe(people)}
# 输出
只返回JSON数组，每项是二选一：
{"name":"角色本名","postType":"shuoshuo","content":"说说文字"}
{"name":"角色本名","postType":"text_image","publicText":"公开文字","hiddenContent":"图片内容描述"}
""".trimIndent()
        val list = WeiboJson.array(ChatClient().complete(cfg, "", listOf("user" to prompt)), "items")
        val posts = list.mapNotNull { o ->
            val c = people.firstOrNull { it.name == o.optString("name") } ?: return@mapNotNull null
            val picture = o.optString("postType") == PostType.TEXT_IMAGE
            val text = o.optString(if (picture) "publicText" else "content").trim()
            val desc = if (picture) o.optString("hiddenContent").trim() else ""
            if (text.isBlank() && desc.isBlank()) return@mapNotNull null
            SpacePost(
                newId(), c.id, if (picture) PostType.TEXT_IMAGE else PostType.SHUOSHUO,
                text, desc = desc, at = System.currentTimeMillis()
            )
        }
        check(posts.isNotEmpty()) { "AI的回复格式不对，请重试" }
        SpaceStore.get(app).update { it.copy(posts = posts + it.posts) }
    }

    private fun describe(people: List<CharacterEntity>) =
        people.joinToString("\n") { "- ${it.name}：${it.aiPersona.take(300)}" }

    private fun start(app: BaiyuApp, block: suspend (ApiConfig, List<CharacterEntity>) -> Unit) {
        if (busy.value) return
        busy.value = true
        scope.launch {
            try {
                val cfg = app.apiSettings.config.value
                check(cfg.baseUrl.isNotBlank() && cfg.apiKeys.isNotBlank() && cfg.model.isNotBlank()) { "还没设置接口" }
                val people = app.db.characterDao().list().filter { !it.isGroup }.shuffled()
                check(people.isNotEmpty()) { "还没有角色" }
                block(cfg, people)
            } catch (e: Exception) {
                error.value = e.message ?: "生成失败"
            } finally {
                busy.value = false
            }
        }
    }
}
