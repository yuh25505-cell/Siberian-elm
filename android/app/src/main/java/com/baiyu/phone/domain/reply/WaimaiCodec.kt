package com.baiyu.phone.domain.reply

import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageType
import org.json.JSONObject
import java.util.Locale

/** 外卖代付卡片的金额、状态、支付截止时间、付款人。商品名存在消息正文里。 */
data class Waimai(val amount: Double, val status: String, val deadline: Long, val paidBy: String = "")

/** AI对代付请求的回应。forTs 是那条请求的时间戳（0 表示AI没写），name 是群里回应的成员本名。 */
data class WaimaiAction(val forTs: Long, val paid: Boolean, val name: String)

object WaimaiCodec {
    const val PENDING = "pending"
    const val PAID = "paid"
    const val REJECTED = "rejected"
    private const val LIMIT = 15 * 60 * 1000L

    fun create(amount: Double): String = encode(Waimai(amount, PENDING, System.currentTimeMillis() + LIMIT))

    fun encode(w: Waimai): String = JSONObject()
        .put("amount", w.amount)
        .put("status", w.status)
        .put("deadline", w.deadline)
        .put("paidBy", w.paidBy)
        .toString()

    fun decode(raw: String): Waimai? = try {
        val o = JSONObject(raw)
        Waimai(o.getDouble("amount"), o.optString("status", PENDING), o.optLong("deadline"), o.optString("paidBy"))
    } catch (_: Exception) {
        null
    }

    fun money(v: Double): String = String.format(Locale.US, "%.2f", v)

    val GROUP_PROMPT = """

### **【补充：外卖代付】**

- **发起外卖代付**: `{"type": "waimai_request", "name": "角色名", "productInfo": "一杯奶茶", "amount": 18}`
- **为别人买单**: `{"type": "waimai_response", "name": "你的角色名", "status": "paid", "for_timestamp": (被代付请求的原始时间戳)}`
- 当聊天记录里出现别人发起的代付请求时，你可以按自己的性格和与发起人的关系决定要不要为Ta买单。

"""

    /**
     * 按AI的回应改代付卡片的状态，返回改成功的条数。payer 给出回应人的名字和成员编号（单聊编号为空），
     * 认不出人返回 null。只处理还没付的请求，不能给自己发起的请求付款。
     */
    suspend fun apply(
        db: AppDatabase,
        rows: List<MessageEntity>,
        actions: List<WaimaiAction>,
        payer: (WaimaiAction) -> Pair<String, String>?
    ): Int {
        val done = HashSet<String>()
        actions.forEach { a ->
            val who = payer(a) ?: return@forEach
            val open = rows.filter {
                it.type == MessageType.WAIMAI && it.id !in done &&
                    decode(it.extra)?.status == PENDING &&
                    (it.role == "user" || it.sender != who.second)
            }
            val target = open.firstOrNull { it.createdAt == a.forTs } ?: open.lastOrNull() ?: return@forEach
            val info = decode(target.extra) ?: return@forEach
            val next = if (a.paid) info.copy(status = PAID, paidBy = who.first) else info.copy(status = REJECTED)
            db.messageDao().setExtra(target.id, encode(next))
            done.add(target.id)
        }
        return done.size
    }
}
