package com.baiyu.phone.ui.taobao

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleDialogFrame
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 购物车“为Ta购买”：选角色，扣自己的钱，生成订单，在聊天里发礼物卡片。 */
@Composable
internal fun BuyForDialog(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    var chats by remember { mutableStateOf<List<CharacterEntity>?>(null) }
    var target by remember { mutableStateOf<CharacterEntity?>(null) }
    var result by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var busy by remember { mutableStateOf(false) }
    val emptyCart = remember { TaobaoStore.get(app).value.value.cart.isEmpty() }
    LaunchedEffect(Unit) { chats = app.db.characterDao().all().first().filter { !it.isGroup } }

    val done = if (emptyCart) "购物车是空的，先去加点宝贝吧！" to null else result
    val chosen = target
    if (done != null) {
        AppleDialog(title = done.first, message = done.second, actions = listOf(AppleAction("好", AppleAction.Style.Bold, onClose)), onDismiss = onClose)
    } else if (chosen != null) {
        val total = TaobaoStore.get(app).cartTotal()
        AppleDialog(
            title = "确认赠送",
            message = "确定要花费 ${yuan(total)} 为“${chosen.name}”购买购物车中的所有商品吗？",
            actions = listOf(
                AppleAction("取消") { target = null },
                AppleAction("为Ta买单", AppleAction.Style.Bold) {
                    if (!busy) {
                        busy = true
                        scope.launch {
                            val balance = app.wallet.balance.value
                            result = if (buy(app, chosen)) {
                                "赠送成功！" to "你为“${chosen.name}”购买的礼物已下单，并已通过私信通知对方啦！"
                            } else {
                                "余额不足！" to "本次需要 ${yuan(total)}，但你的余额只有 ${yuan(balance)}。"
                            }
                        }
                    }
                },
            ),
            onDismiss = { target = null },
        )
    } else {
        AppleDialogFrame(onDismiss = onClose, actions = listOf(AppleAction("取消", onClick = onClose))) {
            Text("买给谁？", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Column(Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                if (chats?.isEmpty() == true) {
                    Text("你还没有任何可以分享的好友哦。", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp, modifier = Modifier.padding(vertical = 8.dp))
                }
                chats.orEmpty().forEach { c ->
                    Row(
                        Modifier.fillMaxWidth().clickable { target = c }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(c.avatarPath, c.name, 38.dp)
                        Text(c.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        }
    }
}

private suspend fun buy(app: BaiyuApp, chat: CharacterEntity): Boolean {
    val store = TaobaoStore.get(app)
    val bought = store.value.value.cart.mapNotNull { item ->
        store.value.value.products.firstOrNull { it.id == item.productId }?.let { it.name to item.quantity }
    }
    val total = store.cartTotal()
    if (bought.isEmpty() || !app.wallet.spend(total)) return false

    store.checkout(total)
    // 把默认的“购买商品”明细换成“为 某某 购买商品”
    store.deleteTransaction(store.value.value.transactions.first().id)
    store.addRecord(-total, "为 ${chat.name} 购买商品")

    val summary = bought.joinToString("、") { "${it.first} x${it.second}" }
    val price = yuan(total)
    val content = "我给你买了新礼物，希望你喜欢！\n商品清单：$summary\n合计：$price"
    val card = JSONObject().put("head", "送你的礼物").put("meta", price).put("content", summary)
    val hint = "[系统指令：用户刚刚为你购买了${bought.size}件商品，总价值为$price。商品包括：$summary。请根据你的人设对此表示感谢或作出其他反应。]"
    app.repository.addUserItem(chat.id, MessageType.KK_ITEM, content, card.toString())
    app.db.messageDao().save(
        MessageEntity(newId(), chat.id, "user", hint, MessageStatus.DONE, System.currentTimeMillis() + 1, MessageType.HINT)
    )
    return true
}
