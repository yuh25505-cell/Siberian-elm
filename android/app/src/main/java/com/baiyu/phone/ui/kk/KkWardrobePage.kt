package com.baiyu.phone.ui.kk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val kinds = listOf("头饰", "上装", "下装", "鞋子", "首饰", "特殊")

private fun JSONArray?.objects() = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

/** 刚试穿完的结果：衣服名字、带描述的清单、角色的反应。 */
private data class TryResult(val outfit: String, val detail: String, val reaction: String)

/** 试穿后同步心声：沿用上一条心声，只把服装换成这套。 */
private suspend fun syncInnerVoice(app: BaiyuApp, characterId: String, outfit: String) {
    val dao = app.db.messageDao()
    val old = dao.latestInnerVoice(characterId).first()
    val voice = runCatching { JSONObject(old.orEmpty()) }.getOrDefault(JSONObject()).put("clothing", "穿着$outfit")
    dao.save(
        MessageEntity(
            id = newId(),
            characterId = characterId,
            role = "assistant",
            content = voice.toString(),
            status = MessageStatus.DONE,
            createdAt = System.currentTimeMillis(),
            type = MessageType.INNER_VOICE,
        ),
    )
}

/** 去聊天里讨论（照网页版）：放一条换装提示、角色刚才的反应、一条只给AI看的提示。 */
private suspend fun sendToChat(app: BaiyuApp, characterId: String, name: String, r: TryResult) {
    val now = System.currentTimeMillis()
    val dao = app.db.messageDao()
    fun row(role: String, type: String, content: String, at: Long) =
        MessageEntity(newId(), characterId, role, content, MessageStatus.DONE, at, type)
    app.db.withTransaction {
        dao.save(row("user", MessageType.PAT, "[你为 $name 换上了：${r.outfit}]", now))
        dao.save(row("assistant", MessageType.TEXT, r.reaction, now + 1))
        dao.save(row("user", MessageType.HINT, "[系统提示：用户刚刚在衣帽间为你换上了【${r.detail}】。你的当前服装已更新。请基于这个新造型和用户继续对话。]", now + 2))
        app.db.characterDao().touch(characterId, r.reaction.take(60), now + 2)
    }
}

