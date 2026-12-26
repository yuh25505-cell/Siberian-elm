package com.baiyu.phone.ui.taobao

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.room.withTransaction
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.PendingChat
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.data.taobao.Food
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 给角色点外卖：写备注、选人、确认支付，然后在和 TA 的聊天里放一张外卖通知卡片并跳过去。 */
@Composable
internal fun FoodOrderPage(food: Food, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { TaobaoStore.get(app) }
    val characters by remember { app.db.characterDao().all() }.collectAsState(null as List<CharacterEntity>?)
    val scope = rememberCoroutineScope()
    var remark by remember { mutableStateOf("无接触配送，谢谢！") }
    var target by remember { mutableStateOf<CharacterEntity?>(null) }
    var result by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var orderedId by remember { mutableStateOf<String?>(null) }
    BackHandler(onBack = onClose)

    Column(Modifier.fillMaxSize().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("取消", color = Color(0xFF0A84FF), fontSize = 17.sp, modifier = Modifier.clickable(onClick = onClose))
        Text("${food.name}  ${yuan(food.price)}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(14.dp)) {
                Text("备注", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(60.dp))
                BasicTextField(
                    value = remark,
                    onValueChange = { remark = it },
                    singleLine = true,
                    textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                    cursorBrush = SolidColor(Color(0xFF0A84FF)),
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (characters?.none { !it.isGroup } == true) {
            Text("你还没有任何可以点单的好友哦。", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(characters.orEmpty().filter { !it.isGroup }, key = { it.id }) { c ->
                Card(Modifier.fillMaxWidth().clickable { target = c }) {
                    Text(c.name, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(16.dp))
                }
            }
        }
    }

    target?.let { c ->
        AppleDialog(
            title = "确认点单",
            message = "确定要花费 ${yuan(food.price)} 为“${c.name}”点一份“${food.name}”吗？",
            actions = listOf(
                AppleAction("取消") { target = null },
                AppleAction("立即下单", AppleAction.Style.Bold) {
                    target = null
                    if (!app.wallet.spend(food.price)) {
                        result = "你的余额不足，无法为Ta点单！" to null
                    } else {
                        store.orderFood(food, c.id)
                        val note = remark.trim()
                        scope.launch {
                            val now = System.currentTimeMillis()
                            val shown = "我给你点了份外卖：${food.name}"
                            val sender = SpaceStore.get(app).value.value.nickname.ifBlank { "我" }
                            val card = JSONObject().put("food", food.name).put("image", food.image)
                                .put("sender", sender).put("remark", note)
                            val hint = "[系统提示：用户给你点了一份来自“${food.restaurant}”的外卖“${food.name}”，并备注说：“${note.ifBlank { "无" }}”。请根据你的人设对此作出回应。]"
                            app.db.withTransaction {
                                val dao = app.db.messageDao()
                                dao.save(
                                    MessageEntity(newId(), c.id, "user", shown, MessageStatus.DONE, now, MessageType.ELEME, card.toString())
                                )
                                dao.save(MessageEntity(newId(), c.id, "user", hint, MessageStatus.DONE, now + 1, MessageType.HINT))
                                app.db.characterDao().touch(c.id, shown.take(60), now)
                            }
                            orderedId = c.id
                            result = "下单成功！" to "已为“${c.name}”点好外卖，并已通过私信通知对方啦！"
                        }
                    }
                },
            ),
            onDismiss = { target = null },
        )
    }
    result?.let {
        val ok = {
            result = null
            orderedId?.let { id ->
                onClose()
                PendingChat.id = id
            }
            Unit
        }
        AppleDialog(title = it.first, message = it.second, actions = listOf(AppleAction("好", AppleAction.Style.Bold, ok)), onDismiss = ok)
    }
}
