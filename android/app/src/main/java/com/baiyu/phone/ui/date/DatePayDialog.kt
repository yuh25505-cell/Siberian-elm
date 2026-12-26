package com.baiyu.phone.ui.date

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.date.DateScene
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import org.json.JSONArray
import org.json.JSONObject

/** 约会付款：我付、对方付、AA、找别人借。对方的钱在“查手机”的银行里。 */
@Composable
fun DatePayDialog(
    scene: DateScene,
    who: CharacterEntity,
    onDismiss: () -> Unit,
    onFail: (String) -> Unit,
    onPaid: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = KkStore.get(app)
    val key = "phone_${who.id}"
    val cost = scene.cost.toDouble()
    val characters by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val friends = characters.filter { !it.isGroup && it.id != who.id }
    var borrowing by remember { mutableStateOf(false) }

    fun theirBalance() = store.monitors.value[key]?.optJSONObject("bank")?.optDouble("balance", 0.0) ?: 0.0

    fun takeFromThem(amount: Double, note: String) {
        if (amount <= 0) return
        val data = JSONObject(store.monitors.value[key]?.toString() ?: "{}")
        val bank = data.optJSONObject("bank") ?: JSONObject()
        val list = bank.optJSONArray("transactions") ?: JSONArray()
        list.put(JSONObject().put("type", "支出").put("amount", amount).put("description", note))
        bank.put("balance", bank.optDouble("balance", 0.0) - amount).put("transactions", list)
        store.putMonitor(key, data.put("bank", bank))
    }

    fun pay(mine: Double, theirs: Double, note: String) {
        onDismiss()
        val split = mine > 0 && theirs > 0
        val notEnough = if (split) "你的钱包不够支付AA的费用哦！" else "你的钱包空空如也，无法支付这次约会的花费！"
        val myNote = if (split) "约会AA支出: ${scene.name}" else "约会支出: ${scene.name}"
        when {
            mine > 0 && app.wallet.balance.value < mine -> DateNotice.show("余额不足", notEnough)
            theirs > 0 && theirBalance() < theirs -> DateNotice.show(
                "对方余额不足",
                if (split) "\"${who.name}\"的钱包不够支付AA的费用哦。"
                else "\"${who.name}\"的钱包好像不够支付这次约会的费用哦。",
            )
            mine > 0 && !app.wallet.spend(mine, myNote) -> DateNotice.show("余额不足", notEnough)
            else -> {
                takeFromThem(theirs, note)
                DateNotice.show(
                    "支付成功",
                    when {
                        split -> "你们愉快地决定AA制！"
                        theirs > 0 -> "\"${who.name}\"爽快地买单了！"
                        else -> "已成功支付 ${scene.cost}金币！"
                    },
                )
                onPaid()
            }
        }
    }

    if (borrowing) {
        DateBorrow(scene, who, friends) { result ->
            onDismiss()
            result?.let(onFail)
        }
        return
    }

    AppleDialog(
        title = "邀请“${who.name}”去「${scene.name}」",
        message = "预计花费 ¥${scene.cost}",
        actions = listOfNotNull(
            AppleAction("我来付全款", AppleAction.Style.Bold) { pay(cost, 0.0, "") },
            AppleAction("让 ${who.name} 付全款") { pay(0.0, cost, "约会支出: ${scene.name}") },
            AppleAction("我们AA制吧") { pay(cost / 2, cost / 2, "约会AA支出: ${scene.name}") },
            if (friends.isEmpty()) null else AppleAction("我钱不够，找别人借点") { borrowing = true },
            AppleAction("取消") { onDismiss() },
        ),
        onDismiss = onDismiss,
    )
}
