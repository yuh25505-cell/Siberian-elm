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
import com.baiyu.phone.common.PendingChat
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.service.ReplyService
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleDialogFrame
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 购物车代付：选一个角色，确认后在聊天里发请求卡片，让对方决定付不付。 */
@Composable
internal fun PayRequestDialog(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    var chats by remember { mutableStateOf<List<CharacterEntity>?>(null) }
    var target by remember { mutableStateOf<CharacterEntity?>(null) }
    var sending by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf<CharacterEntity?>(null) }
    val emptyCart = remember { TaobaoStore.get(app).value.value.cart.isEmpty() }
    LaunchedEffect(Unit) { chats = app.db.characterDao().all().first().filter { !it.isGroup } }

    if (emptyCart) {
        AppleDialog(title = "购物车是空的，先去加点宝贝吧！", actions = listOf(AppleAction("好", AppleAction.Style.Bold, onClose)), onDismiss = onClose)
        return
    }
    val finished = sent
    if (finished != null) {
        val open = {
            onClose()
            if (app.apiSettings.config.value.ready) ReplyService.start(app, finished.id)
            PendingChat.id = finished.id
        }
        AppleDialog(
            title = "请求已发送",
            message = "已将代付请求发送给“${finished.name}”，请在聊天中查看TA的回应。",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold, open)),
            onDismiss = open,
        )
        return
    }
    val chosen = target
    if (chosen != null) {
        AppleDialog(
            title = "确认代付请求",
            message = "将向“${chosen.name}”发起购物车代付请求，共计 ${yuan(TaobaoStore.get(app).cartTotal())}。",
            actions = listOf(
                AppleAction("取消") { target = null },
                AppleAction("发送请求", AppleAction.Style.Bold) {
                    if (!sending) {
                        sending = true
                        scope.launch {
                            send(app, chosen)
                            sent = chosen
                        }
                    }
                },
            ),
            onDismiss = { target = null },
        )
        return
    }
    AppleDialogFrame(onDismiss = onClose, actions = listOf(AppleAction("取消", onClick = onClose))) {
        Text("分享给谁代付？", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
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

private suspend fun send(app: BaiyuApp, chat: CharacterEntity) {
    val store = TaobaoStore.get(app)
    val summary = store.value.value.cart.mapNotNull { item ->
        store.value.value.products.firstOrNull { it.id == item.productId }?.let { "${it.name} x${item.quantity}" }
    }.joinToString("、")
    val request = store.addRequest(chat.id)
    val balance = KkStore.get(app).monitors.value["phone_${chat.id}"]?.optJSONObject("bank")?.optDouble("balance", 0.0) ?: 0.0
    val total = yuan(request.total)
    val content = "[购物车代付请求]\n总金额: $total\n商品: $summary"
    val card = JSONObject().put("head", "购物车代付请求").put("meta", total).put("content", summary).put("payId", request.id)
    val hint = "[系统提示：用户向你发起了购物车代付请求。总金额 $total，商品：$summary。你的当前余额 ${yuan(balance)}。" +
        "请按你的人设决定付不付（余额不够就不能付），必须在 chatResponse 数组里放这个指令: " +
        "{\"type\": \"cart_payment_response\", \"requestId\": \"${request.id}\", \"decision\": \"accept 或 reject\"}，想说的话照常用文字消息说。]"
    app.repository.addUserItem(chat.id, MessageType.KK_ITEM, content, card.toString())
    app.db.messageDao().save(
        MessageEntity(newId(), chat.id, "user", hint, MessageStatus.DONE, System.currentTimeMillis() + 1, MessageType.HINT)
    )
}
