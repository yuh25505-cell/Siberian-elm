package com.baiyu.phone.ui.taobao

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.taobao.Food
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.domain.taobao.FoodAi
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

private val Blue = Color(0xFF0A84FF)

/** 外卖：蓝色顶部 + 搜索栏 + 左图右字的美食清单。点一下出选项：点餐、编辑、删除。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ElemePage(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { TaobaoStore.get(app) }
    val state by store.value.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<Food?>(null) }
    var actions by remember { mutableStateOf<Food?>(null) }
    var deleting by remember { mutableStateOf<Food?>(null) }
    var ordering by remember { mutableStateOf<Food?>(null) }
    var keyword by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    BackHandler { if (editing != null) editing = null else onClose() }

    ordering?.let { food ->
        FoodOrderPage(food) { ordering = null }
        return
    }
    editing?.let { food ->
        FoodEditor(food, onCancel = { editing = null }) { saved ->
            val old = state.foods.any { it.id == saved.id }
            store.saveFood(saved)
            editing = null
            notice = if (old) "美食信息已更新！" else "新美食已添加！"
        }
        return
    }

    fun generate(word: String) {
        if (loading) return
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) {
            notice = "请先配置接口"
            return
        }
        loading = true
        scope.launch {
            try {
                val list = FoodAi.foods(word, cfg)
                list.forEach { store.saveFood(it) }
                notice = "已添加 ${list.size} 款美食"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = e.message ?: "生成失败"
            } finally {
                loading = false
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(Blue).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = Color.White, fontSize = 30.sp, modifier = Modifier.clickable(onClick = onClose).padding(end = 14.dp))
            Text("外卖", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(if (loading) "生成中…" else "AI生成", color = Color.White, fontSize = 16.sp, modifier = Modifier.clickable { generate("") }.padding(end = 16.dp))
            Text("清空", color = Color.White, fontSize = 16.sp, modifier = Modifier.clickable { clearing = true }.padding(end = 16.dp))
            Text("＋", color = Color.White, fontSize = 28.sp, modifier = Modifier.clickable {
                editing = Food(UUID.randomUUID().toString(), "", 0.0, "", "")
            })
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Card(Modifier.weight(1f)) {
                Box(Modifier.padding(12.dp)) {
                    if (keyword.isEmpty()) Text("搜索美食", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
                    BasicTextField(
                        value = keyword,
                        onValueChange = { keyword = it },
                        singleLine = true,
                        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                        cursorBrush = SolidColor(Blue),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Text("搜索", color = Blue, fontSize = 16.sp, modifier = Modifier.clickable {
                if (keyword.isBlank()) notice = "请输入你想搜索的商品关键词！" else generate(keyword.trim())
            }.padding(start = 12.dp))
        }
        if (state.foods.isEmpty()) {
            EmptyText("还没有美食")
        } else {
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.foods, key = { it.id }) { f ->
                    Card(Modifier.fillMaxWidth().combinedClickable(onClick = { actions = f }, onLongClick = { actions = f })) {
                        Row(Modifier.padding(10.dp)) {
                            ProductImage(f.image, Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)))
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(f.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text(f.restaurant, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(yuan(f.price), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Blue)
                            }
                        }
                    }
                }
            }
        }
    }

    actions?.let { f ->
        AppleDialog(
            title = f.name,
            actions = listOf(
                AppleAction("给角色点一份") {
                    actions = null
                    ordering = f
                },
                AppleAction("编辑") {
                    actions = null
                    editing = f
                },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    actions = null
                    deleting = f
                },
                AppleAction("取消", AppleAction.Style.Bold) { actions = null },
            ),
            onDismiss = { actions = null },
        )
    }
    deleting?.let { f ->
        AppleDialog(
            title = "删除“${f.name}”？",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.deleteFood(f.id)
                    deleting = null
                    notice = "该美食已从列表中移除。"
                },
            ),
            onDismiss = { deleting = null },
        )
    }
    if (clearing) {
        AppleDialog(
            title = "确认清空",
            message = "确定要清空饿了么的所有美食吗？此操作无法恢复。",
            actions = listOf(
                AppleAction("取消") { clearing = false },
                AppleAction("清空", AppleAction.Style.Destructive) {
                    state.foods.forEach { store.deleteFood(it.id) }
                    clearing = false
                    notice = "所有美食已被清空！"
                },
            ),
            onDismiss = { clearing = false },
        )
    }
    notice?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null }), onDismiss = { notice = null })
    }
}

@Composable
private fun FoodEditor(food: Food, onCancel: () -> Unit, onSave: (Food) -> Unit) {
    var name by remember { mutableStateOf(food.name) }
    var price by remember { mutableStateOf(if (food.price > 0) food.price.toString() else "") }
    var image by remember { mutableStateOf(food.image) }
    var restaurant by remember { mutableStateOf(food.restaurant) }
    var invalid by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text("取消", color = Blue, fontSize = 17.sp, modifier = Modifier.clickable(onClick = onCancel))
            Spacer(Modifier.weight(1f))
            Text("保存", color = Blue, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                val v = price.trim().toDoubleOrNull()
                if (name.isNotBlank() && v != null && v.isFinite() && v > 0) {
                    onSave(Food(food.id, name.trim(), v, image.trim(), restaurant.trim().ifBlank { "私房小厨" }))
                } else {
                    invalid = true
                }
            })
        }
        listOf<Triple<String, String, (String) -> Unit>>(
            Triple("名称", name) { name = it },
            Triple("价格", price) { price = it },
            Triple("图片链接", image) { image = it },
            Triple("店铺", restaurant) { restaurant = it },
        ).forEach { (label, value, change) ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp)) {
                    Text(label, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(80.dp))
                    BasicTextField(
                        value = value,
                        onValueChange = change,
                        singleLine = true,
                        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                        cursorBrush = SolidColor(Blue),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    if (invalid) {
        AppleDialog(
            title = "请填写美食名称和有效价格！",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { invalid = false }),
            onDismiss = { invalid = false },
        )
    }
}
