package com.baiyu.phone.ui.taobao

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.taobao.Order
import com.baiyu.phone.data.taobao.TaobaoState
import com.baiyu.phone.data.taobao.Transaction
import kotlinx.coroutines.delay

@Composable
private fun PageTitle(text: String) {
    Text(text, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
}

@Composable
internal fun CartPage(
    state: TaobaoState,
    total: Double,
    onChange: (String, Int) -> Unit,
    onRemove: (String) -> Unit,
    onCheckout: () -> Unit,
) {
    val rows = state.cart.mapNotNull { item -> state.products.firstOrNull { it.id == item.productId }?.let { it to item.quantity } }
    Column(Modifier.fillMaxSize()) {
        PageTitle("购物车")
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (rows.isEmpty()) item { EmptyText("购物车空空如也~") }
            items(rows, key = { it.first.id }) { (p, n) ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProductImage(p.image, Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)))
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Text(p.name, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                            Text(yuan(p.price), color = Orange, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Step("−") { if (n > 1) onChange(p.id, -1) }
                                Text("$n", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(horizontal = 12.dp))
                                Step("＋") { onChange(p.id, 1) }
                            }
                        }
                        Text("✕", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clickable { onRemove(p.id) }.padding(8.dp))
                    }
                }
            }
        }
        if (rows.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(yuan(total), color = Orange, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                OrangeButton("结算(${rows.sumOf { it.second }})", onClick = onCheckout)
            }
        }
    }
}

@Composable
private fun Step(text: String, onClick: () -> Unit) {
    Box(Modifier.size(28.dp).clip(CircleShape).background(Orange.copy(alpha = 0.14f)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, color = Orange, fontSize = 16.sp)
    }
}

/** 物流步骤和网页版一样：每一步的等待时间是接着上一步往后累加的。 */
private val steps: List<Pair<Long, String>> = run {
    var total = 0L
    listOf(
        2_000L to "您的订单已提交",
        10_000L to "付款成功，等待商家打包",
        300_000L to "【{city}仓库】已打包，等待快递揽收",
        1_200_000L to "【{city}快递】已揽收",
        7_200_000L to "快件已到达【{city}分拨中心】",
        28_800_000L to "【{city}分拨中心】已发出，下一站【{next}】",
        72_000_000L to "快件已到达【{user}转运中心】",
        86_400_000L to "快件正在派送中，派送员：兔兔快递员，电话：123-4567-8910，请保持电话畅通",
        100_800_000L to "您的快件已签收，感谢您在桃宝购物，期待再次为您服务！",
    ).map { (wait, text) ->
        total += wait
        total to text
    }
}

private val cities = listOf("东莞", "广州", "长沙", "武汉", "郑州", "北京", "上海", "成都", "西安")

/** 已经发生的步骤，最新的排最前。城市按订单固定，不会每次打开都变。 */
private fun logistics(o: Order, now: Long): List<Pair<Long, String>> {
    val picked = cities.shuffled(kotlin.random.Random(o.timestamp))
    val passed = steps.filter { now >= o.timestamp + it.first }.ifEmpty { steps.take(1) }
    return passed.reversed().map { (d, text) ->
        (o.timestamp + d) to text.replace("{city}", picked[0]).replace("{next}", picked[1]).replace("{user}", picked[2])
    }
}

@Composable
private fun rememberNow(): Long {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    return now
}

@Composable
internal fun OrdersPage(orders: List<Order>, onOpen: (Order) -> Unit) {
    val now = rememberNow()
    Column(Modifier.fillMaxSize()) {
        PageTitle("我的订单")
        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (orders.isEmpty()) item { EmptyText("还没有任何订单记录") }
            items(orders, key = { it.id }) { o ->
                Card(Modifier.fillMaxWidth().clickable { onOpen(o) }) {
                    Row(Modifier.padding(10.dp)) {
                        ProductImage(o.image, Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)))
                        Column(Modifier.padding(start = 10.dp)) {
                            Text("${o.name} ×${o.quantity}", fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                            Text(logistics(o, now).first().second, color = Orange, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(timeText(o.timestamp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LogisticsPage(o: Order) {
    val list = logistics(o, rememberNow())
    Column(Modifier.fillMaxSize()) {
        PageTitle("物流详情")
        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProductImage(o.image, Modifier.size(60.dp).clip(RoundedCornerShape(10.dp)))
                        Column(Modifier.padding(start = 10.dp)) {
                            Text("${o.name} (x${o.quantity})", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text(list.first().second, fontSize = 13.sp, color = Orange)
                        }
                    }
                }
            }
            items(list) { (time, text) ->
                val latest = time == list.first().first
                Row(Modifier.padding(horizontal = 6.dp)) {
                    Box(Modifier.padding(top = 6.dp).size(9.dp).clip(CircleShape).background(if (latest) Orange else MaterialTheme.colorScheme.outlineVariant))
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(text, fontSize = 15.sp, color = if (latest) Orange else MaterialTheme.colorScheme.onBackground)
                        Text(timeText(time), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MinePage(balance: Double, transactions: List<Transaction>, onLong: (Transaction) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        PageTitle("我的")
        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Orange).padding(20.dp)) {
                    Text("钱包余额", color = Color.White, fontSize = 14.sp)
                    Text(yuan(balance), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                }
            }
            items(transactions, key = { it.id }) { t ->
                Card(Modifier.fillMaxWidth().combinedClickable(onClick = {}, onLongClick = { onLong(t) })) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.description, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text(timeText(t.timestamp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text((if (t.amount < 0) "-" else "+") + yuan(kotlin.math.abs(t.amount)), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
        }
    }
}
