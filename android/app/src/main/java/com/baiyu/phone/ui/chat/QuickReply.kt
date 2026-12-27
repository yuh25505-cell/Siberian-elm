package com.baiyu.phone.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.domain.reply.WaimaiCodec
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.WebIcon
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** 一条快捷回复。type：text / voice_message / ai_image / transfer / waimai_request。 */
private data class QuickReply(val type: String, val content: String)

private val KINDS = listOf(
    "text" to "普通文本",
    "voice_message" to "语音消息",
    "ai_image" to "图片描述",
    "transfer" to "转账（备注，52元）",
    "waimai_request" to "外卖（商品名，20元）"
)

/** 网页版列表里的彩色小标签。 */
private val BADGES = mapOf(
    "voice_message" to ("语音" to Color(0xFF4CAF50)),
    "ai_image" to ("图片" to Color(0xFFFF9800)),
    "transfer" to ("转账" to Color(0xFFE91E63)),
    "waimai_request" to ("外卖" to Color(0xFF2196F3))
)

private const val ICON_EDIT =
    "M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7 M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"
private const val ICON_TRASH =
    "M3 6L5 6L21 6 M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"

// 借用查岗的存放处，会一起进备份，导入备份时整份覆盖
private const val KEY = "quickReplies"

private fun read(a: JSONArray?): List<QuickReply> {
    if (a == null) return emptyList()
    return (0 until a.length()).mapNotNull { i ->
        val o = a.optJSONObject(i)
        val item = if (o != null) {
            QuickReply(o.optString("type", "text"), o.optString("content"))
        } else {
            QuickReply("text", a.optString(i))
        }
        item.takeIf { it.content.isNotBlank() }
    }
}

private fun write(list: List<QuickReply>) = JSONArray().also { a ->
    list.forEach { a.put(JSONObject().put("type", it.type).put("content", it.content)) }
}

/** 输入框旁边的快捷回复按钮和弹窗。 */
@Composable
internal fun QuickReplyButton(onSendText: (String) -> Unit) {
    val context = LocalContext.current.applicationContext
    val app = context as BaiyuApp
    val store = remember { KkStore.get(context) }
    val monitors by store.monitors.collectAsState()
    val items = read(monitors[KEY]?.optJSONArray("list"))
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val screenHeight = LocalConfiguration.current.screenHeightDp
    var open by remember { mutableStateOf(false) }
    // 选类型和填内容时记着在改哪一条，-1 是新增
    var choosing by remember { mutableStateOf<Int?>(null) }
    var editing by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    fun current() = read(store.monitors.value[KEY]?.optJSONArray("list"))
    fun save(list: List<QuickReply>) = store.putMonitor(KEY, JSONObject().put("list", write(list)))

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            notice = try {
                val out = context.contentResolver.openOutputStream(uri, "wt") ?: error("无法写入文件")
                out.use { it.write(write(current()).toString(2).toByteArray()) }
                "导出成功"
            } catch (e: Exception) {
                "导出失败：${e.message}"
            }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            notice = try {
                val input = context.contentResolver.openInputStream(uri) ?: error("无法读取文件")
                val text = input.use { it.readBytes().decodeToString() }.removePrefix("\uFEFF")
                val added = read(JSONArray(text))
                save(current() + added)
                "成功导入 ${added.size} 条快捷回复"
            } catch (e: Exception) {
                "导入失败：${e.message}"
            }
        }
    }

    fun send(item: QuickReply) {
        open = false
        if (item.type == "text") {
            // 走普通发送，引用回复照样生效
            onSendText(item.content)
            return
        }
        val cid = AppState.openChatId ?: return
        scope.launch {
            when (item.type) {
                "voice_message" -> app.repository.addUserItem(cid, MessageType.VOICE, item.content)
                "ai_image" -> app.repository.addUserItem(cid, MessageType.IMAGE, item.content)
                "transfer" -> if (!app.repository.sendTransfer(cid, 52.0, item.content, "快捷转账给 ")) notice = "余额不足，无法发送快捷转账"
                "waimai_request" -> app.repository.addUserItem(cid, MessageType.WAIMAI, item.content, WaimaiCodec.create(20.0))
            }
        }
    }

    Text(
        "⚡",
        fontSize = 20.sp,
        color = colors.onSurfaceVariant,
        modifier = Modifier.clickable { open = true }.padding(horizontal = 6.dp, vertical = 8.dp)
    )

    if (open) {
        Dialog(onDismissRequest = { open = false }) {
            Surface(shape = RoundedCornerShape(14.dp), color = colors.surface) {
                Column(Modifier.fillMaxWidth().height((screenHeight * 0.6f).dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "快捷回复", color = colors.onSurface, fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                        )
                        Link("导入") { importer.launch("*/*") }
                        Link("导出") {
                            val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            exporter.launch("快捷回复-$date.json")
                        }
                        Text(
                            "+", color = colors.primary, fontSize = 24.sp,
                            modifier = Modifier.clickable { choosing = -1 }.padding(horizontal = 10.dp)
                        )
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                        if (items.isEmpty()) {
                            item {
                                Text(
                                    "列表为空，点击右上角 \"+\" 添加。", color = colors.onSurfaceVariant, fontSize = 15.sp,
                                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(20.dp)
                                )
                            }
                        }
                        itemsIndexed(items) { i, item ->
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    Modifier.weight(1f).clickable { send(item) }.padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BADGES[item.type]?.let { (name, color) ->
                                        Text(
                                            name, color = Color.White, fontSize = 12.sp,
                                            modifier = Modifier.padding(end = 5.dp).clip(RoundedCornerShape(4.dp))
                                                .background(color).padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(item.content, color = colors.onSurface, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.width(10.dp))
                                WebIcon(ICON_EDIT, "编辑", colors.onSurface.copy(alpha = 0.5f), 18.dp) { choosing = i }
                                WebIcon(ICON_TRASH, "删除", colors.onSurface.copy(alpha = 0.5f), 18.dp) {
                                    save(current().filterIndexed { n, _ -> n != i })
                                }
                            }
                            HorizontalDivider(color = colors.outlineVariant)
                        }
                    }
                    Box(
                        Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(10.dp))
                            .background(colors.primary).clickable { open = false }.padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) { Text("关闭", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }

    choosing?.let { at ->
        AppleDialog(
            title = "选择消息类型",
            onDismiss = { choosing = null },
            actions = KINDS.map { (type, label) ->
                AppleAction(label) { choosing = null; editing = at to type }
            } + AppleAction("取消", AppleAction.Style.Bold) { choosing = null }
        )
    }

    editing?.let { (at, type) ->
        AppleInputDialog(
            title = KINDS.first { it.first == type }.second,
            initial = items.getOrNull(at)?.content.orEmpty(),
            confirmText = "保存",
            multiline = true,
            onConfirm = { value ->
                val item = QuickReply(type, value.trim())
                val list = current()
                save(if (at < 0) list + item else list.mapIndexed { n, old -> if (n == at) item else old })
                editing = null
            },
            onDismiss = { editing = null }
        )
    }

    notice?.let {
        AppleDialog(title = it, onDismiss = { notice = null }, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null }))
    }
}

@Composable
private fun Link(text: String, onClick: () -> Unit) {
    Text(text, color = MaterialTheme.colorScheme.primary, fontSize = 14.sp, modifier = Modifier.clickable(onClick = onClick).padding(10.dp))
}
