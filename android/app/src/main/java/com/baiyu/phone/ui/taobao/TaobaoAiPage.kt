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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.taobao.Product
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.domain.taobao.TaobaoAi
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** AI 找货：上面搜索框，下面结果清单，点“添加”放进首页。 */
@Composable
internal fun AiProductPage(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { TaobaoStore.get(app) }
    val scope = rememberCoroutineScope()
    var keyword by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Product>>(emptyList()) }
    var added by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    BackHandler(onBack = onClose)

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Card(Modifier.weight(1f)) {
                BasicTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    singleLine = true,
                    textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                    cursorBrush = SolidColor(Orange),
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                )
            }
            Text("取消", color = Orange, fontSize = 16.sp, modifier = Modifier.clickable(onClick = onClose).padding(start = 12.dp))
        }
        OrangeButton(if (loading) "生成中…" else "AI 生成商品", Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            if (loading) return@OrangeButton
            val cfg = app.apiSettings.config.value
            if (!cfg.ready) {
                error = "请先配置API！"
                return@OrangeButton
            }
            loading = true
            scope.launch {
                try {
                    results = TaobaoAi.products(keyword.trim(), cfg)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = e.message ?: "生成失败"
                } finally {
                    loading = false
                }
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(results, key = { it.id }) { p ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text(yuan(p.price), color = Orange, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        }
                        val done = p.id in added
                        Text(
                            if (done) "已添加" else "＋ 添加",
                            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else Orange,
                            fontSize = 15.sp,
                            modifier = Modifier.clickable(enabled = !done) {
                                store.saveProduct(p)
                                added = added + p.id
                            }.padding(8.dp),
                        )
                    }
                }
            }
        }
    }
    error?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }), onDismiss = { error = null })
    }
}
