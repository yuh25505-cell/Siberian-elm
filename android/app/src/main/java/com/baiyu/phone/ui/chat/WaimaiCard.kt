package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.domain.reply.WaimaiCodec
import com.baiyu.phone.domain.template.CardKind
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Green = Color(0xFF34C759)

/** 聊天里的外卖代付卡片。对方发起且还没处理时，下面有“残忍拒绝”和“为Ta买单”。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WaimaiRow(
    m: MessageEntity,
    speaker: Speaker?,
    myName: String,
    selecting: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val info = WaimaiCodec.decode(m.extra) ?: return
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val amber = if (dark) Color(0xFF4A3B12) else Color(0xFFFFD66B)
    val onAmber = if (dark) Color(0xFFFFE7A8) else Color(0xFF49380A)
    val isUser = m.role == "user"
    val cid = AppState.openChatId
    val charName by produceState("Ta", cid) {
        if (cid != null) app.db.characterDao().get(cid)?.let { value = it.name }
    }
    val sender = if (isUser) myName else speaker?.name ?: charName
    val pending = info.status == WaimaiCodec.PENDING
    var details by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(m.id, pending) {
        while (pending && now < info.deadline) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    val left = info.deadline - now
    val timer = when {
        !pending -> "已处理"
        left <= 0 -> "已超时"
        else -> "%02d : %02d".format(left / 60000 % 60, left / 1000 % 60)
    }

    fun respond(paid: Boolean) {
        val chat = cid ?: return
        scope.launch {
            val next = if (paid) info.copy(status = WaimaiCodec.PAID, paidBy = myName)
            else info.copy(status = WaimaiCodec.REJECTED)
            app.db.messageDao().setExtra(m.id, WaimaiCodec.encode(next))
            val note = if (paid) {
                "[系统提示：用户 ($myName) 为 $sender 的外卖订单（时间戳: ${m.createdAt}）完成了支付。此订单已关闭，其他成员不能再支付。]"
            } else {
                "[系统提示：用户 ($myName) 拒绝了 $sender 的外卖代付请求（时间戳: ${m.createdAt}）。]"
            }
            app.db.messageDao().save(
                MessageEntity(
                    newId(), chat, "user", note, MessageStatus.DONE, System.currentTimeMillis(), MessageType.HINT, ""
                )
            )
        }
    }

    val style = LocalPageTemplate.current.card(CardKind.WAIMAI)
    val normalFill = style.fill?.current() ?: colors.surface
    val fill = if (pending) normalFill else style.doneFill?.current() ?: normalFill
    val fg = style.text?.current() ?: colors.onSurface

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (!isUser) {
            BubbleAvatar(m, speaker, myName)
            Spacer(Modifier.width(8.dp))
        }
        val shape = style.corner(14)
        Column(
            Modifier
                .width(240.dp)
                .clip(shape)
                .background(fill)
                .then(
                    if ((style.borderWidth ?: 0) > 0) style.borderModifier(shape)
                    else if (info.status == WaimaiCodec.PAID) Modifier.border(2.dp, Green, shape)
                    else Modifier
                )
                .combinedClickable(onClick = { if (selecting) onTap() }, onLongClick = onLongPress)
        ) {
            Text(
                "美团外卖 | 外卖美食",
                color = fg,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
            HorizontalDivider()
            Text(
                "Hi，你和我的距离只差一顿外卖～",
                color = fg,
                fontSize = 13.sp,
                modifier = Modifier.padding(12.dp)
            )
            Column(
                Modifier.fillMaxWidth().background(amber).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    when (info.status) {
                        WaimaiCodec.PAID -> "✅ ${info.paidBy} 已代付"
                        WaimaiCodec.REJECTED -> "❌ 已拒绝"
                        else -> "来自 $sender 的代付请求"
                    },
                    color = onAmber,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    "¥${WaimaiCodec.money(info.amount)}",
                    color = onAmber,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Text("剩余支付时间 $timer", color = onAmber, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                Box(
                    Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface)
                        .clickable { if (selecting) onTap() else details = true }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) { Text("查看详情", color = colors.onSurface, fontSize = 14.sp) }
            }
            if (pending && !isUser) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(
                        Modifier.weight(1f).clickable { if (selecting) onTap() else respond(false) }.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) { Text("残忍拒绝", color = colors.error, fontSize = 15.sp) }
                    VerticalDivider()
                    Box(
                        Modifier.weight(1f).clickable { if (selecting) onTap() else respond(true) }.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) { Text("为Ta买单", color = colors.primary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
        if (isUser) {
            Spacer(Modifier.width(8.dp))
            BubbleAvatar(m, speaker, myName)
        }
    }

    if (details) {
        val paid = if (info.paidBy.isNotBlank()) "\n状态：由 ${info.paidBy} 代付成功" else ""
        AppleDialog(
            title = "订单详情",
            message = "商品：${m.content}\n金额：¥${WaimaiCodec.money(info.amount)}$paid",
            onDismiss = { details = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { details = false })
        )
    }
}

/** 发起外卖代付的居中弹窗。 */
@Composable
internal fun WaimaiDialog(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    var product by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val amount = amountText.trim().toDoubleOrNull()?.let { Math.round(it * 100) / 100.0 }
    val enabled = !sending && product.isNotBlank() && amount != null && amount >= 0.01 && amount < 1_000_000

    fun send() {
        val cid = AppState.openChatId ?: return
        val value = amount ?: return
        sending = true
        scope.launch {
            val now = System.currentTimeMillis()
            app.db.messageDao().save(
                MessageEntity(
                    newId(), cid, "user", product.trim(), MessageStatus.DONE, now,
                    MessageType.WAIMAI, WaimaiCodec.create(value)
                )
            )
            app.db.characterDao().touch(cid, "[外卖代付]", now)
            onClose()
        }
    }

    @Composable
    fun field(value: String, hint: String, number: Boolean, onChange: (String) -> Unit) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.background)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (value.isEmpty()) Text(hint, color = colors.onSurfaceVariant, fontSize = 16.sp)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text),
                textStyle = TextStyle(color = colors.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(14.dp), color = colors.surface) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "发起外卖代付",
                    color = colors.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 18.dp, bottom = 10.dp)
                )
                field(product, "商品信息", false) { product = it }
                field(amountText, "代付金额（元）", true) { amountText = it }
                HorizontalDivider(Modifier.padding(top = 10.dp))
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(Modifier.weight(1f).clickable(onClick = onClose).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text("取消", color = colors.primary, fontSize = 17.sp)
                    }
                    VerticalDivider()
                    Box(Modifier.weight(1f).clickable(enabled = enabled) { send() }.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "发起请求",
                            color = colors.primary.copy(alpha = if (enabled) 1f else 0.4f),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
