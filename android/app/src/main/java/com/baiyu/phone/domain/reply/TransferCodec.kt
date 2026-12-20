package com.baiyu.phone.domain.reply

import org.json.JSONObject
import java.util.Locale

object TransferStatus {
    const val PENDING = "pending"
    const val ACCEPTED = "accepted"
    const val DECLINED = "declined"
}

/** 一条转账消息的内容：金额、状态、是不是退款卡片。消息的 content 里放备注。 */
data class TransferInfo(val amount: Double, val status: String, val refund: Boolean)

/** 转账信息在消息“补充内容”里的存法（一小段 JSON）。 */
object TransferCodec {
    fun encode(
        amount: Double,
        status: String = TransferStatus.PENDING,
        refund: Boolean = false
    ): String = JSONObject().put("amount", amount).put("status", status).put("refund", refund).toString()

    fun decode(extra: String): TransferInfo? = try {
        val o = JSONObject(extra)
        TransferInfo(
            o.getDouble("amount"),
            o.optString("status", TransferStatus.PENDING),
            o.optBoolean("refund", false)
        )
    } catch (_: Exception) {
        null
    }

    fun withStatus(extra: String, status: String): String = try {
        JSONObject(extra).put("status", status).toString()
    } catch (_: Exception) {
        extra
    }

    fun money(amount: Double): String = String.format(Locale.CHINA, "%.2f", amount)
}
