package com.baiyu.phone.data.repo

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.room.withTransaction
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.settings.WalletStore
import com.baiyu.phone.domain.PollFlow
import com.baiyu.phone.domain.RedPacketFlow
import com.baiyu.phone.domain.reply.BubblePreview
import com.baiyu.phone.domain.reply.RedPacket
import com.baiyu.phone.domain.reply.TransferCodec
import com.baiyu.phone.domain.reply.TransferStatus
import kotlinx.coroutines.flow.Flow

/** 聊天消息的存取，界面只通过它读写，不直接碰数据库。 */
class ChatRepository(private val db: AppDatabase, private val wallet: WalletStore) {

    private val characterDao get() = db.characterDao()
    private val messageDao get() = db.messageDao()
    private val packets = RedPacketFlow(db)
    private val polls = PollFlow(db)

    fun messages(cid: String): Flow<PagingData<MessageEntity>> =
        Pager(PagingConfig(pageSize = 40, initialLoadSize = 60, enablePlaceholders = false)) {
            messageDao.pagingSource(cid)
        }.flow

    fun isBusy(cid: String): Flow<Boolean> = messageDao.busy(cid)

    fun innerVoices(cid: String): Flow<List<MessageEntity>> = messageDao.innerVoices(cid)

    suspend fun clearInnerVoices(cid: String) = messageDao.clearInnerVoices(cid)

    /**
     * 建群（照网页版）：群名、成员（编号 对 本名）。我的名字默认“我”、我的设定默认“我是谁呀。”、记忆条数默认 10；
     * 聊天里先放一条系统提示“你创建了群聊，并邀请了 “A”、“B” 加入群聊。”。返回新群的编号。
     */
    suspend fun createGroup(name: String, members: List<Pair<String, String>>): String {
        val now = System.currentTimeMillis()
        val id = newId()
        val notice = "你创建了群聊，并邀请了 " +
            members.joinToString("、") { "“${it.second}”" } + " 加入群聊。"
        db.withTransaction {
            characterDao.save(
                CharacterEntity(
                    id = id,
                    name = name.ifBlank { "我们的群聊" },
                    myName = "我",
                    myPersona = "我是谁呀。",
                    maxMemory = 10,
                    lastPreview = notice.take(60),
                    updatedAt = now,
                    createdAt = now,
                    isGroup = true,
                    members = members.joinToString(",") { it.first }
                )
            )
            messageDao.save(
                MessageEntity(newId(), id, "user", notice, MessageStatus.DONE, now, MessageType.SYSTEM)
            )
        }
        return id
    }

    /** quote：引用回复时被引用消息的编码（空表示没有引用）。 */
    suspend fun addUserMessage(cid: String, text: String, quote: String = "") {
        val now = System.currentTimeMillis()
        db.withTransaction {
            messageDao.save(
                MessageEntity(newId(), cid, "user", text, MessageStatus.DONE, now, MessageType.TEXT, quote)
            )
            characterDao.touch(cid, text.take(60), now)
        }
    }

    /** 用户发表情/照片/语音：表情的 extra 存图片来源，照片和语音的 content 是文字内容。 */
    suspend fun addUserItem(cid: String, type: String, content: String, extra: String = "") {
        val now = System.currentTimeMillis()
        db.withTransaction {
            messageDao.save(
                MessageEntity(newId(), cid, "user", content, MessageStatus.DONE, now, type, extra)
            )
            characterDao.touch(cid, BubblePreview.of(type, content).take(60), now)
        }
    }

    /**
     * 用户拍一拍：聊天里显示“我 拍了拍 “名字” 后缀”，补充内容里存一句给AI看的提示（和网页版一样要对方回应）。
     * 和别的消息一样，只放进聊天，要点“等待回复”AI才会回。
     */
    suspend fun addUserPat(cid: String, characterName: String, suffix: String) {
        val now = System.currentTimeMillis()
        val tail = if (suffix.isBlank()) "" else " " + suffix.trim()
        val shown = "我 拍了拍 “$characterName”$tail"
        val hint = "[系统提示：用户（我）刚刚拍了拍你（$characterName）$tail。请你对此作出回应。]"
        db.withTransaction {
            messageDao.save(
                MessageEntity(newId(), cid, "user", shown, MessageStatus.DONE, now, MessageType.PAT, hint)
            )
            characterDao.touch(cid, shown.take(60), now)
        }
    }