/** 衣帽间：挑衣服、让角色试穿、添置、穿搭记录。 */
@Composable
internal fun KkWardrobePage(vm: KkViewModel, onOpenChat: (String) -> Unit) {
    val c = vm.who ?: return
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by vm.store.monitors.collectAsStateWithLifecycle()
    // 和监控共用一个存放处，键名前加 wardrobe_，这样会一起进备份
    val key = "wardrobe_${c.id}"
    val items = all[key]?.optJSONArray("items").objects()
    val history = all[key]?.optJSONArray("history").objects()
    var kind by remember { mutableStateOf(kinds[1]) }
    val worn = remember(c.id) { mutableStateMapOf<String, JSONObject>() }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<TryResult?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var resetAsk by remember { mutableStateOf(false) }

    fun save(list: List<JSONObject>, log: List<JSONObject>) =
        vm.store.putMonitor(key, JSONObject().put("items", JSONArray(list)).put("history", JSONArray(log)))

    fun ask(prompt: String, done: (String) -> Unit) {
        if (busy) return
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) {
            note = "请先配置接口"
            return
        }
        busy = true
        vm.viewModelScope.launch {
            try {
                done(ChatClient().complete(cfg.copy(temperature = 0.85f), "", listOf("user" to prompt)).trim())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                note = "生成失败：${e.message}"
            } finally {
                busy = false
            }
        }
    }

    fun make(old: List<JSONObject>, log: List<JSONObject>) {
        val task = if (old.isEmpty()) "请根据你的人设生成你的衣柜内容，每个分类1-2件，总共10-15件。"
        else "请为你的衣柜添置3-5件新衣服，不要重复已有的：${old.joinToString("、") { it.optString("name") }}。"
        ask(
            "你现在是角色“${c.name}”，用户正在查看你的私人衣柜。角色人设：${c.aiPersona}\n$task\n分类只能是：${kinds.joinToString("、")}。charComment 用第一人称写你对这件衣服的看法。只返回JSON：{\"wardrobe\":[{\"category\":\"鞋子\",\"name\":\"\",\"icon\":\"emoji\",\"description\":\"\",\"imagePrompt\":\"english\",\"charComment\":\"\"}]}",
        ) { raw ->
            val added = runCatching { JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1)) }
                .getOrNull()?.optJSONArray("wardrobe").objects()
            if (added.isEmpty()) note = "AI返回的数据格式不正确。" else save(old + added, log)
        }
    }

    fun tryOn() {
        val picked = kinds.mapNotNull { worn[it] }
        if (picked.isEmpty()) return
        val list = picked.joinToString("\n") { "【${it.optString("category")}】${it.optString("name")} (${it.optString("description")}) 内心想法: ${it.optString("charComment")}" }
        ask(
            "用户在你的衣柜里挑选了一套衣服，并要求你穿上。你是角色“${c.name}”，人设：${c.aiPersona}\n衣服：\n$list\n请以第一人称做出穿上后的反应，包含动作或神态描写，30-60字，只返回纯文本。",
        ) { text ->
            val outfit = picked.joinToString("、") { it.optString("name") }
            val detail = picked.joinToString("、") { "${it.optString("name")}(${it.optString("description")})" }
            result = TryResult(outfit, detail, text)
            val entry = JSONObject().put("time", System.currentTimeMillis()).put("outfit", outfit).put("reaction", text)
            save(items, listOf(entry) + history)
            vm.viewModelScope.launch { syncInnerVoice(app, c.id, outfit) }
        }
    }

    LaunchedEffect(key) { if (items.isEmpty()) make(emptyList(), history) }

    val ink = MaterialTheme.colorScheme.onBackground
    Column(Modifier.fillMaxSize()) {
        KkHeader("${c.name}的衣帽间") {
            KkPill("添置") { make(items, history) }
            KkPill("记录") { showHistory = true }
            KkPill("重置") { resetAsk = true }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            kinds.forEach {
                Text(it, color = if (it == kind) ink else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = if (it == kind) 22.sp else 16.sp, modifier = Modifier.clickable { kind = it }.padding(vertical = 8.dp))
            }
        }
        HorizontalDivider(thickness = 3.dp, color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items.filter { it.optString("category") == kind }) { item ->
                val on = worn[kind]?.toString() == item.toString()
                val shape = RoundedCornerShape(18.dp)
                Row(
                    Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surface)
                        .border(2.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, shape)
                        .clickable { if (on) worn.remove(kind) else worn[kind] = item }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val art = item.optString("imagePrompt")
                    KkImage(
                        if (art.isBlank()) "" else "clothing product photography, $art, white background, flat lay style, no human",
                        Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)),
                    ) { Text(item.optString("icon"), fontSize = 36.sp) }
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(item.optString("name"), color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp)
                        Text(item.optString("description"), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                        if (on) Text("“${item.optString("charComment")}”", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
                    }
                }
            }
        }
        Button({ tryOn() }, Modifier.fillMaxWidth().padding(16.dp), enabled = !busy && worn.isNotEmpty()) {
            Text(if (busy) "请稍等…" else "让Ta穿上 ${kinds.mapNotNull { worn[it]?.optString("icon") }.joinToString("")}")
        }
    }

    note?.let { AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { note = null }), onDismiss = { note = null }) }
    result?.let { r ->
        AppleDialog(
            title = "换装完成",
            message = "${c.name} 换上了【${r.outfit}】\n\n“${r.reaction}”",
            actions = listOf(
                AppleAction("就在这看") { result = null },
                AppleAction("去讨论", AppleAction.Style.Bold) {
                    result = null
                    vm.viewModelScope.launch {
                        sendToChat(app, c.id, c.name, r)
                        onOpenChat(c.id)
                    }
                },
            ),
            onDismiss = { result = null },
        )
    }
    if (resetAsk) {
        AppleDialog(
            title = "重新生成衣柜？",
            actions = listOf(
                AppleAction("取消") { resetAsk = false },
                AppleAction("重新生成", AppleAction.Style.Destructive) {
                    resetAsk = false
                    worn.clear()
                    make(emptyList(), history)
                },
            ),
            onDismiss = { resetAsk = false },
        )
    }
    if (showHistory) {
        AlertDialog(
            onDismissRequest = { showHistory = false },
            confirmButton = { TextButton({ showHistory = false }) { Text("好") } },
            title = { Text("穿搭日记") },
            text = {
                LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (history.isEmpty()) item { Text("暂无记录") }
                    items(history) {
                        Column {
                            Text(SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(it.optLong("time"))), fontSize = 12.sp)
                            Text(it.optString("outfit"), fontSize = 15.sp)
                            Text(it.optString("reaction"), fontSize = 14.sp)
                        }
                    }
                }
            },
        )
    }
}
