package com.baiyu.phone.ui.taobao

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.taobao.Product
import com.baiyu.phone.data.taobao.Review
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray

/** 商品详情里的买家评价。提示词照网页版 generateProductReviews。 */
@Composable
internal fun ReviewSection(p: Product) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { TaobaoStore.get(app) }
    val state by store.value.collectAsStateWithLifecycle()
    val reviews = state.reviews[p.id].orEmpty()
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<Pair<String, String?>?>(null) }

    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OrangeButton(if (loading) "生成中…" else "AI 生成评价", Modifier.fillMaxWidth()) {
            if (loading) return@OrangeButton
            val cfg = app.apiSettings.config.value
            if (!cfg.ready) {
                notice = "请先配置API！" to null
                return@OrangeButton
            }
            loading = true
            scope.launch {
                try {
                    val prompt = """
# 任务
你是一位专业的电商评论生成器。请你为以下商品生成3-5条风格各异的模拟买家评价。
# 商品信息
- 名称: ${p.name}
- 价格: ${p.price}元
- 分类: ${p.category.ifBlank { "未分类" }}
# 核心规则
1. 风格多样: 包含好评、中评/追评、差评、搞笑评论、简洁评论等不同风格。
2. 昵称真实: "author" 必须是随机的、生活化的购物App用户昵称。
3. 格式铁律: 回复【必须且只能】是一个严格的JSON数组，每个对象包含 "author" 和 "text" 两个字段。
""".trimIndent()
                    val raw = ChatClient().complete(cfg, "", listOf("user" to prompt))
                    val a = JSONArray(raw.substring(raw.indexOf('['), raw.lastIndexOf(']') + 1))
                    val list = List(a.length()) { a.getJSONObject(it) }
                        .map { Review(it.optString("author").ifBlank { "匿名用户" }, it.optString("text")) }
                        .filter { it.text.isNotBlank() }
                    if (list.isEmpty()) {
                        notice = "生成失败" to "AI没有返回可用的评价"
                    } else {
                        store.setReviews(p.id, list)
                        notice = "生成成功！" to "已成功生成 ${list.size} 条评价。"
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    notice = "生成失败" to "发生错误: ${e.message}"
                } finally {
                    loading = false
                }
            }
        }
        reviews.forEach { r ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(r.author, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(r.text, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
    notice?.let {
        AppleDialog(title = it.first, message = it.second, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null }), onDismiss = { notice = null })
    }
}
