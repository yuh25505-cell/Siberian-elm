package com.baiyu.phone.domain.reply

import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.domain.group.GroupOp
import com.baiyu.phone.domain.group.GroupOpKind
import com.baiyu.phone.ui.chat.ShareLink
import com.baiyu.phone.ui.chat.ShareLinkCodec
import org.json.JSONArray
import org.json.JSONObject

/**
 * 把AI回的整段文字拆成气泡。顺序和网页版一致：
 * 1. 去掉代码块标记，取第一个 { 到最后一个 }，按 {chatResponse, innerVoice} 解析
 * 2. 不行就当数组解析，再不行就把里面所有独立的 {...} 都捞出来
 * 3. 都不行，整段当一条文字
 * 收款/拒收转账的指令不变成气泡，单独收进 actions；回应外卖代付的指令收进 waimai。
 * 群聊（group = true）：每条指令里的 name 是发言的成员本名，记进气泡的 name；
 * 发红包变成红包气泡，发起投票变成投票气泡；抢红包（open_red_packet）、投票（vote）不变成气泡，
 * 分别收进 opens 和 votes；群管理指令（踢人、禁言、解禁、设管理员、设头衔、改公告）收进 groupOps。
 */
object ReplyParser {

    fun parse(raw: String, characterName: String, group: Boolean = false): ParsedReply {
        var items: List<Any>? = null
        var inner: String? = null

        try {
            val obj = JSONObject(cut(raw))
            val arr = obj.optJSONArray("chatResponse")
            if (arr != null) items = (0 until arr.length()).mapNotNull { arr.opt(it) }
            val iv = obj.optJSONObject("innerVoice")
            if (iv != null) {
                inner = iv.toString()
            } else if (obj.has("thoughts") && obj.has("behavior")) {
                inner = obj.toString()
            }
        } catch (_: Exception) {
            items = null
        }

        if (items.isNullOrEmpty() && inner == null) items = legacy(raw)

        val actions = ArrayList<TransferAction>()
        val opens = ArrayList<PacketOpen>()
        val votes = ArrayList<PollVote>()
        val ops = ArrayList<GroupOp>()
        val joins = ArrayList<String>()
        val waimai = ArrayList<WaimaiAction>()
        var call: CallRequest? = null
        val bubbles = (items ?: emptyList()).mapNotNull { item ->
            val action = toAction(item)
            val kind = (item as? JSONObject)?.optString("type").orEmpty()
            if (action != null) {
                actions.add(action)
                null
            } else if (kind == "waimai_response") {
                val o = item as JSONObject
                val state = o.optString("status")
                if (state == WaimaiCodec.PAID || state == WaimaiCodec.REJECTED) {
                    waimai.add(
                        WaimaiAction(o.optLong("for_timestamp"), state == WaimaiCodec.PAID, o.optString("name").trim())
                    )
                }
                null
            } else if (kind == "video_call_request" || kind == "group_call_request") {
                call = CallRequest((item as JSONObject).optString("name").trim())
                null
            } else if (kind == "group_call_response" || kind == "video_call_response") {
                val o = item as JSONObject
                if (o.optString("decision") == "join") joins.add(o.optString("name").trim())
                null
            } else if (group && item is JSONObject) {
                val who = item.optString("name").trim()
                when (val type = item.optString("type")) {
                    "open_red_packet" -> {
                        opens.add(PacketOpen(who, item.optLong("packet_timestamp")))
                        null
                    }
                    "vote" -> {
                        votes.add(PollVote(who, item.optLong("poll_timestamp"), item.optString("choice").trim()))
                        null
                    }
                    in GroupOpKind.AI_KINDS -> {
                        val text = if (type == GroupOpKind.TITLE) item.optString("title") else item.optString("content")
                        ops.add(
                            GroupOp(type, who, item.optString("targetName").trim(), item.optBoolean("isAdmin"), text.trim())
                        )
                        null
                    }
                    else -> toBubble(item, who.ifBlank { characterName }, true)?.copy(name = who)
                }
            } else {
                toBubble(item, characterName, false)
            }
        }
        return ParsedReply(bubbles, if (group) null else inner, actions, opens, votes, ops, call, joins, waimai)
    }

    private fun cut(raw: String): String {
        var s = raw.trim()
            .replace(Regex("^```(json)?\\s*"), "")
            .replace(Regex("```$"), "")
            .trim()
        val first = s.indexOf('{')
        val last = s.lastIndexOf('}')
        if (first != -1 && last > first) s = s.substring(first, last + 1)
        return s
    }

    private fun legacy(raw: String): List<Any> {
        val t = raw.trim()
        if (t.startsWith("[") && t.endsWith("]")) {
            try {
                val arr = JSONArray(t)
                return (0 until arr.length()).mapNotNull { arr.opt(it) }
            } catch (_: Exception) {
            }
        }
        val found = Regex("\\{[^{}]*\\}").findAll(t).mapNotNull {
            try {
                JSONObject(it.value)
            } catch (_: Exception) {
                null
            }
        }.toList()
        if (found.isNotEmpty()) return found
        return listOf(JSONObject().put("type", "text").put("content", raw.trim()))
    }

    private fun toAction(item: Any): TransferAction? {
        if (item !is JSONObject) return null
        return when (item.optString("type")) {
            "accept_transfer" -> TransferAction(item.optLong("for_timestamp"), true)
            "decline_transfer" -> TransferAction(item.optLong("for_timestamp"), false)
            else -> null
        }
    }

