package com.baiyu.phone.ui.phone

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.kk.KkHeader
import com.baiyu.phone.ui.kk.KkPill
import com.baiyu.phone.ui.kk.KkViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private fun JSONArray?.objects() = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

/** 角色手机：手机桌面 → 聊天列表 → 聊天内容。 */
@Composable
fun PhoneScreen(vm: KkViewModel) {
    val c = vm.who ?: return
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by vm.store.monitors.collectAsStateWithLifecycle()
    // 和查岗共用存放处，键名前加 phone_，这样会一起进备份
    val key = "phone_${c.id}"
    val chats = all[key]?.optJSONArray("chats").objects()
    var inChats by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = inChats) { if (open != null) open = null else inChats = false }

    fun generate() {
        if (busy) return
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) {
            error = "请先配置接口"
            return
        }
        busy = true
        vm.viewModelScope.launch {
            try {
                val myName = c.myName.ifBlank { "我" }
                val recent = app.db.messageDao().recentDone(c.id, c.maxMemory.coerceAtLeast(1)).reversed()
                    .filter { it.type != MessageType.INNER_VOICE && it.type != MessageType.SUMMARY }
                    .joinToString("\n") { "${if (it.role == "user") myName else c.name}: ${it.content}" }
                val prompt = "你是角色“${c.name}”。人设：${c.aiPersona}\n你和用户最近的聊天：\n$recent\n" +
                    "请生成你手机里和其他人（朋友、家人、同事等，不包括用户）的聊天记录，4-6个会话，每个6-12条。" +
                    "只返回JSON：{\"chats\":[{\"name\":\"对方名字\",\"messages\":[{\"me\":true,\"text\":\"\"}]}]}，me 为 true 表示是你发的。"
                val raw = ChatClient().complete(cfg.copy(temperature = 0.9f), "", listOf("user" to prompt))
                val o = JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1))
                if (o.optJSONArray("chats").objects().isEmpty()) error = "AI返回的数据格式不正确。"
                else vm.store.putMonitor(key, o)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "生成失败：${e.message}"
            } finally {
                busy = false
            }
        }
    }

    val ink = MaterialTheme.colorScheme.onBackground
    val current = open
    Column(Modifier.fillMaxSize()) {
        when {
            !inChats -> {
                KkHeader("${c.name}的手机") {}
                Column(Modifier.padding(28.dp).clickable { inChats = true }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF34C759)), contentAlignment = Alignment.Center) {
                        Text("💬", fontSize = 30.sp)
                    }
                    Text("聊天", color = ink, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
            current == null -> {
                KkHeader("聊天") { KkPill(if (chats.isEmpty()) "生成" else "刷新") { generate() } }
                LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp)) {
                    items(chats) { chat ->
                        Column(Modifier.fillMaxWidth().clickable { open = chat }.padding(vertical = 14.dp)) {
                            Text(chat.optString("name"), color = ink, fontSize = 17.sp)
                            Text(chat.optJSONArray("messages").objects().lastOrNull()?.optString("text").orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, maxLines = 1)
                        }
                    }
                }
            }
            else -> {
                KkHeader(current.optString("name")) {}
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(current.optJSONArray("messages").objects()) { m ->
                        val me = m.optBoolean("me")
                        Box(Modifier.fillMaxWidth(), contentAlignment = if (me) Alignment.CenterEnd else Alignment.CenterStart) {
                            Text(
                                m.optString("text"),
                                color = if (me) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 16.sp,
                                modifier = Modifier.widthIn(max = 280.dp).clip(RoundedCornerShape(18.dp))
                                    .background(if (me) Color(0xFF007AFF) else MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    if (busy) AppleProgressDialog("正在读取手机...")
    error?.let { AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }), onDismiss = { error = null }) }
}
