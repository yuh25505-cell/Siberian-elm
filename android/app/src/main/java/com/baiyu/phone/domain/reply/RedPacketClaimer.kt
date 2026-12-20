package com.baiyu.phone.domain.reply

import kotlin.random.Random

/**
 * 领红包的算账规则，照网页版：
 * - 拼手气：最后一个人领走剩下的全部；其余的人在“每个人至少留 0.01 元”的前提下随机领。
 * - 专属：只有指定的接收人能领，领走全部金额。
 * 内部全部按“分”算，不会出现加起来差一分的情况。
 */
object RedPacketClaimer {

    /**
     * 让 who 领一次。领不了就返回 null：已经领完、这个人已经领过、专属红包不是给他的。
     * 成功返回 更新后的红包 和 领到的金额（元）。
     */
    fun claim(p: RedPacket, who: String, random: Random = Random.Default): Pair<RedPacket, Double>? {
        if (p.finished || p.amountOf(who) != null) return null
        if (p.kind == RedPacketCodec.DIRECT && p.receiver != who) return null
        val left = p.count - p.claims.size
        val leftCents = p.totalCents - p.claimedCents
        if (leftCents < 1) return null
        val cents = if (p.kind == RedPacketCodec.DIRECT || left == 1) {
            leftCents
        } else {
            val max = leftCents - (left - 1)
            if (max <= 1) 1L else random.nextLong(1L, max + 1)
        }
        val amount = cents / 100.0
        return p.copy(claims = p.claims + (who to amount)) to amount
    }
}
