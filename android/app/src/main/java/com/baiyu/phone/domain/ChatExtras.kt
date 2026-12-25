package com.baiyu.phone.domain

import android.content.Context
import android.net.Uri
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.forum.ForumComment
import com.baiyu.phone.data.forum.ForumStore
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.data.lovers.LoversStore
import com.baiyu.phone.data.memory.MemoryStore
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.settings.Nai
import com.baiyu.phone.data.settings.Relation
import com.baiyu.phone.data.settings.RelationStore
import com.baiyu.phone.data.space.PostType
import com.baiyu.phone.data.space.SpacePost
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.domain.lovers.LoversActions
import com.baiyu.phone.domain.space.SpaceActions
import com.baiyu.phone.domain.weibo.WeiboChatActions
import com.baiyu.phone.ui.music.MusicChat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 单聊时额外带给AI的内容（约定、情侣空间、头像库、情侣头像），以及处理AI写日记、创建约定、评论帖子、回应代付、换头像、换情头的指令。 */
object ChatExtras {
    /** 一次回复里做了什么。accept 不为 null 表示对方回应了情侣空间邀请，reply 是他附带说的话。 */
    data class Noted(val count: Int = 0, val accept: Boolean? = null, val reply: String = "")

    private const val NAI_POST = "naiimag"

    fun hasSpace(cid: String): Boolean = app?.let { cid in LoversStore.get(it).spaces.value } ?: false

    fun openSpace(cid: String) {
        app?.let { LoversStore.get(it).open(cid) }
    }

    private var app: Context? = null

    fun init(ctx: Context) {
        app = ctx.applicationContext
    }

    /** 按聊天单独存的设置（LookStore 的 picks）。 */
    fun picks(): Map<String, String> = app?.let { LookStore.get(it).value.value.picks } ?: emptyMap()

    fun isFriend(cid: String): Boolean = app?.let { RelationStore.get(it).isFriend(cid) } ?: true

    /** 角色头像库：名字对图片路径。存在 LookStore 里（键是 lib:角色编号:名字），跟着备份走。 */
    fun avatarKey(cid: String, name: String) = "lib:$cid:$name"

    fun avatarLibrary(picks: Map<String, String>, cid: String): Map<String, String> {
        val prefix = avatarKey(cid, "")
        return picks.filter { it.key.startsWith(prefix) && it.value.isNotBlank() }
            .mapKeys { it.key.removePrefix(prefix) }
    }

    /** 线下模式“每轮自动生图”的开关，存在 LookStore 里，跟着备份走。 */
    fun offlineDrawKey(cid: String) = "offnai:$cid"

    /** 线下模式开了自动生图时，拼到线下提示词里。 */
    fun offlineDraw(cid: String): String {
        val ctx = app ?: return ""
        if (!Nai.load(ctx).enabled || LookStore.get(ctx).value.value.picks[offlineDrawKey(cid)] != "1") return ""
        return "\n\n# 生图指令\n" +
            "生图开关已开启。你【必须】在 \"chatResponse\" 数组中包含一个图片生成对象。\n" +
            "- 格式: {\"type\": \"naiimag\", \"prompt\": \"1girl, ... (详细的英文描述tags)\"}\n" +
            "- 内容: 提取当前剧情的视觉画面（地点、光线、动作、表情、穿着）。\n\n"
    }

