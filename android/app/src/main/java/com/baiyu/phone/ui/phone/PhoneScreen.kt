package com.baiyu.phone.ui.phone

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.domain.phone.PhoneData
import com.baiyu.phone.domain.phone.PhoneSection
import com.baiyu.phone.domain.phone.objects
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.kk.KkViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 角色手机：手机主屏幕 → 各个应用 → 聊天内容。 */
@Composable
fun PhoneScreen(vm: KkViewModel) {
    val c = vm.who ?: return
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by vm.store.monitors.collectAsStateWithLifecycle()
    val everyone by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    // 和查岗共用存放处，键名前加 phone_，这样会一起进备份
    val key = "phone_${c.id}"
    val data = all[key] ?: JSONObject()
    var section by remember { mutableStateOf<PhoneSection?>(null) }
    var chat by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<Int?>(null) }
    var clearing by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf<Int?>(null) }
    var picking by remember { mutableStateOf(false) }

    BackHandler(enabled = section != null) { if (chat != null) chat = null else section = null }

    fun latest() = vm.store.monitors.value[key] ?: JSONObject()

    fun generate(s: PhoneSection, targets: List<CharacterEntity> = emptyList()) {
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
                val ids = c.linkedWorldBookIds.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val world = if (ids.isEmpty()) "" else app.db.worldBookDao().getByIds(ids)
                    .joinToString("\n") { "[${it.name}]: ${it.content}" }
                val extra = if (targets.isEmpty()) "" else
                    "\n\n# 指定生成指令\n必须为下面每一位角色各生成一段独立对话，不能遗漏，也不能编造其他人，contactName 用这里的名字：\n" +
                        targets.joinToString("\n") { "- ${it.name}: ${it.aiPersona}" }
                val prompt = PhoneData.prompt(s, c.name, c.aiPersona, myName, world, recent, latest()) + extra
                val raw = ChatClient().complete(cfg.copy(temperature = 0.9f), "", listOf("user" to prompt))
                val new = JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1))
                val merged = PhoneData.merge(latest(), new, s)
                if (merged == null) error = "AI返回的数据格式不正确。" else vm.store.putMonitor(key, merged)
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
    val s = section
    val openChat = chat?.let { data.optJSONArray("chats")?.optJSONObject(it) }
    Column(Modifier.fillMaxSize()) {
        if (s == null) {
            Text("${c.name}的手机", color = ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(24.dp))
            LazyVerticalGrid(GridCells.Fixed(3), contentPadding = PaddingValues(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                items(PhoneSection.entries.toList()) { a ->
                    Column(Modifier.clickable { section = a }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(66.dp).clip(RoundedCornerShape(17.dp)).background(Color(a.color)), contentAlignment = Alignment.Center) {
                            Text(a.icon, fontSize = 30.sp)
                        }
                        Text(a.title, color = ink, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButtonLike("‹", 32) { if (chat != null) chat = null else section = null }
                Text(openChat?.optString("name") ?: s.title, color = ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 4.dp))
                if (openChat == null) {
                    val has = data.has(s.key)
                    if (has) TextButtonLike("清空", 16, Color(0xFFFF3B30)) { clearing = true }
                    TextButtonLike(if (has) "刷新" else "生成", 16) {
                        if (s == PhoneSection.CHATS) picking = true else generate(s)
                    }
                }
            }
            if (openChat != null) PhoneChat(openChat) { removing = it }
            else PhoneList(s, data, onOpen = { i ->
                if (s == PhoneSection.CHATS) chat = i
                if (s == PhoneSection.ALBUM) photo = i
            }) { removing = it }
        }
    }

    if (picking) PhoneTargetDialog(
        options = everyone.filter { !it.isGroup && it.id != c.id },
        onDismiss = { picking = false },
    ) {
        picking = false
        generate(PhoneSection.CHATS, it)
    }
    removing?.let { i ->
        AppleDialog(
            title = "删除这一条？",
            actions = listOf(
                AppleAction("取消") { removing = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    section?.let { vm.store.putMonitor(key, PhoneData.remove(latest(), it, i, chat)) }
                    removing = null
                },
            ),
            onDismiss = { removing = null },
        )
    }
    if (clearing) AppleDialog(
        title = "清空${section?.title.orEmpty()}？",
        actions = listOf(
            AppleAction("取消") { clearing = false },
            AppleAction("清空", AppleAction.Style.Destructive) {
                section?.let { vm.store.putMonitor(key, PhoneData.clear(latest(), it)) }
                clearing = false
            },
        ),
        onDismiss = { clearing = false },
    )
    photo?.let { i ->
        AppleDialog(
            title = "照片",
            message = data.optJSONArray("photoAlbum").objects().getOrNull(i)?.optString("hiddenContent").orEmpty(),
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { photo = null }),
            onDismiss = { photo = null },
        )
    }
    if (busy) AppleProgressDialog("正在读取手机...")
    error?.let { AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }), onDismiss = { error = null }) }
}

@Composable
private fun TextButtonLike(text: String, size: Int, color: Color = Color(0xFF007AFF), onClick: () -> Unit) {
    Text(text, color = color, fontSize = size.sp, modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp))
}
