package com.baiyu.phone.domain

import androidx.room.withTransaction
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.domain.reply.PacketOpen
import com.baiyu.phone.domain.reply.RedPacket
import com.baiyu.phone.domain.reply.RedPacketClaimer
import com.baiyu.phone.domain.reply.RedPacketCodec

/**
 * 群红包的业务流程：用户发红包、用户领红包、AI成员抢红包。
 * 领完红包后，聊天里多出居中的系统提示（谁领了、红包领完了），再多一条只给AI看的隐藏提示，让AI对结果发表评论。
 */
class RedPacketFlow(private val db: AppDatabase) {

    /** 领取结果：领到多少钱，以及红包更新后的内容（界面用来立刻显示详情）。 */
    data class Result(val amount: Double, val extra: String)

    /** 用户发红包：和网页版一样，只放进聊天，不动钱包。 */
    suspend fun sendByUser(cid: String, p: RedPacket, greeting: String) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            db.messageDao().save(
                MessageEntity(
                    newId(), cid, "user", greeting, MessageStatus.DONE, now,
                    MessageType.RED_PACKET, RedPacketCodec.encode(p), ""
                )
            )
            db.characterDao().touch(cid, "[红包]", now)
        }
    }

    /**
     * 领红包。who 是领的人在群里的名字；memberId 不为空表示是AI成员抢的，为空表示是用户领的。
     * 领不了（已领完、已领过、专属不是给他的、红包找不到）返回 null，什么都不改。
     */
    suspend fun claim(cid: String, packetMsg: MessageEntity, who: String, memberId: String?, at: Long): Result? {
        val p = RedPacketCodec.decode(packetMsg.extra) ?: return null
        val (next, got) = RedPacketClaimer.claim(p, who) ?: return null
        val byAi = memberId != null
        val role = if (byAi) "assistant" else "user"
        val sender = memberId.orEmpty()
        db.withTransaction {
            val dao = db.messageDao()
            dao.setExtra(packetMsg.id, RedPacketCodec.encode(next))
            var t = at
            if (byAi) {
                dao.save(notice(cid, "$who 领取了 ${p.sender} 的红包", role, sender, t++))
            }
            if (next.finished) {
                dao.save(notice(cid, "${p.sender} 的红包已被领完", role, sender, t++))
            }
            val hint = if (byAi) aiHint(who, got, next) else userHint(who, packetMsg, p, next)
            dao.save(
                MessageEntity(newId(), cid, role, hint, MessageStatus.DONE, t, MessageType.HINT, "", "")
            )
        }
        return Result(got, RedPacketCodec.encode(next))
    }

    /** 处理AI回复里的“抢红包”指令，返回成功抢到的个数。名字对不上成员、找不到红包、领不了的都跳过。 */
    suspend fun applyOpens(cid: String, opens: List<PacketOpen>, members: List<CharacterEntity>, at: Long): Int {
        var done = 0
        for (o in opens) {
            val who = members.firstOrNull { it.name == o.name }
                ?: members.firstOrNull { it.name.equals(o.name, ignoreCase = true) }
                ?: continue
            val m = db.messageDao().packetAt(cid, o.packetTs) ?: continue
            if (claim(cid, m, who.name, who.id, at + done * 4L) != null) done++
        }
        return done
    }

    private fun notice(cid: String, text: String, role: String, sender: String, at: Long) =
        MessageEntity(newId(), cid, role, text, MessageStatus.DONE, at, MessageType.SYSTEM, "", sender)

    private fun kingText(next: RedPacket): String =
        next.luckyKing()?.let { " 手气王是 ${it.first}！" }.orEmpty()

    private fun userHint(me: String, m: MessageEntity, p: RedPacket, next: RedPacket): String =
        if (next.finished) {
            "[系统提示：用户 ($me) 领取了最后一个红包，现在 ${p.sender} 的红包已被领完。${kingText(next)} 请对此事件发表评论。]"
        } else {
            "[系统提示：用户 ($me) 刚刚领取了红包 (时间戳: ${m.createdAt})。红包还未领完。]"
        }

    private fun aiHint(who: String, got: Double, next: RedPacket): String = buildString {
        append("[系统提示：你 ($who) 成功抢到了 ${RedPacketCodec.money(got)} 元。")
        if (next.finished) append(" 红包已被领完。").append(kingText(next))
        append(" 请根据这个结果发表你的评论。]")
    }
}
