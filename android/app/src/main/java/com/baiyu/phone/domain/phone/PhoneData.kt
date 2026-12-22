package com.baiyu.phone.domain.phone

import org.json.JSONArray
import org.json.JSONObject

fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

/** 角色手机里的应用：名字、图标，以及让 AI 生成什么、按什么格式返回。 */
enum class PhoneSection(
    val key: String,
    val title: String,
    val icon: String,
    val color: Long,
    val ask: String,
    val shape: String,
) {
    CHATS("chats", "聊天", "💬", 0xFF34C759, "3到5段你和朋友、家人、同事的聊天，每段至少5条，不要只是一问一答；已有联系人就接着往下聊，不重复旧消息",
        """{"chats":[{"name":"对方名字","messages":[{"me":true,"text":""}]}]}"""),
    MEMOS("memos", "备忘录", "📝", 0xFFFFCC00, "2到3条新的备忘录", """{"memos":[{"title":"","content":""}]}"""),
    ALBUM("photoAlbum", "相册", "🌄", 0xFF5AC8FA, "2到4张新照片，用文字详细描述画面", """{"photoAlbum":[{"hiddenContent":""}]}"""),
    BANK("bank", "银行", "💳", 0xFF007AFF, "3到5条全新的银行交易记录，只能是和其他人或商家的，不能和用户有关；type 只能是收入或支出",
        """{"bank":{"transactions":[{"type":"支出","amount":12.5,"description":""}]}}"""),
    CART("shoppingCart", "购物车", "🛒", 0xFFFF9500, "2到4件新加进购物车的商品", """{"shoppingCart":[{"name":"","price":12.5,"store":""}]}"""),
    BROWSER("browserHistory", "浏览记录", "🧭", 0xFF5856D6, "2到3条最近的搜索或看过的文章", """{"browserHistory":[{"query":"","result":""}]}"""),
    TRACK("trajectory", "轨迹", "📍", 0xFFFF3B30, "2到3条最近的行动轨迹", """{"trajectory":[{"time":"","location":"","activity":""}]}"""),
    USAGE("appUsage", "应用使用", "⏳", 0xFFAF52DE, "3到5条最近的应用使用时长", """{"appUsage":[{"appName":"","duration":"1小时20分钟"}]}"""),
    DIARY("diary", "日记", "📔", 0xFFA2845E, "一篇符合人设和当前情景的新日记", """{"diary":[{"content":""}]}"""),
}

object PhoneData {
    fun prompt(s: PhoneSection, name: String, persona: String, userName: String, world: String, recent: String, old: JSONObject): String {
        var ask = s.ask
        var shape = s.shape
        if (s == PhoneSection.BANK) {
            val bank = old.optJSONObject("bank")
            if (bank == null) {
                ask += "；同时给出一个符合人设的当前余额"
                shape = """{"bank":{"balance":12345.67,"transactions":[{"type":"支出","amount":12.5,"description":""}]}}"""
            } else ask += "；你当前余额是 ${bank.optDouble("balance", 0.0)} 元"
        }
        val before = if (s != PhoneSection.CHATS) "" else old.optJSONArray("chats").objects().joinToString("\n") { chat ->
            "${chat.optString("name")}: " + chat.optJSONArray("messages").objects().takeLast(4).joinToString(" / ") { it.optString("text") }
        }
        return "你是角色“$name”。人设：$persona\n$world\n你和$userName 最近的聊天：\n$recent\n" +
            (if (before.isBlank()) "" else "你手机里已有的聊天：\n$before\n") +
            "请只生成你手机里的这一项新内容：$ask。内容必须和最近的情景一致。" +
            (if (s == PhoneSection.CHATS) "对话里绝对不能出现$userName。me 为 true 表示是你发的。" else "") +
            "\n只返回 JSON：$shape"
    }

    /** 新内容接在旧内容后面（和网页版一样）。格式不对返回 null。 */
    fun merge(old: JSONObject, new: JSONObject, s: PhoneSection): JSONObject? {
        val out = JSONObject(old.toString())
        if (s == PhoneSection.BANK) {
            val add = new.optJSONObject("bank") ?: return null
            val bank = out.optJSONObject("bank") ?: JSONObject().put("balance", 0.0)
            val list = bank.optJSONArray("transactions") ?: JSONArray()
            var balance = bank.optDouble("balance", 0.0)
            add.optJSONArray("transactions").objects().forEach {
                val amount = it.optDouble("amount", 0.0)
                if (it.optString("type") == "收入") balance += amount else balance -= amount
                list.put(it)
            }
            balance = add.optDouble("balance", balance)
            return out.put("bank", bank.put("balance", balance).put("transactions", list))
        }
        val items = new.optJSONArray(s.key).objects()
        if (items.isEmpty()) return null
        val list = out.optJSONArray(s.key) ?: JSONArray()
        items.forEach { item ->
            when (s) {
                PhoneSection.CHATS -> {
                    val same = list.objects().firstOrNull { it.optString("name") == item.optString("name") }
                    val to = same?.optJSONArray("messages")
                    if (to == null) list.put(item)
                    else item.optJSONArray("messages").objects().forEach { to.put(it) }
                }
                PhoneSection.USAGE -> {
                    val same = list.objects().firstOrNull { it.optString("appName") == item.optString("appName") }
                    if (same == null) list.put(item)
                    else same.put("duration", format(minutes(same.optString("duration")) + minutes(item.optString("duration"))))
                }
                PhoneSection.DIARY -> list.put(item.put("timestamp", System.currentTimeMillis()))
                else -> list.put(item)
            }
        }
        return out.put(s.key, list)
    }

    private fun without(a: JSONArray?, index: Int): JSONArray {
        val r = JSONArray()
        if (a != null) for (i in 0 until a.length()) if (i != index) r.put(a.get(i))
        return r
    }

    /** 删掉一条；chat 不为空时删的是这段聊天里的某一句。 */
    fun remove(old: JSONObject, s: PhoneSection, index: Int, chat: Int? = null): JSONObject {
        val out = JSONObject(old.toString())
        if (s == PhoneSection.BANK) {
            out.optJSONObject("bank")?.let { it.put("transactions", without(it.optJSONArray("transactions"), index)) }
        } else if (chat != null) {
            out.optJSONArray("chats")?.optJSONObject(chat)?.let { it.put("messages", without(it.optJSONArray("messages"), index)) }
        } else out.put(s.key, without(out.optJSONArray(s.key), index))
        return out
    }

    fun clear(old: JSONObject, s: PhoneSection): JSONObject = JSONObject(old.toString()).apply { remove(s.key) }

    fun minutes(text: String): Int {
        val h = Regex("(\\d+(\\.\\d+)?)\\s*(小时|h)").find(text)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        val m = Regex("(\\d+)\\s*(分|m)").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        return (h * 60).toInt() + m
    }

    private fun format(total: Int) = if (total >= 60) "${total / 60}小时${total % 60}分钟" else "${total}分钟"
}
