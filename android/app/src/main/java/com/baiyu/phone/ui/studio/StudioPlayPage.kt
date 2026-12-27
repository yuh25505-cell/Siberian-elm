package com.baiyu.phone.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.room.withTransaction
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.PendingChat
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.studio.StudioRecord
import com.baiyu.phone.data.studio.StudioStore
import com.baiyu.phone.domain.studio.Narration
import com.baiyu.phone.domain.studio.PlayMsg
import com.baiyu.phone.domain.studio.PlaySetup
import com.baiyu.phone.domain.studio.StudioRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.chat.ShareLink
import com.baiyu.phone.ui.chat.ShareLinkCodec
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleDialogFrame
import com.baiyu.phone.ui.components.AppleProgressDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/** 演绎页：旁白是居中的幕布卡片，我和对方的话是带头像的气泡。 */
@Composable
internal fun StudioPlayPage(setup: PlaySetup, onExit: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { StudioStore.get(app) }
    val runner = remember { StudioRunner(ChatClient()) }
    val scope = rememberCoroutineScope()
    val script = setup.script
    val history = remember {
        mutableStateListOf<PlayMsg>().apply {
            add(PlayMsg("system", "【故事背景】\n${script.background}"))
            if (script.opening.isNotBlank()) add(PlayMsg("system", "【开场白】\n${script.opening}"))
        }
    }
    var input by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmExit by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<Boolean?>(null) }
    var writing by remember { mutableStateOf(false) }
    var novel by remember { mutableStateOf<String?>(null) }
    var confirmShare by remember { mutableStateOf(false) }
    var sharedTo by remember { mutableStateOf<String?>(null) }
    val list = rememberLazyListState()
    BackHandler { confirmExit = true }

    val extra = (if (busy != null) 1 else 0) + (if (notice != null) 1 else 0)
    LaunchedEffect(history.size, busy, notice) {
        val n = history.size + extra
        if (n > 0) list.animateScrollToItem(n - 1)
    }

    fun respond() {
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) {
            error = "请先配置接口"
            return
        }
        notice = null
        busy = "${setup.aiChatName} 正在行动..."
        scope.launch {
            try {
                history.add(PlayMsg("assistant", runner.act(cfg, setup, history.toList())))
                busy = "故事发展中..."
                when (val n = runner.narrate(cfg, script, history.toList())) {
                    is Narration.Text -> history.add(PlayMsg("system", "【旁白】\n${n.text}"))
                    is Narration.End -> {
                        history.add(PlayMsg("system", "【结局】\n${n.text}"))
                        busy = null
                        delay(1500)
                        summary = true
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = if (busy == "故事发展中...") "[旁白生成失败: ${e.message}]" else "[AI出错了: ${e.message}]"
            } finally {
                busy = null
            }
        }
    }

    fun send() {
        val text = input.trim()
        if (text.isEmpty() || busy != null) return
        history.add(PlayMsg("user", text))
        input = ""
        respond()
    }

    fun reroll() {
        if (busy != null) return
        if (history.size < 2) {
            error = "还没有足够的内容来刷新哦。"
            return
        }
        val last = history.last()
        if (last.role == "system" && last.text.contains("【旁白】")) history.removeAt(history.lastIndex)
        val second = history.lastOrNull()
        if (second != null && second.role == "assistant") history.removeAt(history.lastIndex)
        respond()
    }

    fun writeNovel() {
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) {
            error = "请先配置接口"
            return
        }
        writing = true
        scope.launch {
            try {
                val text = runner.novel(cfg, setup, history.toList())
                store.addRecord(
                    StudioRecord(UUID.randomUUID().toString(), script.name, script.goal, text, System.currentTimeMillis(), setup.role1Name, setup.role2Name)
                )
                novel = text
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "生成失败：${e.message}"
            } finally {
                writing = false
            }
        }
    }

    /** 把小说发给扮演对手的角色，提示成功后跳进那个聊天。 */
    fun shareNovel(text: String) {
        scope.launch {
            val who = app.db.characterDao().list().firstOrNull {
                !it.isGroup && it.name == setup.aiChatName && it.avatarPath == setup.aiAvatar && it.aiPersona == setup.aiCorePersona
            }
            if (who == null) {
                error = "找不到扮演的角色"
                return@launch
            }
            val title = "我们共同演绎的小说：《${script.name}》"
            val card = ShareLinkCodec.encode(ShareLink(title, "点击查看我们共同创作的故事！", "小剧场", text))
            val now = System.currentTimeMillis()
            app.db.withTransaction {
                app.db.messageDao().save(
                    MessageEntity(UUID.randomUUID().toString(), who.id, "user", "$title\n\n$text", MessageStatus.DONE, now, MessageType.TEXT, card)
                )
                app.db.characterDao().touch(who.id, title, now)
            }
            sharedTo = who.id
        }
    }

    fun openShared(id: String) {
        sharedTo = null
        PendingChat.id = id
        onExit()
    }

    val userName = if (setup.userRole == 1) setup.role1Name else setup.role2Name
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        StudioHeader(script.name, left = "退场", onLeft = { confirmExit = true }, right = listOf("刷新" to { reroll() }))
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = list,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(history) { _, m ->
                when (m.role) {
                    "system" -> Curtain(m.text)
                    "user" -> Bubble(m.text, true, setup.userAvatar, userName)
                    else -> Bubble(m.text, false, setup.aiAvatar, setup.aiChatName)
                }
            }
            busy?.let { item { Curtain(it, faded = true) } }
            notice?.let { item { Curtain(it, faded = true) } }
        }
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(12.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Box(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 14.dp, vertical = 10.dp)) {
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    maxLines = 5,
                    textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                    cursorBrush = SolidColor(Amber),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                "发送",
                color = if (busy == null) Amber else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                modifier = Modifier.clickable(enabled = busy == null) { send() }.padding(start = 14.dp, bottom = 8.dp),
            )
        }
    }

    if (confirmExit) {
        AppleDialog(
            title = "确定要中途退出这次演绎吗？",
            actions = listOf(
                AppleAction("取消") { confirmExit = false },
                AppleAction("退出", AppleAction.Style.Destructive) {
                    confirmExit = false
                    summary = false
                },
            ),
            onDismiss = { confirmExit = false },
        )
    }
    if (summary != null && !writing && novel == null) {
        AppleDialog(
            title = if (summary == true) "演绎成功！" else "演绎结束",
            message = "故事目标：${script.goal}",
            actions = listOf(
                AppleAction("关闭", onClick = onExit),
                AppleAction("生成小说", AppleAction.Style.Bold) { writeNovel() },
            ),
            onDismiss = {},
        )
    }
    if (writing) AppleProgressDialog("正在将你们的演绎过程创作成小说...")
    novel?.let { text ->
        AppleDialogFrame(
            onDismiss = onExit,
            actions = listOf(
                AppleAction("分享给角色") { confirmShare = true },
                AppleAction("关闭", AppleAction.Style.Bold, onExit),
            ),
        ) {
            Text("故事", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text,
                fontSize = 15.sp,
                lineHeight = 24.sp,
                modifier = Modifier.padding(top = 10.dp).heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
            )
        }
        if (confirmShare) {
            AppleDialog(
                title = "确认分享",
                message = "确定要将这篇小说分享给“${setup.aiChatName}”吗？",
                actions = listOf(
                    AppleAction("取消") { confirmShare = false },
                    AppleAction("分享", AppleAction.Style.Bold) {
                        confirmShare = false
                        shareNovel(text)
                    },
                ),
                onDismiss = { confirmShare = false },
            )
        }
    }
    sharedTo?.let { id ->
        AppleDialog(
            title = "分享成功！",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { openShared(id) }),
            onDismiss = { openShared(id) },
        )
    }
    error?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }), onDismiss = { error = null })
    }
}

@Composable
private fun Curtain(text: String, faded: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(12.dp))
            .background(Amber.copy(alpha = if (faded) 0.07f else 0.13f)),
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(Amber))
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (faded) 0.6f else 1f),
            fontSize = 15.sp,
            lineHeight = 22.sp,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun Bubble(text: String, mine: Boolean, avatar: String, name: String) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!mine) Avatar(avatar, name, 36.dp, Modifier.padding(end = 8.dp))
        Text(
            text,
            color = if (mine) Color.White else MaterialTheme.colorScheme.onSurface,
            fontSize = 16.sp,
            lineHeight = 23.sp,
            modifier = Modifier.weight(1f, fill = false).clip(RoundedCornerShape(18.dp))
                .background(if (mine) Amber else MaterialTheme.colorScheme.surface).padding(horizontal = 14.dp, vertical = 10.dp),
        )
        if (mine) Avatar(avatar, name, 36.dp, Modifier.padding(start = 8.dp))
    }
}
