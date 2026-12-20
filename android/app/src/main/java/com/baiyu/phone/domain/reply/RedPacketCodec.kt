package com.baiyu.phone.domain.reply

import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageType
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * 一个群红包。kind：lucky 拼手气 / direct 专属（只有 receiver 能领）。
 * 金额用元，内部算账按“分”算，不会出现加起来差一分的情况。
 * claims 是按领取先后排的 名字 对 金额。sender 是发红包的人在群里的名字。
 */
data class RedPacket(
    val kind: String,
    val total: Double,
    val count: Int,
    val receiver: String,
    val sender: String,
    val claims: List<Pair<String, Double>> = emptyList()
) {
    val finished: Boolean get() = claims.size >= count

    val totalCents: Long get() = Math.round(total * 100)

    val claimedCents: Long get() = claims.sumOf { Math.round(it.second * 100) }

    fun amountOf(name: String): Double? = claims.firstOrNull { it.first == name }?.second

    /** 手气王：只有拼手气、多于 1 个、已领完才有。 */
    fun luckyKing(): Pair<String, Double>? =
        if (kind == RedPacketCodec.LUCKY && count > 1 && finished) claims.maxByOrNull { it.second } else null
}

object RedPacketCodec {
    const val LUCKY = "lucky"
    const val DIRECT = "direct"

    fun encode(p: RedPacket): String {
        val arr = JSONArray()
        p.claims.forEach { arr.put(JSONObject().put("name", it.first).put("amount", it.second)) }
        return JSONObject()
            .put("kind", p.kind)
            .put("total", p.total)
            .put("count", p.count)
            .put("receiver", p.receiver)
            .put("sender", p.sender)
            .put("claims", arr)
            .toString()
    }

    fun decode(extra: String): RedPacket? = try {
        val o = JSONObject(extra)
        val arr = o.optJSONArray("claims") ?: JSONArray()
        val claims = (0 until arr.length()).map {
            val c = arr.getJSONObject(it)
            c.getString("name") to c.getDouble("amount")
        }
        RedPacket(
            kind = o.optString("kind", LUCKY),
            total = o.getDouble("total"),
            count = o.optInt("count", 1).coerceAtLeast(1),
            receiver = o.optString("receiver"),
            sender = o.optString("sender"),
            claims = claims
        )
    } catch (_: Exception) {
        null
    }

    fun money(amount: Double): String = String.format(Locale.CHINA, "%.2f", amount)

    fun round2(v: Double): Double = Math.round(v * 100) / 100.0

    /** 卡片上的类型文字。 */
    fun kindText(p: RedPacket): String =
        if (p.kind == DIRECT) "专属红包: 给 ${p.receiver}" else "拼手气红包"

    /** 发给AI的“当前红包状态”，照网页版：每个红包的状态、手气王、已领取的人。没有红包就返回空。 */
    fun statusBlock(rows: List<MessageEntity>): String {
        val packets = rows.filter { it.type == MessageType.RED_PACKET }
        if (packets.isEmpty()) return ""
        return buildString {
            append("\n# 当前红包状态 (重要情报)\n")
            packets.forEach { m ->
                val p = decode(m.extra) ?: return@forEach
                append("- (时间戳: ${m.createdAt}) 由 **${p.sender}** 发送的红包:\n")
                if (p.finished) {
                    append("  - **状态**: 已被领完。\n")
                    p.luckyKing()?.let { append("  - **手气王**: ${it.first} (抢到了 ${money(it.second)} 元)\n") }
                } else {
                    append("  - **状态**: 可领取 (${p.claims.size}/${p.count})。\n")
                }
                if (p.claims.isEmpty()) {
                    append("  - **已领取**: 暂无\n")
                } else {
                    append("  - **已领取**: " + p.claims.joinToString("、") { "${it.first}(${money(it.second)}元)" } + "\n")
                }
            }
        }
    }
}
