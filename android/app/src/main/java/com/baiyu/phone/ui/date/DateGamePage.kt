package com.baiyu.phone.ui.date

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.room.withTransaction
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.date.DateRecord
import com.baiyu.phone.data.date.DateStore
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.domain.date.DateRole
import com.baiyu.phone.domain.date.DateRunner
import com.baiyu.phone.domain.date.DateValues
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.phone.rememberPhoneImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val sentenceRegex = Regex("[^。！？\\s][^。！？]*[。！？]?")
private const val CHOICE = "【你的选择】: "
private const val PASSION_START = "故事自然发展"
private const val WALLPAPER =
    ", vertical, phone wallpaper, cinematic lighting, masterpiece, best quality, beautiful anime style art"

/** 约会进行页：像视觉小说——上面是数值，下面是对白框，点一下翻下一句，最后一句出现选项。 */
@Composable
internal fun DateGamePage(sceneName: String, ch: CharacterEntity, onExit: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { DateStore.get(app) }
    val runner = remember { DateRunner(ChatClient()) }
    val scope = rememberCoroutineScope()

    val history = remember { mutableStateListOf<String>() }
    var values by remember { mutableStateOf(DateValues()) }
    var sentences by remember { mutableStateOf(emptyList<String>()) }
    var idx by remember { mutableStateOf(0) }
    var choices by remember { mutableStateOf(emptyList<String>()) }
    var spriteName by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var lastAction by remember { mutableStateOf<String?>(null) }
    var lastRedo by remember { mutableStateOf(false) }
    var role by remember { mutableStateOf<DateRole?>(null) }
    var ending by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<DateRecord?>(null) }
    var started by remember { mutableStateOf(false) }
    var passion by remember { mutableStateOf(false) }
    var busyText by remember { mutableStateOf("对方正在思考…") }
    val bgm = remember { BgmPlayer() }
    var music by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { bgm.stop() } }

    suspend fun loadRole(): DateRole {
        val myName = ch.myName.ifBlank { "我" }
        val recent = app.db.messageDao().recentDone(ch.id, 10).reversed()
            .filter { it.type == MessageType.TEXT }
            .joinToString("\n") { m ->
                "${if (m.role == "user") myName else ch.name}: ${m.content.take(50)}..."
            }
        val ids = ch.linkedWorldBookIds.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val books = if (ids.isEmpty()) "" else app.db.worldBookDao().getByIds(ids)
            .filter { it.content.isNotBlank() }
            .joinToString("\n") { "## 世界书: ${it.name}\n${it.content}" }
        return DateRole(ch.name, ch.aiPersona, ch.myPersona, books, recent)
    }

    fun finish(finalStory: String) {
        bgm.stop()
        val (rating, type) = ratingOf(values.romance, values.lust, values.completion)
        val full = history.toList() + if (finalStory.isBlank()) emptyList() else listOf("【旁白】: $finalStory")
        val r = DateRecord(newId(), ch.id, ch.name, sceneName, rating, type, full, System.currentTimeMillis())
        store.addRecord(r)
        summary = r
    }

    fun turn(action: String?, redo: Boolean = false) {
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) {
            error = "API未配置，无法继续约会。"
            return
        }
        busy = true
        error = null
        lastAction = action
        lastRedo = redo
        scope.launch {
            try {
                val r = role ?: loadRole().also { role = it }

                // 推进一轮：请求成功了才改历史和界面；返回 true 表示约会还在继续
                suspend fun step(act: String?, keep: Int, usePassion: Boolean): Boolean {
                    val hist = history.take(keep) + if (act != null) listOf(CHOICE + act) else emptyList()
                    val t = runner.next(cfg, r, sceneName, values, hist, act, usePassion)
                    while (history.size > keep) history.removeAt(history.lastIndex)
                    if (act != null) history.add(CHOICE + act)
                    values = t.values
                    if (t.over && (usePassion || t.values.completion >= 100)) {
                        finish(t.story)
                        return false
                    }
                    history.add("【旁白】: ${t.story}")
                    sentences = sentenceRegex.findAll(t.story).map { it.value }.toList().ifEmpty { listOf(t.story) }
                    idx = 0
                    choices = t.choices
                    spriteName = t.sprite
                    return true
                }

                // 重新生成：退回到做这次选择之前；成功了才真的换掉旧剧情
                var keep = history.size
                if (redo) {
                    if (keep > 0) keep--
                    if (keep > 0 && history[keep - 1].startsWith(CHOICE)) keep--
                }
                val going = step(action, keep, passion)
                // 激情值满了：接着进入激情剧情（和网页版一样，直接接上）
                if (going && !passion && values.lust >= 100) {
                    passion = true
                    busyText = "气氛变得有些不一样了…"
                    lastAction = PASSION_START
                    lastRedo = false
                    step(PASSION_START, history.size, true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "剧情加载失败，AI可能开小差了…\n(${e.message})"
            } finally {
                busy = false
                busyText = "对方正在思考…"
            }
        }
    }

    fun reroll() {
        val action = history.lastOrNull { it.startsWith(CHOICE) }?.removePrefix(CHOICE)
        turn(action, redo = true)
    }

    suspend fun post(shown: String, hint: String, type: String) {
        val now = System.currentTimeMillis()
        app.db.withTransaction {
            app.db.messageDao().save(MessageEntity(newId(), ch.id, "user", shown, MessageStatus.DONE, now, type, hint))
            app.db.characterDao().touch(ch.id, shown.take(60), now)
        }
    }

    fun leave(shared: DateRecord?) {
        scope.launch {
            if (shared != null) {
                val text = "[约会记录]\n约会场所: $sceneName\n约会评级: ${shared.rating}\n--------------------\n" +
                    shared.story.joinToString("\n")
                post(text, "", MessageType.TEXT)
                DateNotice.show("分享成功", "你们的约会记录已发送给Ta！")
            }
            val tip = "你和“${ch.name}”在“$sceneName”的约会结束了。"
            post(tip, tip, MessageType.PAT)
            onExit()
        }
    }

    LaunchedEffect(Unit) {
        if (!started) {
            started = true
            turn(null)
        }
    }
    BackHandler { if (summary == null) ending = true }

    val (c1, c2) = sceneColors(sceneName)
    val backdrop = rememberPhoneImage(store.value.value.background)
    val aiBackdrop = dateImageUrl(store.value.value.scenes.firstOrNull { it.name == sceneName }, WALLPAPER)
    val sprite = DateStore.activeSprites().firstOrNull { it.description == spriteName }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c1, c2)))) {
        if (backdrop != null) {
            AsyncImage(backdrop, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            if (sprite == null) {
                Text(sceneEmoji(sceneName), fontSize = 120.sp, modifier = Modifier.align(Alignment.Center).padding(bottom = 140.dp))
            }
            if (aiBackdrop.isNotEmpty()) {
                AsyncImage(rememberDateImage(aiBackdrop), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        if (sprite != null) DateSpriteLayer(sprite)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent, Color.Black.copy(alpha = 0.6f)))
            )
        )
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    "结束",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.35f))
                        .clickable { ending = true }.padding(horizontal = 14.dp, vertical = 6.dp),
                )
                if (!busy && error == null && sentences.isNotEmpty()) {
                    Text(
                        "重新生成",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.35f))
                            .clickable { reroll() }.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
                Text(
                    "音乐",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .clickable { music = true }.padding(horizontal = 14.dp, vertical = 6.dp),
                )
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Hearts("浪漫", values.romance, Color(0xFFFF8FAB))
                    Hearts("激情", values.lust, Gold)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.3f))) {
                    Box(Modifier.fillMaxWidth(values.completion / 100f).fillMaxHeight().background(Rose))
                }
                Text("${values.completion}%", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
            }
            Spacer(Modifier.weight(1f))

            val last = sentences.lastIndex
            Text(
                ch.name,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 14.dp).clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    .background(Rose).padding(horizontal = 14.dp, vertical = 5.dp),
            )
            Box(
                Modifier.fillMaxWidth().heightIn(min = 110.dp, max = 260.dp)
                    .clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.6f))
                    .clickable(enabled = !busy && sentences.isNotEmpty() && idx < last) { idx++ }
                    .padding(16.dp),
            ) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    val err = error
                    when {
                        busy -> Text(busyText, color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp)
                        err != null -> Text(err, color = Color(0xFFFF8A80), fontSize = 15.sp, lineHeight = 22.sp)
                        sentences.isNotEmpty() -> Text(sentences[idx.coerceIn(0, last)], color = Color.White, fontSize = 17.sp, lineHeight = 26.sp)
                    }
                }
                if (!busy && error == null && sentences.isNotEmpty() && idx < last) {
                    Text("▼", color = Rose, fontSize = 14.sp, modifier = Modifier.align(Alignment.BottomEnd))
                }
            }
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (error != null && !busy) {
                    DatePill("重试") { turn(lastAction, lastRedo) }
                }
                if (!busy && error == null && sentences.isNotEmpty() && idx >= last) {
                    choices.forEach { c -> DatePill(c) { turn(c) } }
                    DatePill("自定义行动…", dashed = true) { custom = true }
                }
            }
        }
    }

    if (music) DateBgmDialog(bgm) { music = false }
    if (ending) {
        AppleDialog(
            title = "结束约会",
            actions = listOf(
                AppleAction("继续约会") { ending = false },
                AppleAction("直接结束不记录", AppleAction.Style.Destructive) {
                    ending = false
                    leave(null)
                },
                AppleAction("生成并记录约会", AppleAction.Style.Bold) {
                    ending = false
                    finish("")
                },
            ),
            onDismiss = { ending = false },
        )
    }
    if (custom) {
        AppleInputDialog(
            title = "你的行动",
            initial = "",
            confirmText = "确定",
            onConfirm = {
                custom = false
                if (it.isNotBlank()) turn(it.trim())
            },
            onDismiss = { custom = false },
        )
    }
    summary?.let { r ->
        DateSummaryCard(
            ch.avatarPath, ch.name, sceneName, r.rating, r.ratingType, r.story,
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(r.timestamp)),
            onShare = { leave(r) },
            onClose = { leave(null) },
        )
    }
}

@Composable
private fun DatePill(text: String, dashed: Boolean = false, onClick: () -> Unit) {
    Text(
        text,
        color = Color.White,
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
            .background(if (dashed) Color.Black.copy(alpha = 0.35f) else Rose.copy(alpha = 0.85f))
            .then(if (dashed) Modifier.border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(50)) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
    )
}
