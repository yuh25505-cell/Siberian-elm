package com.baiyu.phone.domain

import androidx.room.withTransaction
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.domain.reply.Poll
import com.baiyu.phone.domain.reply.PollCodec
import com.baiyu.phone.domain.reply.PollVote

/**
 * 群投票的业务流程：用户发起、用户投票、用户结束、AI成员投票。
 * 照网页版：用户投票和结束投票会多一条只给AI看的隐藏提示；AI成员投票只改结果，不产生新消息。
 */
class PollFlow(private val db: AppDatabase) {

    /** 用户发起投票：放进聊天，不会让AI回复。 */
    suspend fun sendByUser(cid: String, question: String, options: List<String>, me: String) {
        val now = System.currentTimeMillis()
        val poll = Poll(question, options, emptyMap(), false, me)
        db.withTransaction {
            db.messageDao().save(
                MessageEntity(
                    newId(), cid, "user", question, MessageStatus.DONE, now,
                    MessageType.POLL, PollCodec.encode(poll), ""
                )
            )
            db.characterDao().touch(cid, "[投票]", now)
        }
    }

    /** 用户投票（改选也行）。投的还是原来的选项、投票已结束、选项不存在时返回 false，什么都不改。 */
    suspend fun userVote(cid: String, m: MessageEntity, me: String, choice: String): Boolean {
        val poll = PollCodec.decode(m.extra) ?: return false
        val next = PollCodec.vote(poll, me, choice) ?: return false
        db.withTransaction {
            db.messageDao().setExtra(m.id, PollCodec.encode(next))
            db.messageDao().save(hint(cid, "[系统提示：用户 ($me) 刚刚投票给了 “$choice”。]"))
        }
        return true
    }

    /** 用户结束投票：以后谁都不能再投，并告诉AI最终结果。已经结束的返回 false。 */
    suspend fun end(cid: String, m: MessageEntity): Boolean {
        val poll = PollCodec.decode(m.extra) ?: return false
        if (poll.closed) return false
        val next = poll.copy(closed = true)
        db.withTransaction {
            db.messageDao().setExtra(m.id, PollCodec.encode(next))
            db.messageDao().save(
                hint(cid, "[系统提示：用户手动结束了投票！最终结果为：${PollCodec.summary(next)}。]")
            )
        }
        return true
    }

    /**
     * 处理AI回复里的“投票”指令，返回成功投出的个数。
     * 名字对不上成员、找不到投票、投票已结束、选项对不上、投的还是原来的选项，都跳过。
     */
    suspend fun applyVotes(cid: String, votes: List<PollVote>, members: List<CharacterEntity>): Int {
        var done = 0
        for (v in votes) {
            val who = members.firstOrNull { it.name == v.name }
                ?: members.firstOrNull { it.name.equals(v.name, ignoreCase = true) }
                ?: continue
            val m = db.messageDao().pollAt(cid, v.pollTs) ?: continue
            val poll = PollCodec.decode(m.extra) ?: continue
            val option = PollCodec.resolveOption(poll, v.choice) ?: continue
            val next = PollCodec.vote(poll, who.name, option) ?: continue
            db.messageDao().setExtra(m.id, PollCodec.encode(next))
            done++
        }
        return done
    }

    private fun hint(cid: String, text: String) =
        MessageEntity(newId(), cid, "user", text, MessageStatus.DONE, System.currentTimeMillis(), MessageType.HINT, "", "")
}