    fun prompt(cid: String, name: String): String {
        val ctx = app ?: return ""
        val now = System.currentTimeMillis()
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
        return buildString {
            // 我建的约定所有角色都知道，角色建的只有它自己知道
            val plans = MemoryStore.get(ctx).items.value
                .filter { it.target > now && (it.author.isBlank() || it.author == name) }
                .sortedBy { it.target }
            if (plans.isEmpty()) {
                append("\n- **近期约定**: 目前没有特别的约定。\n")
            } else {
                append("\n# 近期约定与倒计时 (重要参考信息)\n")
                plans.forEach {
                    val diff = it.target - now
                    val days = diff / 86_400_000L
                    val hours = diff / 3_600_000L
                    val left = if (days > 1) "还有 $days 天" else if (hours > 0) "还有 $hours 小时" else "就是现在！"
                    append("- **${it.text}**: $left (目标: ${time.format(Date(it.target))})\n")
                }
            }

            val space = LoversStore.get(ctx).spaces.value[cid]
            if (space == null) {
                append("- **情侣空间**: 未开启\n")
                append("  - 关系足够亲密时可以主动邀请: `{\"type\": \"lovers_space_invitation\"}`\n")
                append("  - 用户邀请你时必须回应: `{\"type\": \"lovers_space_response\", \"decision\": \"accept 或 reject\", \"responseText\": \"想说的话\"}`\n")
            } else {
                append("\n# 情侣空间 (已开启，你记得里面发生过的事)\n")
                if (space.start.isNotBlank()) append("- 在一起的第一天: ${space.start}\n")
                space.letters.sortedByDescending { it.time }.take(3).forEach {
                    append("- ${if (it.mine) "用户" else "你"}写的情书: ${it.text.take(200)}\n")
                }
                space.moments.sortedByDescending { it.time }.take(3).forEachIndexed { i, m ->
                    append("- [momentIndex $i] ${if (m.mine) "用户" else "你"}发的说说: ${m.text.take(200)}\n")
                    m.comments.takeLast(3).forEach {
                        append("  - ${if (it.mine) "用户" else "你"}评论: ${it.text.take(100)}\n")
                    }
                }
                space.questions.sortedByDescending { it.time }.take(3).forEach {
                    val asker = if (it.mine) "用户" else "你"
                    append("- 问答[编号 ${it.id}] ${asker}问「${it.text.take(100)}」答「${it.answer.take(100).ifBlank { "还没回答" }}」\n")
                }
                space.diaries.entries.sortedByDescending { it.key }.take(3).forEach { (day, d) ->
                    if (d.text.isNotBlank()) append("- $day 用户的日记(心情${d.mood}): ${d.text.take(200)}\n")
                    if (d.theirText.isNotBlank()) append("- $day 你的日记(心情${d.theirMood}): ${d.theirText.take(200)}\n")
                }
                space.focuses.sortedByDescending { it.time }.take(3).forEach {
                    val end = if (it.done) "完成了" else "中途结束"
                    append("- ${time.format(Date(it.time))} 一起专注「${it.task.take(50)}」${it.seconds / 60}分钟，$end\n")
                }
                space.photos.sortedByDescending { it.time }.take(3).forEach { p ->
                    append("- 相册照片(时间戳 ${p.time}): ${p.text.take(150)}\n")
                    p.comments.takeLast(2).forEach {
                        append("  - ${if (it.mine) "用户" else "你"}评论: ${it.text.take(100)}\n")
                    }
                }
                space.shares.sortedByDescending { it.time }.take(3).forEach {
                    append("- 你分享过: ${it.title.take(60)}\n")
                }
                space.days[java.time.LocalDate.now().toString()]?.takeLast(6)?.forEach {
                    append("- 你今天 ${it.time} ${it.text.take(80)}\n")
                }
                append(LoversActions.PROMPT)
            }

            val avatars = avatarLibrary(LookStore.get(ctx).value.value.picks, cid)
            if (avatars.isNotEmpty()) {
                append("\n# 你的头像库 (可以根据对话内容或心情更换头像)\n")
                avatars.keys.forEach { append("- ").append(it).append("\n") }
                append("- **更换头像**: `{\"type\": \"change_avatar\", \"name\": \"头像名\"}`(头像名需在头像库列表中)\n")
            }
            append(CoupleAvatar.prompt(ctx, cid))
            append(PetFlow.prompt(ctx, cid))

            append("\n- **更新状态**: `{\"type\": \"update_status\", \"status_text\": \"正在做的事\", \"is_busy\": false}` (is_busy: true为忙碌, false为空闲)\n")
            append(SpaceActions.prompt(SpaceStore.get(ctx).value.value, cid, name))
            if (Nai.load(ctx).enabled) {
                append("- 发布NovelAI真实图片动态: {\"type\": \"qzone_post\", \"postType\": \"naiimag\", \"publicText\": \"(可选)动态的配文\", \"prompt\": \"详细的英文描述词...\"}，")
                append("想发两张图时 prompt 写成数组 [\"图片1详细英文描述\", \"图片2详细英文描述\"]\n")
            }
            append(MusicChat.prompt(ctx as BaiyuApp, cid))

            append("\n- **最终手段**: 仅当对话让你感到严重不适、被冒犯或关系破裂时，才可使用 `{\"type\": \"block_user\"}` 拉黑用户。这是一个严肃操作。\n")

            append("\n**回忆与约定指令** (只在合适的时候用，放进 chatResponse 数组)\n")
            append("- **记录回忆**: `{\"type\": \"create_memory\", \"description\": \"用你的话记录下这个特殊瞬间。\"}`\n")
            append("- **创建约定/倒计时**: `{\"type\": \"create_countdown\", \"title\": \"约定的标题\", \"date\": \"YYYY-MM-DDTHH:mm:ss\"}`\n")
        }
    }