    /** 群里AI发红包：拼手气要有个数且每个不少于 0.01 元；专属要有接收人。不合规矩的丢掉。 */
    private fun toRedPacket(item: JSONObject, sender: String): Bubble? {
        val amount = RedPacketCodec.round2(item.optDouble("amount", 0.0))
        val greeting = item.optString("greeting").trim()
        if (item.optString("packetType") == RedPacketCodec.DIRECT) {
            val receiver = item.optString("receiver").trim()
            if (amount < 0.01 || receiver.isEmpty()) return null
            val p = RedPacket(RedPacketCodec.DIRECT, amount, 1, receiver, sender)
            return Bubble(MessageType.RED_PACKET, greeting.ifBlank { "给你准备了一个红包" }, RedPacketCodec.encode(p))
        }
        val count = item.optInt("count", 1).coerceIn(1, 200)
        if (amount < 0.01 || Math.round(amount * 100) < count) return null
        val p = RedPacket(RedPacketCodec.LUCKY, amount, count, "", sender)
        return Bubble(MessageType.RED_PACKET, greeting.ifBlank { "恭喜发财，大吉大利！" }, RedPacketCodec.encode(p))
    }

    /**
     * 群里AI发起投票：选项照网页版是用换行隔开的一段文字，数组也认。
     * 问题是空的、有效选项不到 2 个的丢掉。
     */
    private fun toPoll(item: JSONObject, sender: String): Bubble? {
        val question = item.optString("question").trim()
        val raw = item.opt("options")
        val options = when (raw) {
            is JSONArray -> (0 until raw.length()).map { raw.optString(it).trim() }
            is String -> raw.split("\n", "\\n").map { it.trim() }
            else -> emptyList()
        }.filter { it.isNotEmpty() }.distinct()
        if (question.isEmpty() || options.size < 2) return null
        val poll = Poll(question, options, emptyMap(), false, sender)
        return Bubble(MessageType.POLL, question, PollCodec.encode(poll))
    }

    private fun toBubble(item: Any, name: String, group: Boolean): Bubble? {
        if (item is String) return item.trim().takeIf { it.isNotEmpty() }?.let { Bubble(MessageType.TEXT, it) }
        if (item !is JSONObject) return null
        val content = item.optString("content").ifBlank { item.optString("message") }.trim()
        return when (item.optString("type", "text").ifBlank { "text" }) {
            "text" -> content.takeIf { it.isNotEmpty() }?.let { Bubble(MessageType.TEXT, it) }
            "voice_message" -> content.takeIf { it.isNotEmpty() }?.let { Bubble(MessageType.VOICE, it) }
            "sticker" -> item.optString("sticker_name").trim().takeIf { it.isNotEmpty() }
                ?.let { Bubble(MessageType.STICKER, it) }
            "ai_image" -> item.optString("description").trim().takeIf { it.isNotEmpty() }
                ?.let { Bubble(MessageType.IMAGE, it) }
            "naiimag" -> Bubble(MessageType.NAI_IMAGE, item.optString("prompt").trim().ifEmpty { "a beautiful scene" })
            "share_link" -> item.optString("title").trim().takeIf { it.isNotEmpty() }?.let { title ->
                val link = ShareLink(
                    title,
                    item.optString("description").trim(),
                    item.optString("source_name").trim(),
                    content
                )
                Bubble(MessageType.TEXT, ShareLinkCodec.forAi(link), ShareLinkCodec.encode(link))
            }
            "quote_reply" -> item.optString("reply_content").trim().takeIf { it.isNotEmpty() }
                ?.let { Bubble(MessageType.TEXT, it, "", item.optLong("target_timestamp")) }
            "send_and_recall" -> content.takeIf { it.isNotEmpty() }
                ?.let { Bubble(MessageType.RECALLED, "对方撤回了一条消息", it) }
            "system_message" ->
                if (group) content.takeIf { it.isNotEmpty() }?.let { Bubble(MessageType.SYSTEM, it) } else null
            "pat_user" -> Bubble(
                MessageType.PAT,
                "$name 拍了拍我" + item.optString("suffix").trim().let { if (it.isEmpty()) "" else " $it" }
            )
            "lovers_space_invitation" ->
                if (group) null else Bubble(MessageType.LOVERS_INVITE, "$name 向你发出了一个情侣空间邀请", "pending")
            "update_status" -> item.optString("status_text").trim().takeIf { !group && it.isNotEmpty() }
                ?.let { Bubble(MessageType.STATUS, "[${name}的状态已更新为: $it]", it.take(30)) }
            "red_packet" -> if (group) toRedPacket(item, name) else null
            "poll" -> if (group) toPoll(item, name) else null
            "transfer" -> {
                val amount = Math.round(item.optDouble("amount", 0.0) * 100) / 100.0
                if (amount >= 0.01) {
                    Bubble(MessageType.TRANSFER, item.optString("note").trim(), TransferCodec.encode(amount))
                } else {
                    null
                }
            }
            "waimai_request" -> {
                val product = item.optString("productInfo").trim()
                val amount = Math.round(item.optDouble("amount", 0.0) * 100) / 100.0
                if (product.isNotEmpty() && amount >= 0.01) {
                    Bubble(MessageType.WAIMAI, product, WaimaiCodec.create(amount))
                } else {
                    null
                }
            }
            else -> null
        }
    }
}
