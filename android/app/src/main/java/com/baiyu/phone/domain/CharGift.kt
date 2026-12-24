package com.baiyu.phone.domain

import android.content.Context
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.ui.chat.ShareLink
import com.baiyu.phone.ui.chat.ShareLinkCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** 角色主动给我买礼物、点外卖：钱从角色手机的银行里扣，聊天里出一张卡片。 */
object CharGift {
    private const val GIFT = "buy_gift_for_user"
    private const val FOOD = "order_waimai_for_user"

    fun prompt(ctx: Context): String {
        val foods = TaobaoStore.get(ctx).value.value.foods
        return buildString {
            append("- **为用户买礼物**: `{\"type\": \"$GIFT\", \"greeting\": \"你想说的话\"}`")
            append("(系统会自动从商品库随机挑选礼物并扣款，请在开心、过节、想给用户惊喜等合适的时机使用)\n")
            if (foods.isNotEmpty()) {
                append("- **为用户点外卖**: `{\"type\": \"$FOOD\", \"foodName\": \"品名\", \"restaurant\": \"店铺\", ")
                append("\"price\": 价格, \"greeting\": \"你想说的话\"}` (必须从下面的外卖菜单里选一项，名称、店铺、价格要完全一致)\n")
                append("# 外卖菜单\n")
                foods.forEach { append("- ${it.name}｜${it.restaurant}｜${it.price}元\n") }
            }
        }
    }

    /** 执行AI的买礼物、点外卖指令，返回做了几件。 */
    fun apply(app: BaiyuApp, cid: String, name: String, items: List<JSONObject>): Int {
        var count = 0
        items.forEach { o ->
            val done = when (o.optString("type")) {
                GIFT -> gift(app, cid, name, o.optString("greeting").trim())
                FOOD -> food(app, cid, name, o)
                else -> false
            }
            if (done) count++
        }
        return count
    }

    private fun gift(app: BaiyuApp, cid: String, name: String, greeting: String): Boolean {
        val store = TaobaoStore.get(app)
        val products = store.value.value.products
        if (products.isEmpty()) {
            say(app, cid, if (greeting.isEmpty()) "想给你买个礼物，但是桃宝现在没东西卖了。" else "$greeting ...啊，想给你买点什么，但是桃宝里空空如也呢...")
            return true
        }
        val product = products.random()
        if (!spend(app, cid, product.price, "为“我”购买礼物: ${product.name}")) {
            say(app, cid, if (greeting.isEmpty()) "我想给你买个礼物，但是钱包空了..." else "$greeting ...哎呀，我的钱包好像不够了。")
            return true
        }
        // 订单放进“我的订单”最前面
        val data = store.export()
        val old = data.getJSONArray("orders")
        val orders = JSONArray().put(
            JSONObject().put("id", newId()).put("name", product.name).put("price", product.price)
                .put("image", product.image).put("quantity", 1).put("timestamp", System.currentTimeMillis())
        )
        for (i in 0 until old.length()) orders.put(old.get(i))
        store.restore(data.put("orders", orders))
        card(
            app, cid, "🎁 一份来自 $name 的礼物",
            "${product.name} x1\n合计 ¥${"%.2f".format(product.price)}\n$greeting".trim(),
            "桃宝"
        )
        return true
    }

    private fun food(app: BaiyuApp, cid: String, name: String, o: JSONObject): Boolean {
        val foodName = o.optString("foodName").trim()
        val price = o.optDouble("price", 0.0)
        if (foodName.isEmpty() || price.isNaN() || price <= 0) return false
        if (!spend(app, cid, price, "为你点外卖: $foodName")) {
            say(app, cid, "（小声）本来想给你点份“$foodName”的，但是发现钱包空了...")
            return true
        }
        val restaurant = o.optString("restaurant").trim().ifEmpty { "神秘小店" }
        val greeting = o.optString("greeting").trim().ifEmpty { "给你点了个好吃的，快尝尝！" }
        card(
            app, cid, "🛵 $name 给你点了外卖",
            "$foodName｜$restaurant\n¥${"%.2f".format(price)}\n$greeting",
            "外卖"
        )
        return true
    }

    /** 从角色银行扣钱；没有银行或余额不够返回 false。 */
    private fun spend(ctx: Context, cid: String, amount: Double, description: String): Boolean {
        val kk = KkStore.get(ctx)
        val key = "phone_$cid"
        val data = JSONObject(kk.monitors.value[key]?.toString() ?: "{}")
        val bank = data.optJSONObject("bank") ?: return false
        val balance = bank.optDouble("balance", 0.0)
        if (balance < amount) return false
        val list = bank.optJSONArray("transactions") ?: JSONArray()
        list.put(JSONObject().put("type", "支出").put("amount", amount).put("description", description))
        bank.put("balance", balance - amount).put("transactions", list)
        kk.putMonitor(key, data)
        return true
    }

    private fun card(app: BaiyuApp, cid: String, title: String, description: String, source: String) {
        val link = ShareLink(title, description, source, description)
        save(app, cid, ShareLinkCodec.forAi(link), ShareLinkCodec.encode(link), title)
    }

    private fun say(app: BaiyuApp, cid: String, text: String) = save(app, cid, text, "", text)

    private fun save(app: BaiyuApp, cid: String, content: String, extra: String, preview: String) {
        CoroutineScope(Dispatchers.IO).launch {
            val now = System.currentTimeMillis()
            app.db.messageDao().save(
                MessageEntity(newId(), cid, "assistant", content, MessageStatus.DONE, now, MessageType.TEXT, extra)
            )
            app.db.characterDao().touch(cid, preview.take(60), now)
        }
    }
}