    /**
     * 群里用户拍一拍某个成员：聊天里显示“我的群名 拍了拍 “成员群名” 后缀”，
     * 补充内容里存给AI看的提示（用成员本名，AI按本名认人），也要点“等待回复”后成员才回应。
     */
    suspend fun addGroupPat(cid: String, myName: String, memberShown: String, memberRealName: String, suffix: String) {
        val now = System.currentTimeMillis()
        val tail = if (suffix.isBlank()) "" else " " + suffix.trim()
        val shown = "$myName 拍了拍 “$memberShown”$tail"
        val hint = "[系统提示：用户（$myName）刚刚拍了拍群成员“$memberRealName”$tail。请“$memberRealName”对此作出回应。]"
        db.withTransaction {
            messageDao.save(
                MessageEntity(newId(), cid, "user", shown, MessageStatus.DONE, now, MessageType.PAT, hint)
            )
            characterDao.touch(cid, shown.take(60), now)
        }
    }

    /** 用户给角色转账：先从我的钱包扣钱，余额不够返回 false。成功后记一条钱包明细。 */
    suspend fun sendTransfer(cid: String, amount: Double, note: String, label: String = "转账给 "): Boolean {
        val target = characterDao.get(cid)
        val receiver = if (target?.isGroup == true) "群聊" else target?.name ?: "对方"
        if (!wallet.spend(amount)) return false
        val now = System.currentTimeMillis()
        try {
            db.withTransaction {
                messageDao.save(
                    MessageEntity(
                        newId(), cid, "user", note, MessageStatus.DONE, now,
                        MessageType.TRANSFER, TransferCodec.encode(amount)
                    )
                )
                characterDao.touch(cid, BubblePreview.of(MessageType.TRANSFER, note), now)
            }
        } catch (e: Exception) {
            wallet.add(amount)
            throw e
        }
        wallet.record(-amount, label + receiver)
        return true
    }