    /** 后台行动时额外告诉AI能怎么玩微博。 */
    fun weiboPrompt(cid: String, name: String): String =
        (app as? BaiyuApp)?.let { WeiboChatActions.prompt(it.weibo, cid, name) }.orEmpty()

    /** 从AI原文里找出回忆、约定、情侣空间、帖子评论、代付回应、换头像、换情头的指令并执行。 */
    fun apply(raw: String, cid: String, name: String, avatar: String): Noted {
        val ctx = app ?: return Noted()
        val items = items(raw)
        markAway(ctx, cid, items)
        val store = MemoryStore.get(ctx)
        var count = 0
        items.forEach { o ->
            when (o.optString("type")) {
                "create_memory" -> {
                    val text = o.optString("description").trim()
                    if (text.isNotEmpty()) {
                        store.add(text, author = name)
                        count++
                    }
                }
                "create_countdown" -> {
                    val title = o.optString("title").trim()
                    val at = runCatching {
                        SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.CHINA).parse(o.optString("date"))?.time
                    }.getOrNull()
                    if (title.isNotEmpty() && at != null && at > System.currentTimeMillis()) {
                        store.add(title, author = name, target = at)
                        count++
                    }
                }
            }
        }
        count += LoversActions.apply(LoversStore.get(ctx), cid, items)
        val (drawn, others) = items.partition {
            it.optString("type") == "qzone_post" && it.optString("postType") == NAI_POST
        }
        count += SpaceActions.apply(SpaceStore.get(ctx), cid, name, others)
        count += naiPosts(ctx as BaiyuApp, cid, drawn)
        count += comment(ctx, items) { name }
        count += WeiboChatActions.apply((ctx as BaiyuApp).weibo, cid, name, avatar, items)
        count += pay(ctx, cid, items)
        count += MusicChat.apply(ctx, cid, name, items)
        count += changeAvatar(ctx, cid, name, items)
        count += CoupleAvatar.apply(ctx, cid, name, items)
        count += PetFlow.apply(ctx, cid, name, items)
        if (items.any { it.optString("type") == "block_user" }) {
            RelationStore.get(ctx).set(cid, Relation.BLOCKED_BY_AI)
            count++
        }
        val answer = items.firstOrNull { it.optString("type") == "lovers_space_response" }
        return Noted(
            count,
            answer?.let { it.optString("decision") == "accept" },
            answer?.optString("responseText")?.trim().orEmpty()
        )
    }

    /** AI更新状态时记下是不是忙碌（顶部圆点用）。状态文字本身由回复解析存进消息里。 */
    private fun markAway(ctx: Context, cid: String, items: List<JSONObject>) {
        val o = items.lastOrNull {
            it.optString("type") == "update_status" && it.optString("status_text").isNotBlank()
        } ?: return
        LookStore.get(ctx).pick(
            StatusText.awayKey(cid),
            StatusText.awayValue(o.optString("status_text"), o.optBoolean("is_busy"))
        )
    }

    /** 角色发 NovelAI 图片动态：后台画好（最多两张）再发出去；画失败也照样发，文字里写明原因。 */
    private fun naiPosts(app: BaiyuApp, cid: String, posts: List<JSONObject>): Int {
        if (!Nai.load(app).enabled) return 0
        var count = 0
        posts.forEach { o ->
            val list = o.optJSONArray("prompt")
            val prompts = (
                if (list != null) (0 until list.length()).map { list.optString(it) }
                else listOf(o.optString("prompt"))
                ).map { it.trim() }.filter { it.isNotEmpty() }.take(2)
            if (prompts.isEmpty()) return@forEach
            count++
            CoroutineScope(Dispatchers.Main).launch {
                val draw = NaiDraw(app)
                val paths = mutableListOf<String>()
                var failed = ""
                for (p in prompts) {
                    try {
                        paths.add(draw.image(cid, p))
                    } catch (e: Exception) {
                        failed = e.message ?: "网络出错"
                    }
                }
                val words = o.optString("publicText").trim()
                val text = if (failed.isEmpty()) words else "$words\n[图片生成失败: $failed]".trim()
                val post = SpacePost(
                    newId(), cid, if (paths.isEmpty()) PostType.SHUOSHUO else PostType.IMAGE, text,
                    image = paths.firstOrNull().orEmpty(),
                    desc = if (paths.isEmpty()) "" else prompts.joinToString("\n"),
                    at = System.currentTimeMillis(),
                    more = paths.drop(1)
                )
                SpaceStore.get(app).update { s -> s.copy(posts = listOf(post) + s.posts, unread = s.unread + 1) }
            }
        }
        return count
    }

    /** 角色从头像库里挑一张换上：复制一份当新头像（以后删库里的图不影响），聊天里留一条提示。 */
    private fun changeAvatar(app: BaiyuApp, cid: String, name: String, items: List<JSONObject>): Int {
        val o = items.lastOrNull { it.optString("type") == "change_avatar" } ?: return 0
        val library = avatarLibrary(LookStore.get(app).value.value.picks, cid)
        val source = library[o.optString("name").trim()] ?: return 0
        CoroutineScope(Dispatchers.IO).launch {
            val path = app.avatars.saveFromUri(Uri.fromFile(File(source))) ?: return@launch
            app.db.characterDao().setAvatar(cid, path)
            app.db.messageDao().save(
                MessageEntity(
                    newId(), cid, "assistant", "[$name 更换了头像]", MessageStatus.DONE,
                    System.currentTimeMillis(), MessageType.PAT
                )
            )
        }
        return 1
    }

    /** 回应购物车代付：同意且余额够，就从角色手机的银行里扣钱并下单；余额不够请求继续等着。 */
    private fun pay(ctx: Context, cid: String, items: List<JSONObject>): Int {
        val o = items.firstOrNull { it.optString("type") == "cart_payment_response" } ?: return 0
        val store = TaobaoStore.get(ctx)
        val mine = store.value.value.requests.filter { it.chatId == cid }
        val request = mine.firstOrNull { it.id == o.optString("requestId") }
            ?: mine.lastOrNull { it.status == "pending" } ?: return 0
        if (request.status != "pending") return 0
        val note = o.optString("response_text").trim()
        when (o.optString("decision")) {
            "reject" -> store.answerRequest(request.id, "rejected", note)
            "accept" -> {
                val kk = KkStore.get(ctx)
                val key = "phone_$cid"
                val data = JSONObject(kk.monitors.value[key]?.toString() ?: "{}")
                val bank = data.optJSONObject("bank")
                val balance = bank?.optDouble("balance", 0.0) ?: 0.0
                if (bank == null || balance < request.total) {
                    store.answerRequest(request.id, "pending", "余额不足，没付成")
                } else {
                    val list = bank.optJSONArray("transactions") ?: JSONArray()
                    list.put(JSONObject().put("type", "支出").put("amount", request.total).put("description", "为“我”的桃宝购物车买单"))
                    bank.put("balance", balance - request.total).put("transactions", list)
                    kk.putMonitor(key, data)
                    store.answerRequest(request.id, "paid", note)
                }
            }
            else -> return 0
        }
        return 1
    }

    /** 群聊里成员评论帖子，返回写进去几条。名字对不上成员的不算。 */
    fun groupComments(raw: String, members: List<String>): Int {
        val ctx = app ?: return 0
        return comment(ctx, items(raw)) { o -> o.optString("name").takeIf { it in members }.orEmpty() }
    }

    private fun comment(ctx: Context, items: List<JSONObject>, who: (JSONObject) -> String): Int {
        val store = ForumStore.get(ctx)
        var count = 0
        items.filter { it.optString("type") == "forum_comment" }.forEachIndexed { i, o ->
            val id = o.optString("postId").trim()
            val text = o.optString("commentText").trim()
            val author = who(o)
            if (text.isEmpty() || author.isEmpty() || store.value.value.posts.none { it.id == id }) return@forEachIndexed
            store.addComments(id, listOf(ForumComment(newId(), author, text, System.currentTimeMillis() + i)))
            count++
        }
        return count
    }

    private fun items(raw: String): List<JSONObject> = runCatching {
        val whole = JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1))
        val a = whole.getJSONArray("chatResponse")
        (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }.getOrElse {
        Regex("\\{[^{}]*\\}").findAll(raw)
            .mapNotNull { m -> runCatching { JSONObject(m.value) }.getOrNull() }
            .toList()
    }
}
