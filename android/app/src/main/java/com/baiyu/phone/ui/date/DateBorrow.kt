package com.baiyu.phone.ui.date

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.date.DateScene
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** 找别人借钱：选人 → 填金额 → 对方决定借不借。借条卡片和回复都会记进和对方的聊天。 */
@Composable
fun DateBorrow(scene: DateScene, partner: CharacterEntity, friends: List<CharacterEntity>, onDone: (String?) -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    var lender by remember { mutableStateOf<CharacterEntity?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun ask(who: CharacterEntity, amount: Double) {
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) return onDone("请先配置接口")
        busy = true
        scope.launch {
            try {
                val store = KkStore.get(app)
                val key = "phone_${who.id}"
                val balance = store.monitors.value[key]?.optJSONObject("bank")?.optDouble("balance", 0.0) ?: 0.0
                val myName = who.myName.ifBlank { "我" }
                val money = if (amount % 1.0 == 0.0) amount.toLong().toString() else "%.2f".format(amount)
                val reason = "用于和“${partner.name}”在“${scene.name}”的约会。"
                val request = "向 ${who.name} 借钱 ${money}元，$reason"
                val recent = app.db.messageDao().recentDone(who.id, who.maxMemory.coerceAtLeast(1)).reversed()
                    .filter { it.type != MessageType.INNER_VOICE && it.type != MessageType.SUMMARY }
                    .joinToString("\n") { "${if (it.role == "user") myName else who.name}: ${it.content}" }
                val prompt = "你是角色“${who.name}”。人设：${who.aiPersona}\n你和$myName 最近的聊天：\n$recent\n" +
                    "$myName 想向你借 $money 元，用于和“${partner.name}”在“${scene.name}”约会。你的钱包余额是 $balance 元。" +
                    "请根据人设、你们的关系和余额决定借不借，并用你的口吻回一句话。" +
                    "\n只返回 JSON：{\"decision\":\"accept 或 reject\",\"reply\":\"\"}"
                val raw = ChatClient().complete(cfg, "", listOf("user" to prompt))
                val answer = JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1))
                val reply = answer.optString("reply")
                val agreed = answer.optString("decision") == "accept"

                val now = System.currentTimeMillis()
                val card = JSONObject()
                    .put("head", "向 ${who.name} 借钱")
                    .put("content", "借款金额\n¥${"%.2f".format(amount)}\n\n借款用途：\n$reason")
                    .put("foot", "借条")
                app.db.messageDao().save(
                    MessageEntity(
                        newId(), who.id, "user", request, MessageStatus.DONE, now,
                        MessageType.KK_ITEM, card.toString()
                    )
                )
                if (reply.isNotBlank()) {
                    app.db.messageDao().save(MessageEntity(newId(), who.id, "assistant", reply, MessageStatus.DONE, now + 1))
                }

                // 同意但余额不够时不转钱（和网页版一样）
                if (agreed && balance >= amount) {
                    val data = JSONObject(store.monitors.value[key]?.toString() ?: "{}")
                    val bank = data.optJSONObject("bank") ?: JSONObject()
                    val list = bank.optJSONArray("transactions") ?: JSONArray()
                    list.put(JSONObject().put("type", "支出").put("amount", amount).put("description", "借钱给用户"))
                    bank.put("balance", bank.optDouble("balance", 0.0) - amount).put("transactions", list)
                    store.putMonitor(key, data.put("bank", bank))
                    app.wallet.add(amount, "从 ${who.name} 处借款")
                    onDone("${who.name} 借给你 $money 元：$reply")
                } else {
                    onDone("没有借到钱。${who.name}：$reply")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onDone("借钱失败：${e.message}")
            }
        }
    }

    val who = lender
    if (busy) {
        AppleProgressDialog("正在等对方回复...")
    } else if (who == null) {
        AppleChoiceDialog(
            title = "找谁借？",
            options = friends.map { it.id to it.name },
            selected = emptySet(),
            multi = false,
            emptyText = "没有其他可以借钱的朋友了。",
            onConfirm = { picked -> lender = friends.firstOrNull { it.id in picked } },
            onDismiss = { onDone(null) },
        )
    } else {
        AppleInputDialog(
            title = "借多少？",
            initial = "",
            confirmText = "发送",
            onConfirm = {
                val amount = it.trim().toDoubleOrNull()
                if (amount != null && amount > 0 && amount.isFinite()) ask(who, amount) else onDone("请输入有效的借款金额！")
            },
            onDismiss = { onDone(null) },
        )
    }
}
