package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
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
import com.baiyu.phone.domain.reply.RedPacket
import com.baiyu.phone.domain.reply.RedPacketCodec
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialogFrame

/** 红包详情要显示的内容：红包本身、祝福语、发出时间。 */
data class PacketView(val p: RedPacket, val greeting: String, val at: Long)

private val RedText = Color(0xFFF2564D)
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

    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("取消", onClick = onDismiss),
            AppleAction("塞钱进红包", AppleAction.Style.Bold) { submit() }
        )
    ) {
        Column {
            Text(
                text = "发红包",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Segmented(
                options = listOf("拼手气红包", "专属红包"),
                selected = tab,
                onSelect = { tab = it },
                modifier = Modifier.padding(top = 12.dp)
            )
            if (tab == 1) {
                Row(
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    members.forEach { name ->
                        val on = name == receiver
                        Text(
                            text = name,
                            fontSize = 14.sp,
                            color = if (on) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (on) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { receiver = name }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            DialogField(
                value = amount,
                onChange = { s ->
                    if (s.length <= 10 && s.count { it == '.' } <= 1 && s.all { it.isDigit() || it == '.' }) amount = s
                },
                hint = if (tab == 0) "总金额 (元)" else "金额 (元)",
                type = KeyboardType.Decimal,
                modifier = Modifier.padding(top = 10.dp)
            )
            if (tab == 0) {
                DialogField(
                    value = count,
                    onChange = { s -> if (s.length <= 3 && s.all { it.isDigit() }) count = s },
                    hint = "红包个数",
                    type = KeyboardType.Number,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            DialogField(
                value = greeting,
                onChange = { greeting = it },
                hint = "恭喜发财，大吉大利！",
                type = KeyboardType.Text,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                text = "¥ ${RedPacketCodec.money(shown)}",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
            )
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
    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(AppleAction("关闭", AppleAction.Style.Bold, onDismiss))
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "${p.sender} 的红包",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = v.greeting.ifBlank { "恭喜发财，大吉大利！" },
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )
            if (mine != null) {
                Text(
                    text = "${RedPacketCodec.money(mine)} 元",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = RedText,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            Text(
                text = summary,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp)
            )
            Column(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .heightIn(max = 240.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                rows.forEach { (name, amount) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = name,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (name == king) {
                            Text(text = "手气王", fontSize = 12.sp, color = Gold, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = "${RedPacketCodec.money(amount)} 元",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

/** 苹果风格的分段开关。 */
@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(2.dp)
    ) {
        options.forEachIndexed { i, text ->
            val on = i == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (on) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    fontSize = 14.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
