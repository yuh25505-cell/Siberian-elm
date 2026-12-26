package com.baiyu.phone.ui.taobao

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.taobao.Product
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import java.util.UUID

/** 首页：分类胶囊 + 两列商品。点开看详情，长按编辑或删除。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ShopPage(products: List<Product>, onOpen: (Product) -> Unit, onLong: (Product) -> Unit, onAdd: () -> Unit) {
    var category by rememberSaveable { mutableStateOf("") }
    var ai by rememberSaveable { mutableStateOf(false) }
    var eleme by rememberSaveable { mutableStateOf(false) }
    var linking by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var cleared by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val store = remember { TaobaoStore.get(context) }
    if (ai) {
        AiProductPage { ai = false }
        return
    }
    if (eleme) {
        ElemePage { eleme = false }
        return
    }
    if (linking) LinkAddDialog { linking = false }
    if (clearing) {
        AppleDialog(
            title = "确认清空",
            message = "确定要清空桃宝首页的所有商品吗？此操作将【一并清空购物车】，且无法恢复。",
            actions = listOf(
                AppleAction("取消") { clearing = false },
                AppleAction("清空", AppleAction.Style.Destructive) {
                    products.forEach {
                        store.removeFromCart(it.id)
                        store.deleteProduct(it.id)
                    }
                    clearing = false
                    cleared = true
                },
            ),
            onDismiss = { clearing = false },
        )
    }
    if (cleared) {
        AppleDialog(
            title = "操作成功",
            message = "所有商品及购物车已被清空！",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { cleared = false }),
            onDismiss = { cleared = false },
        )
    }
    val categories = products.map { it.category }.filter { it.isNotBlank() }.distinct()
    val shown = products.filter { category.isBlank() || category !in categories || it.category == category }.sortedBy { it.name }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("桃宝", color = Orange, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("清空", color = Orange, fontSize = 16.sp, modifier = Modifier.clickable { clearing = true }.padding(horizontal = 8.dp))
            Text("🍜", fontSize = 22.sp, modifier = Modifier.clickable { eleme = true }.padding(horizontal = 10.dp))
            Text("✨", fontSize = 22.sp, modifier = Modifier.clickable { ai = true }.padding(horizontal = 10.dp))
            Text("🔗", fontSize = 22.sp, modifier = Modifier.clickable { linking = true }.padding(horizontal = 10.dp))
            Text("＋", color = Orange, fontSize = 28.sp, modifier = Modifier.clickable(onClick = onAdd).padding(horizontal = 6.dp))
        }
        if (categories.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                (listOf("") + categories).forEach { c ->
                    val on = category == c
                    Text(
                        c.ifBlank { "全部" },
                        color = if (on) Color.White else MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 4.dp).clip(RoundedCornerShape(50))
                            .background(if (on) Orange else MaterialTheme.colorScheme.surface)
                            .clickable { category = c }.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
        }
        if (shown.isEmpty()) {
            EmptyText("还没有商品")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(shown, key = { it.id }) { p ->
                    Card(Modifier.combinedClickable(onClick = { onOpen(p) }, onLongClick = { onLong(p) })) {
                        Column {
                            ProductImage(p.image, Modifier.fillMaxWidth().aspectRatio(1f))
                            Text(p.name, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp))
                            Text(yuan(p.price), color = Orange, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(10.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DetailPage(p: Product, onAddToCart: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            ProductImage(p.image, Modifier.fillMaxWidth().aspectRatio(1f))
            Text(yuan(p.price), color = Orange, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp, top = 14.dp))
            Text(p.name, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            Text("店铺: 桃宝自营", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
            ReviewSection(p)
        }
        OrangeButton("加入购物车", Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), onAddToCart)
    }
}

/** 添加或编辑商品的整页。 */
@Composable
internal fun EditorPage(product: Product?, onSave: (Product) -> Unit, onCancel: () -> Unit, onError: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(product?.name.orEmpty()) }
    var price by rememberSaveable { mutableStateOf(product?.price?.toString().orEmpty()) }
    var image by rememberSaveable { mutableStateOf(product?.image.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(product?.category.orEmpty()) }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("取消", color = Orange, fontSize = 17.sp, modifier = Modifier.clickable(onClick = onCancel))
            Spacer(Modifier.weight(1f))
            Text(
                "保存",
                color = Orange,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable {
                    val v = price.trim().toDoubleOrNull()
                    if (name.isBlank() || v == null || !v.isFinite() || v <= 0) {
                        onError("请填写名称和有效价格")
                    } else {
                        onSave(Product(product?.id ?: UUID.randomUUID().toString(), name.trim(), v, image.trim(), category.trim()))
                    }
                },
            )
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ProductImage(image.trim(), Modifier.size(140.dp).align(Alignment.CenterHorizontally).clip(RoundedCornerShape(18.dp)))
            Field("名称", name) { name = it }
            Field("价格", price, KeyboardType.Decimal) { price = it }
            Field("图片链接", image, KeyboardType.Uri) { image = it }
            Field("分类", category) { category = it }
        }
    }
}

@Composable
private fun Field(label: String, value: String, type: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(80.dp))
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = type),
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(Orange),
                modifier = Modifier.weight(1f),
            )
        }
    }
}
