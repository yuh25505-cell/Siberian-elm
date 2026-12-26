package com.baiyu.phone.ui.taobao

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.taobao.Product
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.data.taobao.Transaction
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

/** 桃宝：底部四个栏目；详情、编辑、物流、娃娃机是盖在上面的整页，左右滑返回。 */
@Composable
fun TaobaoScreen() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { TaobaoStore.get(app) }
    val state by store.value.collectAsStateWithLifecycle()
    val balance by app.wallet.balance.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(0) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var claw by rememberSaveable { mutableStateOf(false) }
    var editId by rememberSaveable { mutableStateOf<String?>(null) }
    var orderId by rememberSaveable { mutableStateOf<String?>(null) }
    var actions by remember { mutableStateOf<Product?>(null) }
    var deleting by remember { mutableStateOf<Product?>(null) }
    var deletingRecord by remember { mutableStateOf<Transaction?>(null) }
    var removing by remember { mutableStateOf<String?>(null) }
    var paying by remember { mutableStateOf<Double?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var requesting by remember { mutableStateOf(false) }
    var gifting by remember { mutableStateOf(false) }

    val detail = state.products.firstOrNull { it.id == detailId }
    val order = state.orders.firstOrNull { it.id == orderId }
    BackHandler(enabled = editing || detail != null || order != null) {
        when {
            editing -> editing = false
            detail != null -> detailId = null
            else -> orderId = null
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        if (claw) {
            ClawMachinePage { claw = false }
        } else if (editing) {
            EditorPage(
                state.products.firstOrNull { it.id == editId },
                onSave = { p ->
                    val old = state.products.any { it.id == p.id }
                    store.saveProduct(p)
                    editing = false
                    message = if (old) "商品已更新！" else "新商品已添加！"
                },
                onCancel = { editing = false },
                onError = { message = it },
            )
        } else if (detail != null) {
            DetailPage(detail) {
                store.addToCart(detail.id)
                detailId = null
                message = "宝贝已加入购物车！"
            }
        } else if (order != null) {
            LogisticsPage(order)
        } else {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> ShopPage(
                        state.products,
                        onOpen = { detailId = it.id },
                        onLong = { actions = it },
                        onAdd = {
                            editId = null
                            editing = true
                        },
                    )
                    1 -> {
                        CartPage(
                            state,
                            store.cartTotal(),
                            onChange = { id, n -> store.changeQuantity(id, n) },
                            onRemove = { removing = it },
                            onCheckout = {
                                val total = store.cartTotal()
                                if (total > balance) message = "余额不足！" else paying = total
                            },
                        )
                        if (store.cartTotal() > 0) {
                            Row(
                                Modifier.align(Alignment.TopEnd).padding(top = 7.dp, end = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OrangeButton("为Ta购买", Modifier) { gifting = true }
                                OrangeButton("分享给Ta代付", Modifier) { requesting = true }
                            }
                        }
                    }
                    2 -> OrdersPage(state.orders) { orderId = it.id }
                    else -> {
                        MinePage(balance, state.transactions) { deletingRecord = it }
                        OrangeButton("充值", Modifier.align(Alignment.TopEnd).padding(top = 7.dp, end = 16.dp)) { claw = true }
                    }
                }
            }
            val count = state.cart.sumOf { it.quantity }
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding()) {
                listOf("🏠" to "首页", "🛒" to "购物车", "📦" to "订单", "👤" to "我的").forEachIndexed { i, (icon, label) ->
                    Column(
                        Modifier.weight(1f).clickable { tab = i }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(icon, fontSize = 20.sp)
                        Text(
                            if (i == 1 && count > 0) "$label ${if (count > 99) "99+" else count.toString()}" else label,
                            fontSize = 11.sp,
                            fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal,
                            color = if (tab == i) Orange else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (requesting) PayRequestDialog { requesting = false }
    if (gifting) BuyForDialog { gifting = false }
    removing?.let { id ->
        AppleDialog(
            title = "移出购物车",
            message = "确定要删除这个宝贝吗？",
            actions = listOf(
                AppleAction("取消") { removing = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.removeFromCart(id)
                    removing = null
                },
            ),
            onDismiss = { removing = null },
        )
    }
    actions?.let { p ->
        AppleDialog(
            title = p.name,
            actions = listOf(
                AppleAction("编辑商品") {
                    actions = null
                    editId = p.id
                    editing = true
                },
                AppleAction("删除商品", AppleAction.Style.Destructive) {
                    actions = null
                    deleting = p
                },
                AppleAction("取消", AppleAction.Style.Bold) { actions = null },
            ),
            onDismiss = { actions = null },
        )
    }
    deleting?.let { p ->
        AppleDialog(
            title = "确定要删除商品“${p.name}”吗？",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.deleteProduct(p.id)
                    deleting = null
                    message = "商品已删除。"
                },
            ),
            onDismiss = { deleting = null },
        )
    }
    paying?.let { total ->
        AppleDialog(
            title = "确认支付",
            message = "本次将花费 ${yuan(total)}",
            actions = listOf(
                AppleAction("取消") { paying = null },
                AppleAction("立即支付", AppleAction.Style.Bold) {
                    paying = null
                    if (app.wallet.spend(total)) {
                        store.checkout(total)
                        tab = 2
                        message = "支付成功！宝贝正在火速打包中~"
                    } else {
                        message = "余额不足！"
                    }
                },
            ),
            onDismiss = { paying = null },
        )
    }
    deletingRecord?.let { t ->
        val back = if (t.amount < 0) "返还" else "扣除"
        AppleDialog(
            title = "删除这条记录？",
            message = "${yuan(kotlin.math.abs(t.amount))} 会从余额中$back",
            actions = listOf(
                AppleAction("取消") { deletingRecord = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    app.wallet.set(app.wallet.balance.value - t.amount)
                    store.deleteTransaction(t.id)
                    deletingRecord = null
                    message = "该条记录已删除，余额已更新。"
                },
            ),
            onDismiss = { deletingRecord = null },
        )
    }
    message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }), onDismiss = { message = null })
    }
}
