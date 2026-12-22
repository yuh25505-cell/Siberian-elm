package com.baiyu.phone.ui.kk

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.kk.KkHouse
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 监控中心：每个房间一块画面，可刷新、继续、喊话。 */
@Composable
internal fun KkMonitorPage(vm: KkViewModel, house: KkHouse) {
    val c = vm.who ?: return
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by vm.store.monitors.collectAsStateWithLifecycle()
    val data = all[c.id]
    val feeds = data?.optJSONObject("feeds")
    var busy by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var speakTo by remember { mutableStateOf<String?>(null) }

    fun run(key: String, prompt: suspend (String) -> String, done: (String) -> Unit) {
        if (busy.isNotEmpty()) return
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) {
            error = "请先配置接口"
            return
        }
        busy = key
        vm.viewModelScope.launch {
            try {
                val myName = c.myName.ifBlank { "我" }
                val recent = app.db.messageDao().recentDone(c.id, c.maxMemory.coerceAtLeast(1)).reversed()
                    .filter { it.type != MessageType.INNER_VOICE && it.type != MessageType.SUMMARY }
                    .joinToString("\n") { "${if (it.role == "user") myName else c.name}: ${it.content}" }
                val ids = c.linkedWorldBookIds.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val books = if (ids.isEmpty()) "" else app.db.worldBookDao().getByIds(ids).joinToString("\n") { "[${it.name}]: ${it.content}" }
                val base = "角色名: ${c.name}\n角色人设: ${c.aiPersona}\n世界观设定:\n$books\n最近的聊天记录:\n$recent\n\n"
                done(ChatClient().complete(cfg.copy(temperature = 0.9f), "", listOf("user" to prompt(base))).trim())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "生成失败：${e.message}"
            } finally {
                busy = ""
            }
        }
    }

    fun connect() = run("all", { base ->
        base + "你是一个全知的监控系统AI。为角色家中的每一个区域生成此时此刻的监控画面描述，用客观冷静的第三人称视角；角色不在的区域就描述静态环境。区域: ${house.areas.joinToString("、") { it.name }}。只返回JSON: {\"characterLocation\":\"区域名\",\"feeds\":{\"区域名\":{\"description\":\"画面\",\"isCharacterPresent\":false}}}"
    }) { raw ->
        val o = runCatching { JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1)) }.getOrNull()
        if (o?.optJSONObject("feeds") == null) error = "AI返回的数据格式不正确。" else vm.store.putMonitor(c.id, o)
    }

    fun update(area: String, text: String) {
        val now = vm.store.monitors.value[c.id] ?: return
        val copy = JSONObject(now.toString())
        copy.getJSONObject("feeds").optJSONObject(area)?.put("description", text)
        vm.store.putMonitor(c.id, copy)
    }

    LaunchedEffect(c.id) {
        if (house.areas.none { feeds?.has(it.name) == true }) connect()
    }

    Column(Modifier.fillMaxSize()) {
        KkHeader("${c.name}的监控中心") { KkPill(if (busy == "all") "接入中" else "刷新") { connect() } }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(house.areas.filter { feeds?.has(it.name) == true }) { a ->
                val feed = feeds!!.getJSONObject(a.name)
                val old = feed.optString("description")
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF151517))) {
                    // 房间图做监控画面的背景，图没出来时露出深色底
                    KkImage(a.imagePrompt, Modifier.matchParentSize())
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(if (feed.optBoolean("isCharacterPresent")) "🟢" else "🔴", fontSize = 10.sp)
                            Text(a.name, color = Color.White, fontSize = 16.sp, modifier = Modifier.padding(start = 8.dp))
                        }
                        Spacer(Modifier.height(96.dp))
                        Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.65f)).padding(14.dp)) {
                            Text(if (busy == a.name) "正在刷新信号..." else old, color = Color.White, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(bottom = 10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                KkPill("重刷") {
                                    run(a.name, { it + "你是监控系统AI。忽略之前的状态，重新生成角色在【${a.name}】里的全新状态。第三人称客观描述，只返回纯文本。" }) { update(a.name, it) }
                                }
                                KkPill("继续") {
                                    run(a.name, { it + "你是监控系统AI。【${a.name}】上一秒的画面：“$old”。顺着时间线连贯描述下一秒。第三人称客观描述，只返回纯文本。" }) { update(a.name, it) }
                                }
                                KkPill("喊话") { speakTo = a.name }
                            }
                        }
                    }
                }
            }
        }
    }

    speakTo?.let { area ->
        var words by remember { mutableStateOf("") }
        var disguise by remember { mutableStateOf(false) }
        var identity by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { speakTo = null }) {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("对【$area】喊话", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp)
                    OutlinedTextField(words, { words = it }, Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("使用变声器", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        Switch(disguise, { disguise = it }, colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF34C759)))
                    }
                    if (disguise) OutlinedTextField(identity, { identity = it }, Modifier.fillMaxWidth(), label = { Text("伪装身份") })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton({ speakTo = null }) { Text("取消") }
                        TextButton({
                            val said = words.trim()
                            if (said.isEmpty()) return@TextButton
                            speakTo = null
                            val before = feeds?.optJSONObject(area)?.optString("description").orEmpty()
                            val sound = if (disguise) "监控扬声器里传来经过变声的陌生声音，听起来像【${identity.ifBlank { "陌生人" }}】：“$said”。你完全没听出这是${c.myName.ifBlank { "用户" }}。"
                            else "监控扬声器里传来你非常熟悉的${c.myName.ifBlank { "用户" }}的声音：“$said”。"
                            run(area, { it + "你现在是角色“${c.name}”，正在【$area】里。刚才：$before。突然，$sound 请以第一人称紧接着刚才的状态做出反应，包含心理活动、动作和说的话，只返回纯文本。" }) { update(area, it) }
                        }) { Text("发送") }
                    }
                }
            }
        }
    }
    error?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好") { error = null }),
            onDismiss = { error = null },
        )
    }
}
