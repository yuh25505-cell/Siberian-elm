package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.domain.reply.RedPacket
import com.baiyu.phone.domain.reply.RedPacketCodec
import com.baiyu.phone.ui.components.WebField
import com.baiyu.phone.ui.components.WebFormButton
import com.baiyu.phone.ui.components.WebLabel
import com.baiyu.phone.ui.components.WebModal
import com.baiyu.phone.ui.components.WebModalButton
import com.baiyu.phone.ui.components.isDarkLook

/** 红包详情要显示的内容：红包本身、祝福语、发出时间。 */
data class PacketView(val p: RedPacket, val greeting: String, val at: Long)

private val RedHeader = Color(0xFFF96259)
private val RedText = Color(0xFFE44D44)
private val Gold = Color(0xFFFF9500)

/**
 * 发红包：顶上一条分段开关切换“拼手气红包 / 专属红包”。
 * 拼手气：总金额、个数、祝福语；专属：接收人、金额、祝福语。输入不对时调用 onInvalid 说明原因。
 */
@Composable
fun RedPacketSendDialog(
    members: List<String>,
    onSend: (kind: String, total: Double, count: Int, receiver: String, greeting: String) -> Unit,
    onInvalid: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var amount by remember { mutableStateOf("") }
    var count by remember { mutableStateOf("") }
    var greeting by remember { mutableStateOf("") }
    var receiver by remember { mutableStateOf(members.firstOrNull().orEmpty()) }
    var picking by remember { mutableStateOf(false) }
    val shown = amount.toDoubleOrNull() ?: 0.0

    val submit: () -> Unit = {
        val v = amount.toDoubleOrNull()
        val cents = if (v == null) 0L else Math.round(v * 100)
        if (tab == 0) {
            val c = count.toIntOrNull()
            when {
                cents < 1 -> onInvalid("请输入有效的总金额！")
                c == null || c <= 0 -> onInvalid("请输入有效的红包个数！")
                cents < c -> onInvalid("单个红包金额不能少于0.01元！")
                else -> onSend(RedPacketCodec.LUCKY, cents / 100.0, c, "", greeting.trim())
            }
        } else {
            when {
                cents < 1 -> onInvalid("请输入有效的金额！")
                receiver.isBlank() -> onInvalid("请选择一个接收人！")
                else -> onSend(RedPacketCodec.DIRECT, cents / 100.0, 1, receiver, greeting.trim())
            }
        }
    }
    val money: (String) -> Unit = { s ->
        if (s.length <= 10 && s.count { it == '.' } <= 1 && s.all { it.isDigit() || it == '.' }) amount = s
    }

    WebModal(
        title = "发红包",
        onDismiss = onDismiss,
        footer = { WebModalButton("取消", false, Modifier.weight(1f), onDismiss) }
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Tabs(listOf("拼手气红包", "专属红包"), tab) { tab = it }
            Column(Modifier.padding(start = 15.dp, end = 15.dp, top = 5.dp, bottom = 20.dp)) {
                if (tab == 1) {
                    WebLabel("发送给")
                    Box {
                        Text(
                            receiver,
                            fontSize = 16.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                .clickable { picking = true }
                                .padding(12.dp)
                        )
                        DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
                            members.forEach { name ->
                                DropdownMenuItem(
                                    text = { Text(name, fontSize = 16.sp) },
                                    onClick = { receiver = name; picking = false }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.padding(top = 20.dp))
                }
                WebLabel(if (tab == 0) "总金额 (元)" else "金额 (元)")
                WebField(amount, money, "0.00", type = KeyboardType.Decimal)
                if (tab == 0) {
                    WebLabel("红包个数", Modifier.padding(top = 20.dp))
                    WebField(
                        count,
                        { s -> if (s.length <= 3 && s.all { it.isDigit() }) count = s },
                        "填写红包个数",
                        type = KeyboardType.Number
                    )
                }
                WebLabel("祝福语", Modifier.padding(top = 20.dp))
                WebField(greeting, { greeting = it }, "恭喜发财，大吉大利！")
                Text(
                    text = "¥ ${RedPacketCodec.money(shown)}",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp)
                )
                WebFormButton("塞钱进红包", modifier = Modifier.padding(top = 20.dp), onClick = submit)
            }
        }
    }
}

/** 红包领取详情：谁发的、祝福语、我领了多少、领取情况、每个人领了多少（手气王标出来）。 */
@Composable
fun RedPacketDetails(v: PacketView, myName: String, onDismiss: () -> Unit) {
    val p = v.p
    val mine = p.amountOf(myName)
    val sum = p.claims.sumOf { it.second }
    var summary = "${p.claims.size}/${p.count}个红包，共${RedPacketCodec.money(sum)}/${RedPacketCodec.money(p.total)}元。"
    if (!p.finished) {
        val left = (v.at + 24 * 3600_000L - System.currentTimeMillis()) / 3600_000L
        if (left > 0) summary += " 剩余红包将在${left}小时内退还。"
    }
    val king = p.luckyKing()?.first
    val rows = p.claims.sortedByDescending { it.second }
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.width(280.dp),
            shape = RoundedCornerShape(15.dp),
            color = if (isDarkLook()) Color(0xFF2C2C2E) else Color(0xFFF7F7F7),
            contentColor = colors.onSurface
        ) {
            Column {
                Column(
                    Modifier.fillMaxWidth().background(RedHeader)
                        .padding(start = 15.dp, end = 15.dp, top = 15.dp, bottom = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(p.sender, fontSize = 16.sp, color = Color.White)
                    Text("的红包", fontSize = 13.sp, color = Color.White.copy(alpha = 0.8f))
                }
                Column(Modifier.fillMaxWidth().padding(15.dp)) {
                    Text(
                        text = v.greeting.ifBlank { "恭喜发财，大吉大利！" },
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)
                    )
                    if (mine != null) {
                        Row(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 20.dp)) {
                            Text(
                                RedPacketCodec.money(mine),
                                fontSize = 40.sp,
                                fontWeight = FontWeight.Bold,
                                color = RedText,
                                modifier = Modifier.alignByBaseline()
                            )
                            Text("元", fontSize = 18.sp, color = RedText, modifier = Modifier.alignByBaseline())
                        }
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                    Text(
                        text = summary,
                        fontSize = 13.sp,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    Column(
                        Modifier
                            .padding(top = 10.dp)
                            .fillMaxWidth()
                            .heightIn(max = 150.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        rows.forEach { (name, amount) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(name, fontSize = 15.sp, modifier = Modifier.weight(1f))
                                Text("${RedPacketCodec.money(amount)} 元", fontSize = 15.sp)
                                if (name == king) {
                                    Spacer(Modifier.width(8.dp))
                                    Text("手气王", fontSize = 12.sp, color = Gold, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
                Box(Modifier.padding(15.dp)) {
                    WebModalButton("关闭", true, Modifier.fillMaxWidth(), onDismiss)
                }
            }
        }
    }
}

/** 网页版的分段开关。 */
@Composable
private fun Tabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val dark = isDarkLook()
    Row(
        modifier = Modifier
            .padding(15.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (dark) Color(0xFF1C1C1E) else Color(0xFFF0F0F0))
            .padding(4.dp)
    ) {
        options.forEachIndexed { i, text ->
            val on = i == selected
            val back = when {
                !on -> Color.Transparent
                dark -> Color(0xFF636366)
                else -> Color.White
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(back)
                    .clickable { onSelect(i) }
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (on) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