    /**
     * 用户处理AI发来的转账。收款：钱进我的钱包；退还：不动钱，聊天里多一张“已拒收对方转账”的退款卡片。
     * 只有“AI发的、还没处理的”转账才能处理。
     */
    suspend fun respondTransfer(cid: String, m: MessageEntity, accept: Boolean) {
        val info = TransferCodec.decode(m.extra) ?: return
        if (m.role != "assistant" || info.refund || info.status != TransferStatus.PENDING) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (accept) {
                messageDao.setExtra(m.id, TransferCodec.withStatus(m.extra, TransferStatus.ACCEPTED))
            } else {
                messageDao.setExtra(m.id, TransferCodec.withStatus(m.extra, TransferStatus.DECLINED))
                messageDao.save(
                    MessageEntity(
                        newId(), cid, "user", "已拒收对方转账", MessageStatus.DONE, now,
                        MessageType.TRANSFER, TransferCodec.encode(info.amount, TransferStatus.DECLINED, true)
                    )
                )
                characterDao.touch(cid, BubblePreview.of(MessageType.TRANSFER, ""), now)
            }
        }
        if (accept) {
            val sender = m.sender.ifBlank { characterDao.get(cid)?.name ?: "对方" }
            wallet.add(info.amount, "收到来自 $sender 的转账")
        }
    }

    /** 用户在群里发红包（拼手气或专属）。和网页版一样只放进聊天，不动我的钱包。 */
    suspend fun sendRedPacket(cid: String, p: RedPacket, greeting: String) =
        packets.sendByUser(cid, p, greeting)

    /** 用户领群红包。领不了（已领完/已领过/专属不是给我）返回 null。 */
    suspend fun claimRedPacket(cid: String, m: MessageEntity, myName: String): RedPacketFlow.Result? =
        packets.claim(cid, m, myName, null, System.currentTimeMillis())

    /** 用户在群里发起投票。和网页版一样只放进聊天，不会让AI回复。 */
    suspend fun sendPoll(cid: String, question: String, options: List<String>, myName: String) =
        polls.sendByUser(cid, question, options, myName)

    /** 用户投票（改选也行）。 */
    suspend fun votePoll(cid: String, m: MessageEntity, myName: String, choice: String) =
        polls.userVote(cid, m, myName, choice)

    /** 用户结束投票。 */
    suspend fun endPoll(cid: String, m: MessageEntity) = polls.end(cid, m)

    suspend fun edit(cid: String, id: String, text: String) {
        messageDao.setContent(id, text)
        refreshPreview(cid)
    }

    /**
     * 编辑并拆分：第一段改在原消息上（类型不变），后面的每段变成紧跟在后面的新文字消息，发送人和原消息一样。
     * 原消息之后的聊天整体往后挨几毫秒，给新消息腾位置（网页版也是重新分配时间）。
     */
    suspend fun editMany(cid: String, m: MessageEntity, texts: List<String>) {
        val first = texts.firstOrNull() ?: return
        val rest = texts.drop(1)
        if (rest.isEmpty()) {
            edit(cid, m.id, first)
            return
        }
        db.withTransaction {
            messageDao.sinceDone(cid, m.createdAt).forEach {
                messageDao.save(it.copy(createdAt = it.createdAt + rest.size))
            }
            messageDao.setContent(m.id, first)
            rest.forEachIndexed { i, t ->
                messageDao.save(
                    MessageEntity(
                        newId(), cid, m.role, t, MessageStatus.DONE, m.createdAt + i + 1,
                        MessageType.TEXT, "", m.sender
                    )
                )
            }
        }
        refreshPreview(cid)
    }

    suspend fun delete(cid: String, ids: Collection<String>) {
        ids.chunked(500).forEach { messageDao.deleteMany(it) }
        refreshPreview(cid)
    }

    /** 撤回：发出 2 分钟内可以撤回，超时返回 false。文字的原话留在补充内容里，别的类型只记类型；AI只会知道“用户撤回了一条消息”。 */
    suspend fun recall(cid: String, m: MessageEntity): Boolean {
        if (System.currentTimeMillis() - m.createdAt > RECALL_LIMIT_MS) return false
        val original = if (m.type == MessageType.TEXT) m.content else RECALL_TYPE_MARK + m.type
        messageDao.finish(m.id, MessageType.RECALLED, "你撤回了一条消息", original, MessageStatus.DONE)
        refreshPreview(cid)
        return true
    }

    /** 重新生成：把AI最后连着的那一轮回复（含心声、出错的）删掉。最后一条不是AI发的就返回 false。 */
    suspend fun removeLastAiTurn(cid: String): Boolean {
        val ids = messageDao.recentAll(cid, 200).takeWhile { it.role == "assistant" }.map { it.id }
        if (ids.isEmpty()) return false
        delete(cid, ids)
        return true
    }

    suspend fun dropInterrupted() = messageDao.dropPending()

    private suspend fun refreshPreview(cid: String) {
        val last = messageDao.recentAll(cid, 10)
            .firstOrNull { it.type != MessageType.INNER_VOICE && it.type != MessageType.HINT }
        if (last == null) {
            characterDao.touch(cid, "", System.currentTimeMillis())
        } else {
            characterDao.touch(cid, BubblePreview.of(last.type, last.content).take(60), last.createdAt)
        }
    }

    companion object {
        /** 撤回的不是文字时，补充内容里用这个记号加类型名。 */
        const val RECALL_TYPE_MARK = "\u0001"
        private const val RECALL_LIMIT_MS = 2 * 60 * 1000L
    }
}
