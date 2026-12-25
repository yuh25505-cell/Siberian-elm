package com.baiyu.phone.domain

import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.entity.StickerEntity
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.data.settings.WalletStore
import com.baiyu.phone.domain.group.GroupAdminFlow
import com.baiyu.phone.domain.group.GroupAdminPrompt
import com.baiyu.phone.domain.group.GroupMeta
import com.baiyu.phone.domain.reply.Bubble
import com.baiyu.phone.domain.reply.BubblePreview
import com.baiyu.phone.domain.reply.HistoryFormatter
import com.baiyu.phone.domain.reply.ParsedReply
import com.baiyu.phone.domain.reply.Quote
import com.baiyu.phone.domain.reply.QuoteCodec
import com.baiyu.phone.domain.reply.RedPacketCodec
import com.baiyu.phone.domain.reply.ReplyParser
import com.baiyu.phone.domain.reply.TransferAction
import com.baiyu.phone.domain.reply.TransferCodec
import com.baiyu.phone.domain.reply.TransferStatus
import com.baiyu.phone.domain.reply.WaimaiCodec
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** 一次完整的“让AI回复”：拼提示词和历史、调用接口、把整段回复拆成多条气泡写进数据库。 */
class ReplyRunner(
    private val db: AppDatabase,
    private val client: ChatClient,
    private val wallet: WalletStore,
    private val nai: NaiDraw,
    private val onCall: (cid: String, requester: String, joins: List<String>) -> Unit = { _, _, _ -> }
) {
    private val packets = RedPacketFlow(db)
    private val polls = PollFlow(db)
    private val admins = GroupAdminFlow(db)

    /** 返回最后一条气泡的预览文字（用于列表和通知）；角色不存在时返回 null。被中途停止会抛出取消。 */
    suspend fun run(cid: String, cfg: ApiConfig): String? {
        val character = db.characterDao().get(cid) ?: return null
        if (character.isGroup) return runGroup(character, cfg)
        if (!ChatExtras.isFriend(cid)) return null
        val bookIds = character.linkedWorldBookIds.split(',').filter { it.isNotBlank() }
        val books = if (bookIds.isEmpty()) emptyList() else db.worldBookDao().getByIds(bookIds)
        val summaries = db.messageDao().summaryList(cid).map { it.content }
        val stickers = db.stickerDao().usableByAi(cid)
        val rows = db.messageDao().recentDone(cid, character.maxMemory.coerceAtLeast(1)).reversed()
        val history = HistoryFormatter.format(rows)
        val system = if (character.offlineEnabled) {
            PromptBuilder.offline(character, books, summaries)
        } else {
            val state = StatusText.of(
                ChatExtras.picks()[StatusText.key(cid)], db.messageDao().latestStatus(cid).first()
            )
            PromptBuilder.system(
                character,
                books,
                now = ChatContext.now(cid),
                stickers = stickers.map { it.name }.distinct(),
                summaries = summaries
            ) + TransferPrompt.BLOCK + ChatExtras.prompt(cid, character.name) +
                ChatExtras.weiboPrompt(cid, character.name) +
                "\n- **你当前的状态**: 【$state】\n" + nai.prompt(group = false)
        } + ChatContext.linked(db, cid)

        val id = newId()
        val t0 = System.currentTimeMillis()
        db.messageDao().save(MessageEntity(id, cid, "assistant", "", MessageStatus.PENDING, t0))

        try {
            val raw = client.complete(cfg, system, history)
            val parsed = ReplyParser.parse(raw, character.name)
            val noted = if (character.offlineEnabled) ChatExtras.Noted() else ChatExtras.apply(raw, cid, character.name, character.avatarPath)
            val preview = write(cid, id, t0, lovers(cid, parsed, noted), rows, character, stickers, noted.count)
            touch(cid, preview)
            return preview
        } catch (e: CancellationException) {
            withContext(NonCancellable) { db.messageDao().delete(id) }
            throw e
        } catch (e: Exception) {
            val shown = "回复失败：${e.message ?: "网络出错"}"
            db.messageDao().update(id, shown, MessageStatus.ERROR)
            touch(cid, shown)
            return shown
        }
    }

    /** 处理情侣空间邀请：对方回应我的邀请；已开通或已经邀请过的，不再出现重复邀请。 */
    private suspend fun lovers(cid: String, parsed: ParsedReply, noted: ChatExtras.Noted): ParsedReply {
        var bubbles = parsed.bubbles
        val accept = noted.accept
        if (accept != null) {
            db.messageDao().pendingInvite(cid, "user")?.let {
                db.messageDao().setExtra(it.id, if (accept) "accepted" else "rejected")
                if (accept) ChatExtras.openSpace(cid)
                val words = noted.reply.ifBlank { if (accept) "我同意啦" else "这次先不了" }
                bubbles = listOf(Bubble(MessageType.TEXT, words)) + bubbles
            }
        }
        if (ChatExtras.hasSpace(cid) || db.messageDao().pendingInvite(cid, "assistant") != null) {
            bubbles = bubbles.filterNot { it.type == MessageType.LOVERS_INVITE }
        }
        return parsed.copy(bubbles = bubbles)
    }

    /**
     * 群聊回复：一次请求，AI按成员本名交叉发言，每条气泡记下是哪个成员说的。
     * 名字对不上任何成员的气泡丢掉（提示词里已经禁止杂撰）；没写名字的气泡交给第一个成员。
     * 提示词末尾带红包说明和“当前红包状态”、投票说明、群管理状态和指令，
     * 成员可以发红包、抢红包、发起投票、投票、管理群。被禁言成员的发言会被拦下。
     */
    private suspend fun runGroup(group: CharacterEntity, cfg: ApiConfig): String? {
        val cid = group.id
        val members = group.members.split(',').filter { it.isNotBlank() }
            .mapNotNull { db.characterDao().get(it) }
        val stickers = db.stickerDao().usableByAi(cid)
        val rows = db.messageDao().recentDone(cid, group.maxMemory.coerceAtLeast(1)).reversed()
        val history = HistoryFormatter.format(rows, members.associate { it.id to it.name })
        val bookIds = group.linkedWorldBookIds.split(',').filter { it.isNotBlank() }
        val books = if (bookIds.isEmpty()) emptyList() else db.worldBookDao().getByIds(bookIds)
        val summaries = db.messageDao().summaryList(cid).map { it.content }
        val system = GroupPromptBuilder.system(group, members, stickers.map { it.name }.distinct(), ChatContext.now(cid)) +
            GroupMemoryPrompt.block(books, summaries) +
            RedPacketPrompt.BLOCK + RedPacketCodec.statusBlock(rows) + PollPrompt.BLOCK +
            WaimaiCodec.GROUP_PROMPT + GroupAdminPrompt.block(group, members) + nai.prompt(group = true) +
            ChatContext.linked(db, cid)

        val id = newId()
        val t0 = System.currentTimeMillis()
        db.messageDao().save(MessageEntity(id, cid, "assistant", "", MessageStatus.PENDING, t0))

        try {
            if (members.isEmpty()) throw IllegalStateException("群里已经没有成员了")
            val raw = client.complete(cfg, system, history)
            val parsed = ReplyParser.parse(raw, members.first().name, group = true)
            val commented = ChatExtras.groupComments(raw, members.map { it.name })
            val preview = writeGroup(cid, id, t0, parsed, rows, group, members, stickers, commented)
            touch(cid, preview)
            return preview
        } catch (e: CancellationException) {
            withContext(NonCancellable) { db.messageDao().delete(id) }
            throw e
        } catch (e: Exception) {
            val shown = "回复失败：${e.message ?: "网络出错"}"
            db.messageDao().update(id, shown, MessageStatus.ERROR)
            touch(cid, shown)
            return shown
        }
    }

    private suspend fun writeGroup(
        cid: String,
        pendingId: String,
        t0: Long,
        parsed: ParsedReply,
        rows: List<MessageEntity>,
        group: CharacterEntity,
        members: List<CharacterEntity>,
        stickers: List<StickerEntity>,
        commented: Int
    ): String {
        val dao = db.messageDao()
        val meta = GroupMeta.decode(group.groupMeta)
        callHook(cid, parsed, members)
        val answered = WaimaiCodec.apply(db, rows, parsed.waimai) { a ->
            members.firstOrNull { it.name == a.name }?.let { it.name to it.id }
        }
        val prepared = parsed.bubbles.mapNotNull { b ->
            val who = if (b.name.isBlank()) {
                members.first()
            } else {
                members.firstOrNull { it.name == b.name }
                    ?: members.firstOrNull { it.name.equals(b.name, ignoreCase = true) }
            } ?: return@mapNotNull null
            if (meta.isMuted(who.id)) return@mapNotNull null
            nai.fill(withStickerImage(withGroupQuote(b, rows, group, members), stickers), cid) to who
        }
        if (prepared.isEmpty()) {
            val grabbed = if (parsed.opens.isEmpty()) 0 else packets.applyOpens(cid, parsed.opens, members, t0 + 1)
            val voted = if (parsed.votes.isEmpty()) 0 else polls.applyVotes(cid, parsed.votes, members)
            val managed = if (parsed.groupOps.isEmpty()) 0 else admins.applyAi(cid, parsed.groupOps, t0 + 1)
            val called = parsed.callRequest != null || parsed.callJoins.isNotEmpty()
            if (grabbed > 0 || voted > 0 || managed > 0 || called || commented > 0 || answered > 0) {
                dao.delete(pendingId)
                return when {
                    grabbed > 0 -> "有成员领取了红包"
                    voted > 0 -> "有成员参与了投票"
                    managed > 0 -> "群管理有变动"
                    commented > 0 -> "有成员评论了帖子"
                    answered > 0 -> "有成员回应了代付请求"
                    else -> "发起了群视频"
                }
            }
            val shown = "回复失败：AI没有返回可显示的内容"
            dao.finish(pendingId, MessageType.TEXT, shown, "", MessageStatus.ERROR)
            return shown
        }
        prepared.forEachIndexed { i, (b, who) ->
            dao.save(
                MessageEntity(
                    if (i == 0) pendingId else newId(), cid, "assistant", b.content, MessageStatus.DONE,
                    t0 + i, b.type, b.extra, who.id
                )
            )
        }
        if (parsed.opens.isNotEmpty()) {
            packets.applyOpens(cid, parsed.opens, members, t0 + prepared.size + 1)
        }
        if (parsed.votes.isNotEmpty()) polls.applyVotes(cid, parsed.votes, members)
        if (parsed.groupOps.isNotEmpty()) admins.applyAi(cid, parsed.groupOps, t0 + prepared.size + 8)
        val (last, who) = prepared.last()
        return who.name + "：" + BubblePreview.of(last.type, last.content)
    }

    /** 群里有成员发起群视频或加入了群视频：交给通话功能（发起人名字对不上就算第一个成员）。 */
    private fun callHook(cid: String, parsed: ParsedReply, members: List<CharacterEntity>) {
        val req = parsed.callRequest
        val joins = parsed.callJoins.mapNotNull { n -> members.firstOrNull { it.name == n }?.id }
        if (req == null && joins.isEmpty()) return
        val who = members.firstOrNull { it.name == req?.name } ?: members.first()
        onCall(cid, if (req != null) who.name else "", joins)
    }

    /** 群聊里AI引用回复：被引用的是用户就写我的名字，是成员就写成员名。 */
    private fun withGroupQuote(
        b: Bubble,
        rows: List<MessageEntity>,
        group: CharacterEntity,
        members: List<CharacterEntity>
    ): Bubble {
        if (b.quoteTs == 0L) return b
        val target = rows.firstOrNull { it.createdAt == b.quoteTs } ?: return b
        val sender = if (target.role == "user") {
            group.myName.ifBlank { "我" }
        } else {
            members.firstOrNull { it.id == target.sender }?.name ?: "成员"
        }
        return b.copy(extra = QuoteCodec.encode(Quote(sender, target.content)))
    }

    /** 第一条气泡落在占位那一行，其余的依次往后排。线下模式下，文字气泡存成“叙事”种类。 */
    private suspend fun write(
        cid: String,
        pendingId: String,
        t0: Long,
        parsed: ParsedReply,
        rows: List<MessageEntity>,
        character: CharacterEntity,
        stickers: List<StickerEntity>,
        noted: Int
    ): String {
        val dao = db.messageDao()
        val offline = character.offlineEnabled
        val bubbles = parsed.bubbles
            .map { withQuote(it, rows, character) }
            .map { withStickerImage(it, stickers) }
            .map { nai.fill(it, cid) }
            .map { if (offline && it.type == MessageType.TEXT) it.copy(type = MessageType.OFFLINE) else it }
        val preview: String
        if (bubbles.isEmpty()) {
            if (parsed.actions.isNotEmpty() || parsed.waimai.isNotEmpty() || parsed.callRequest != null || noted > 0) {
                dao.delete(pendingId)
                preview = when {
                    parsed.callRequest != null -> "发起了视频通话"
                    parsed.actions.isNotEmpty() -> "已处理你的转账"
                    parsed.waimai.isNotEmpty() -> "已回应代付请求"
                    else -> "有新动态"
                }
            } else {
                preview = "回复失败：AI没有返回可显示的内容"
                dao.finish(pendingId, MessageType.TEXT, preview, "", MessageStatus.ERROR)
            }
        } else {
            bubbles.forEachIndexed { i, b ->
                if (i == 0) {
                    dao.finish(pendingId, b.type, b.content, b.extra, MessageStatus.DONE)
                } else {
                    dao.save(
                        MessageEntity(
                            newId(), cid, "assistant", b.content, MessageStatus.DONE,
                            t0 + i, b.type, b.extra
                        )
                    )
                }
            }
            preview = bubbles.last().let { BubblePreview.of(it.type, it.content) }
        }
        parsed.innerVoice?.let {
            dao.save(
                MessageEntity(
                    newId(), cid, "assistant", it, MessageStatus.DONE,
                    t0 + bubbles.size + 1, MessageType.INNER_VOICE
                )
            )
        }
        applyActions(cid, parsed.actions, t0 + bubbles.size + 2)
        WaimaiCodec.apply(db, rows, parsed.waimai) { character.name to "" }
        parsed.callRequest?.let { onCall(cid, it.name.ifBlank { character.name }, emptyList()) }
        return preview
    }

    /**
     * AI对用户转账的回应。收款：只改状态；拒收：改状态、把钱退回我的钱包、聊天里多一张“转账已被拒收”的退款卡片。
     * 按时间戳找，找不到（AI没写对）就取最近一条还没处理的；已经处理过的不会再动。
     */
    private suspend fun applyActions(cid: String, actions: List<TransferAction>, at: Long) {
        val dao = db.messageDao()
        actions.forEachIndexed { i, a ->
            val exact = if (a.forTs > 0) dao.transferAt(cid, a.forTs) else null
            val target = exact ?: dao.latestPendingUserTransfer(cid) ?: return@forEachIndexed
            val info = TransferCodec.decode(target.extra) ?: return@forEachIndexed
            if (target.role != "user" || info.refund || info.status != TransferStatus.PENDING) {
                return@forEachIndexed
            }
            if (a.accept) {
                dao.setExtra(target.id, TransferCodec.withStatus(target.extra, TransferStatus.ACCEPTED))
            } else {
                dao.setExtra(target.id, TransferCodec.withStatus(target.extra, TransferStatus.DECLINED))
                wallet.add(info.amount)
                dao.save(
                    MessageEntity(
                        newId(), cid, "assistant", "转账已被拒收", MessageStatus.DONE, at + i,
                        MessageType.TRANSFER, TransferCodec.encode(info.amount, TransferStatus.DECLINED, true)
                    )
                )
            }
        }
    }

    /** AI引用回复：按时间戳找到被引用的那条，把“谁说的 + 原文”记进补充内容。找不到就当普通回复。 */
    private fun withQuote(b: Bubble, rows: List<MessageEntity>, character: CharacterEntity): Bubble {
        if (b.quoteTs == 0L) return b
        val target = rows.firstOrNull { it.createdAt == b.quoteTs } ?: return b
        val sender = if (target.role == "user") character.myName.ifBlank { "我" } else character.name
        return b.copy(extra = QuoteCodec.encode(Quote(sender, target.content)))
    }

    /** AI发表情：按名字在表情库里找到图片，把图片来源记进补充内容。库里没有这个名字就只显示名字。 */
    private fun withStickerImage(b: Bubble, stickers: List<StickerEntity>): Bubble {
        if (b.type != MessageType.STICKER) return b
        val name = b.content.trim()
        val hit = stickers.firstOrNull { it.name == name }
            ?: stickers.firstOrNull { it.name.equals(name, ignoreCase = true) }
        return if (hit != null) b.copy(extra = hit.source) else b
    }

    private suspend fun touch(cid: String, text: String) {
        db.characterDao().touch(cid, text.take(60), System.currentTimeMillis())
    }
}
