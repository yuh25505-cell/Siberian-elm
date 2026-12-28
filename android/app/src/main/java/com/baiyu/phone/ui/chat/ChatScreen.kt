package com.baiyu.phone.ui.chat

import java.io.File
import com.baiyu.phone.data.settings.ChatLookStore
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.CompositionLocalProvider
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.favorite.FavoriteStore
import com.baiyu.phone.data.lovers.LoversStore
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.settings.Relation
import com.baiyu.phone.data.settings.RelationStore
import com.baiyu.phone.domain.RelationFlow
import com.baiyu.phone.domain.StatusText
import com.baiyu.phone.domain.group.GroupMeta
import com.baiyu.phone.domain.reply.BubblePreview
import com.baiyu.phone.domain.reply.Poll
import com.baiyu.phone.domain.reply.PollCodec
import com.baiyu.phone.domain.reply.RedPacketCodec
import com.baiyu.phone.domain.reply.TransferCodec
import com.baiyu.phone.domain.reply.TransferStatus
import com.baiyu.phone.domain.template.DEFAULT_TOP
import com.baiyu.phone.domain.template.TplSection
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.roleTags
import com.baiyu.phone.ui.music.ListenPage

private const val CHAT_FAVORITE_SOURCE = "来自聊天"

@Composable
fun ChatScreen(
    cid: String,
    onOpenApiSettings: () -> Unit,
    onOpenCharacter: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onManageStickers: () -> Unit
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: ChatViewModel = viewModel(key = "chat-$cid") { ChatViewModel(app, cid) }
    val items = vm.messages.collectAsLazyPagingItems()
    val title by vm.title.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val isGroup by vm.isGroup.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val memberNames by vm.memberNames.collectAsStateWithLifecycle()
    val meta by vm.groupMeta.collectAsStateWithLifecycle()
    val announcement by vm.announcement.collectAsStateWithLifecycle()
    val myName by vm.myName.collectAsStateWithLifecycle()
    val replyTo by vm.replyTo.collectAsStateWithLifecycle()
    val voices by vm.innerVoices.collectAsStateWithLifecycle()
    val stickers by vm.stickers.collectAsStateWithLifecycle()
    val stickerCategories by vm.stickerCategories.collectAsStateWithLifecycle()
    val summaryDue by vm.summaryDue.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val flashId = rememberChatJump(cid, listState, items)
    val relations by RelationStore.get(app).value.collectAsStateWithLifecycle()
    val relation = relations.of(cid)
    val friend = isGroup || relation.status == Relation.FRIEND
    val relationError by RelationFlow.error.collectAsStateWithLifecycle()
    var applyInput by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val userMuted = isGroup && meta.isMuted(GroupMeta.USER)
    val canEditNotice = meta.isOwner(GroupMeta.USER) || meta.isAdmin(GroupMeta.USER)

    var needApi by remember { mutableStateOf(false) }
    var editStatus by remember { mutableStateOf(false) }
    var showVoice by remember { mutableStateOf(false) }
    var showNotice by remember { mutableStateOf(false) }
    var showStickers by remember { mutableStateOf(false) }
    var listen by remember { mutableStateOf(false) }
    var attachMenu by remember { mutableStateOf(false) }
    var inviteMsg by remember { mutableStateOf<MessageEntity?>(null) }
    val loveSpaces by LoversStore.get(app).spaces.collectAsStateWithLifecycle()
    var photoChoice by remember { mutableStateOf(false) }
    var photoInput by remember { mutableStateOf(false) }
    var voiceInput by remember { mutableStateOf(false) }
    var patInput by remember { mutableStateOf(false) }
    var patMember by remember { mutableStateOf<Pair<String, String>?>(null) }
    var transferInput by remember { mutableStateOf(false) }
    var redPacketInput by remember { mutableStateOf(false) }
    var pollInput by remember { mutableStateOf(false) }
    var pollEnd by remember { mutableStateOf<MessageEntity?>(null) }
    var pollResult by remember { mutableStateOf<Poll?>(null) }
    var packetView by remember { mutableStateOf<PacketView?>(null) }
    var pendingView by remember { mutableStateOf<PacketView?>(null) }
    var transferMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var menuMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var editMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf<List<MessageEntity>?>(null) }
    var notice by remember { mutableStateOf<Pair<String, String>?>(null) }
    val selecting = picked.isNotEmpty()

    /** 关掉提示框；如果是领红包后的提示，接着打开红包详情（和网页版一样先提示、再看详情）。 */
    val closeNotice: () -> Unit = {
        notice = null
        pendingView?.let { packetView = it }
        pendingView = null
    }

    /** 群里被禁言时，所有“发言”类的操作都不执行，提示一句。 */
    val guard: (() -> Unit) -> Unit = { action ->
        if (userMuted) notice = "提示" to "你已被禁言，无法发言！" else action()
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) guard { vm.sendImage(uri) { notice = "提示" to "这张照片读不出来。" } }
    }

    /** 点红包：已领完/我领过/专属不是给我的，只看详情；否则先领，再提示领到多少，最后看详情。 */
    val tapPacket: (MessageEntity) -> Unit = { m ->
        val p = RedPacketCodec.decode(m.extra)
        if (p != null) {
            val view = PacketView(p, m.content, m.createdAt)
            val onlyLook = p.finished || p.amountOf(myName) != null ||
                (p.kind == RedPacketCodec.DIRECT && p.receiver != myName)
            if (onlyLook) {
                packetView = view
            } else {
                vm.claimRedPacket(m) { r ->
                    if (r == null) {
                        pendingView = view
                        notice = "手慢了" to "红包已被领完！"
                    } else {
                        val next = RedPacketCodec.decode(r.extra) ?: p
                        pendingView = PacketView(next, m.content, m.createdAt)
                        notice = "恭喜！" to "你领取了 ${p.sender} 的红包，金额为 ${RedPacketCodec.money(r.amount)} 元。"
                    }
                }
            }
        }
    }

    LifecycleResumeEffect(cid) {
        AppState.openChatId = cid
        vm.markRead()
        onPauseOrDispose { if (AppState.openChatId == cid) AppState.openChatId = null }
    }

    LaunchedEffect(items.itemCount) {
        if (listState.firstVisibleItemIndex <= 2) listState.animateScrollToItem(0)
    }

    BackHandler(enabled = selecting) { picked = emptySet() }
    BackHandler(enabled = showStickers && !selecting) { showStickers = false }

    val stickerPanel: (@Composable () -> Unit)? = if (showStickers) {
        {
            StickerPanel(
                stickers = stickers,
                categories = stickerCategories,
                onPick = { s -> guard { vm.sendSticker(s); showStickers = false } },
                onManage = onManageStickers
            )
        }
    } else {
        null
    }

    val looks by ChatLookStore.get(app).value.collectAsStateWithLifecycle()
    val wallpaper = looks.backgroundOf(cid)
    val source = looks.of(cid).template
    val template = remember(source) { templateOf(source) }
    val pageColor = template.page?.current()
    val userLooks by LookStore.get(app).value.collectAsStateWithLifecycle()
    val statusText = StatusText.of(userLooks.picks[StatusText.key(cid)], status)
    val statusLine: (@Composable () -> Unit)? = if (!isGroup && title.isNotBlank()) {
        { StatusLine(statusText, StatusText.away(userLooks.picks, cid, status)) }
    } else {
        null
    }
    val onTitle: (() -> Unit)? = if (!isGroup && !busy) ({ editStatus = true }) else null

    val reroll: () -> Unit = {
        when {
            busy || !friend -> Unit
            !vm.apiReady() -> needApi = true
            else -> vm.reroll { notice = "提示" to "请在AI回复后使用此功能。" }
        }
    }
    val openSettings: () -> Unit = { if (isGroup) onOpenGroup(cid) else onOpenCharacter(cid) }

    val nameOf: (MessageEntity) -> String = { m ->
        when {
            m.role == "user" -> if (isGroup) myName else "我"
            isGroup -> members[m.sender]?.name ?: "成员"
            else -> vm.characterName()
        }
    }

    val pickedMessages: () -> List<MessageEntity> = {
        items.itemSnapshotList.items
            .filter { it.id in picked && it.status != MessageStatus.PENDING }
            .sortedBy { it.createdAt }
    }

    val favoritePicked: () -> Unit = {
        val store = FavoriteStore.get(app)
        var added = 0
        pickedMessages().forEach { m ->
            val author = nameOf(m)
            val text = if (m.type == "text") m.content else BubblePreview.snippet(m.type, m.content)
            // 表情和真实照片连图一起收藏
            val picture = when {
                m.type == MessageType.STICKER -> m.extra
                (m.type == MessageType.IMAGE || m.type == MessageType.NAI_IMAGE) && m.extra.startsWith("/") -> m.extra
                else -> ""
            }
            val had = store.items.value.any {
                it.source == CHAT_FAVORITE_SOURCE && it.author == author &&
                    if (picture.isBlank()) it.text == text else it.body == m.id
            }
            if (!had) {
                if (picture.isBlank()) {
                    store.add(CHAT_FAVORITE_SOURCE, author, text)
                } else {
                    store.add(CHAT_FAVORITE_SOURCE, author, text, listOf(picture), m.id)
                }
                added++
            }
        }
        picked = emptySet()
        notice = "提示" to if (added > 0) "已成功收藏 $added 条消息！" else "选中的消息均已收藏过。"
    }

    /** 只给“自己排过顶栏的模板”用的文字菜单。 */
    val menuButtons: @Composable () -> Unit = {
        Row {
            TextButton(onClick = reroll) { Text("重新生成", fontSize = 16.sp) }
            if (isGroup) {
                TextButton(onClick = { showNotice = true }) { Text("公告", fontSize = 16.sp) }
            } else {
                TextButton(onClick = { showVoice = true }) { Text("心声", fontSize = 16.sp) }
            }
            TextButton(onClick = openSettings) { Text("设定", fontSize = 16.sp) }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        for (section in template.sections) {
            key(section) {
                when (section) {
                    TplSection.TOP -> {
                        if (selecting) {
                            WebSelectionBar(
                                count = picked.size,
                                onCancel = { picked = emptySet() },
                                onFavorite = favoritePicked,
                                onShare = { sharing = pickedMessages().ifEmpty { null } },
                                onDelete = { confirmDelete = true }
                            )
                        } else if (template.top == DEFAULT_TOP) {
                            WebChatTopBar(
                                title = title,
                                isGroup = isGroup,
                                statusLine = statusLine,
                                onTitle = onTitle,
                                onNotice = { showNotice = true },
                                onVoice = { showVoice = true },
                                onListen = { listen = true },
                                onSettings = openSettings
                            )
                        } else {
                            ChatTopBar(
                                parts = template.top,
                                title = title,
                                cid = cid,
                                isGroup = isGroup,
                                avatar = template.topAvatar,
                                menu = menuButtons,
                                onTitle = onTitle,
                                subtitle = statusLine
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    TplSection.LIST -> Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (pageColor != null) {
                            Box(Modifier.fillMaxSize().background(pageColor))
                        } else if (wallpaper.isNotBlank()) {
                            AsyncImage(
                                model = File(wallpaper),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        DecorLayer(template.decors.filter { !it.above })
                        CompositionLocalProvider(
                            LocalChatLook provides looks.of(cid),
                            LocalPageTemplate provides template
                        ) {
                            LazyColumn(
                                state = listState,
                                reverseLayout = true,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 15.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                items(count = items.itemCount, key = items.itemKey { it.id }) { index ->
                                    items[index]?.let { m ->
                                        val speaker = if (isGroup && m.role == "assistant") {
                                            members[m.sender]?.let {
                                                Speaker(meta.nick(it.id, it.name), it.avatarPath, roleTags(meta, it.id), it.id)
                                            } ?: Speaker("成员", "")
                                        } else {
                                            null
                                        }
                                        // 和网页版一样：每天第一条消息上面显示日期时间（列表是倒着排的，下一个下标是更早的一条）
                                        val older = if (index + 1 < items.itemCount) items.peek(index + 1) else null
                                        val newDay = older == null || isNewDay(m.createdAt, older.createdAt)
                                        Column(
                                            Modifier.fillMaxWidth().background(
                                                if (m.id == flashId) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent
                                            )
                                        ) {
                                            if (newDay) DateStamp(m.createdAt)
                                            MessageBubble(
                                                m = m,
                                                selecting = selecting,
                                                selected = m.id in picked,
                                                onTap = { picked = if (m.id in picked) picked - m.id else picked + m.id },
                                                onLongPress = {
                                                    if (!selecting && m.status != MessageStatus.PENDING) menuMsg = m
                                                },
                                                onTransferTap = {
                                                    val info = TransferCodec.decode(m.extra)
                                                    if (m.role == "assistant" && info != null && !info.refund &&
                                                        info.status == TransferStatus.PENDING
                                                    ) {
                                                        transferMsg = m
                                                    }
                                                },
                                                speaker = speaker,
                                                onInviteTap = { if (m.role == "assistant" && m.extra == "pending") inviteMsg = m },
                                                myName = myName,
                                                onPacketTap = { tapPacket(m) },
                                                onAvatarTap = { if (speaker != null && speaker.id.isNotBlank()) patMember = speaker.id to speaker.name },
                                                onPollVote = { choice ->
                                                    val p = PollCodec.decode(m.extra)
                                                    if (p != null) {
                                                        if (p.closed) pollResult = p else vm.votePoll(m, choice)
                                                    }
                                                },
                                                onPollFooter = {
                                                    val p = PollCodec.decode(m.extra)
                                                    if (p != null) {
                                                        if (p.closed) pollResult = p else pollEnd = m
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        DecorLayer(template.decors.filter { it.above })
                    }
                    TplSection.INPUT -> if (!friend) {
                        RelationPanel(
                            relation = relation,
                            name = vm.characterName(),
                            onUnblock = { RelationFlow.unblock(app, cid) },
                            onForceApply = { if (vm.apiReady()) RelationFlow.aiApply(app, cid) else needApi = true },
                            onApply = { if (vm.apiReady()) applyInput = true else needApi = true },
                            onAccept = { RelationFlow.accept(app, cid) },
                            onReject = { RelationFlow.reject(app, cid) }
                        )
                    } else {
                        CompositionLocalProvider(
                            LocalReroll provides reroll,
                            LocalDescribePhoto provides { photoInput = true },
                            LocalUploadImage provides { photoPicker.launch("image/*") }
                        ) {
                            InputBar(
                                busy = busy,
                                replyLabel = replyTo?.let {
                                    "回复 ${vm.senderName(it)}: ${BubblePreview.snippet(it.type, it.content)}"
                                },
                                stickerOpen = showStickers,
                                onCancelReply = vm::cancelQuote,
                                onPlus = { showStickers = false; attachMenu = true },
                                onToggleStickers = { showStickers = !showStickers },
                                onFocus = { showStickers = false },
                                onSend = { text -> guard { vm.send(text) } },
                                onWait = { if (vm.apiReady()) vm.requestReply() else needApi = true },
                                onStop = vm::stop,
                                panel = stickerPanel,
                                parts = template.input,
                                atBottom = template.sections.last() == TplSection.INPUT
                            )
                        }
                    }
                }
            }
        }
    }

    if (listen) {
        ListenPage(onClose = { listen = false })
    }

    if (editStatus) {
        AppleInputDialog(
            title = "编辑对方状态",
            initial = statusText,
            confirmText = "确定",
            onConfirm = { text ->
                editStatus = false
                val value = StatusText.edited(status, text)
                LookStore.get(app).pick(StatusText.key(cid), value)
                notice = "状态已更新" to "“${vm.characterName()}”的当前状态已更新为：${StatusText.of(value, status)}"
            },
            onDismiss = { editStatus = false }
        )
    }

    if (applyInput) {
        AppleInputDialog(
            title = "好友申请理由",
            initial = "我们和好吧！",
            confirmText = "发送",
            multiline = true,
            onConfirm = { applyInput = false; RelationFlow.apply(app, cid, it.trim()) },
            onDismiss = { applyInput = false }
        )
    }

    relationError?.takeIf { it.first == cid }?.let { (_, reason) ->
        AppleDialog(
            title = "好友申请失败",
            message = reason,
            onDismiss = RelationFlow::clearError,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { RelationFlow.clearError() })
        )
    }

    if (showVoice) {
        InnerVoiceDialog(
            items = voices,
            charName = title,
            myName = myName,
            onClear = vm::clearInnerVoices,
            onDismiss = { showVoice = false }
        )
    }

    if (showNotice) {
        AnnouncementDialog(
            text = announcement,
            canEdit = canEditNotice,
            onSave = vm::saveAnnouncement,
            onDismiss = { showNotice = false }
        )
    }

    inviteMsg?.let { m ->
        AppleDialog(
            title = "开启情侣空间？",
            onDismiss = { inviteMsg = null },
            actions = listOf(
                AppleAction("接受", AppleAction.Style.Bold) { vm.respondInvite(m, true); inviteMsg = null },
                AppleAction("拒绝", AppleAction.Style.Destructive) { vm.respondInvite(m, false); inviteMsg = null },
                AppleAction("取消") { inviteMsg = null }
            )
        )
    }

    if (attachMenu) {
        AttachMenu(
            onPhoto = { attachMenu = false; photoChoice = true },
            onVoice = { attachMenu = false; voiceInput = true },
            onTransfer = { attachMenu = false; transferInput = true },
            onPat = { attachMenu = false; patInput = true },
            onDismiss = { attachMenu = false },
            onInvite = if (isGroup || cid in loveSpaces) null else ({ attachMenu = false; vm.inviteLovers() }),
            isGroup = isGroup,
            onRedPacket = { attachMenu = false; redPacketInput = true },
            onPoll = { attachMenu = false; pollInput = true },
            onCall = {
                attachMenu = false
                if (!vm.apiReady()) needApi = true else app.calls.start(cid)
            }
        )
    }

    if (photoChoice) {
        AppleDialog(
            title = "发照片",
            onDismiss = { photoChoice = false },
            actions = listOf(
                AppleAction("从相册选") { photoChoice = false; photoPicker.launch("image/*") },
                AppleAction("文字描述") { photoChoice = false; photoInput = true },
                AppleAction("取消", AppleAction.Style.Bold) { photoChoice = false }
            )
        )
    }

    if (photoInput) {
        AppleInputDialog(
            title = "发送照片",
            message = "请用文字描述您要发送的照片：",
            initial = "",
            confirmText = "确定",
            multiline = true,
            onConfirm = { text -> if (text.isNotBlank()) guard { vm.sendPhoto(text.trim()) }; photoInput = false },
            onDismiss = { photoInput = false }
        )
    }

    if (voiceInput) {
        AppleInputDialog(
            title = "你想说的话",
            initial = "",
            confirmText = "发送",
            multiline = true,
            onConfirm = { text -> guard { vm.sendVoice(text.trim()) }; voiceInput = false },
            onDismiss = { voiceInput = false }
        )
    }

    if (patInput) {
        PatDialog(
            name = vm.characterName(),
            onConfirm = { vm.pat(it); patInput = false },
            onDismiss = { patInput = false }
        )
    }

    patMember?.let { (id, name) ->
        PatDialog(
            name = name,
            onConfirm = { vm.patMember(id, it); patMember = null },
            onDismiss = { patMember = null }
        )
    }

    if (transferInput) {
        TransferDialog(
            name = vm.characterName(),
            onConfirm = { amount, note ->
                transferInput = false
                vm.sendTransfer(amount, note) { notice = "转账失败" to "余额不足。" }
            },
            onDismiss = { transferInput = false }
        )
    }

    if (redPacketInput) {
        RedPacketSendDialog(
            members = memberNames,
            onSend = { kind, total, count, receiver, greeting ->
                redPacketInput = false
                guard { vm.sendRedPacket(kind, total, count, receiver, greeting) }
            },
            onInvalid = { notice = "提示" to it },
            onDismiss = { redPacketInput = false }
        )
    }

    if (pollInput) {
        PollCreateDialog(
            onSend = { question, options ->
                pollInput = false
                guard { vm.sendPoll(question, options) }
            },
            onInvalid = { notice = "提示" to it },
            onDismiss = { pollInput = false }
        )
    }

    pollResult?.let { PollResultDialog(poll = it, onDismiss = { pollResult = null }) }

    pollEnd?.let { m ->
        AppleDialog(
            title = "结束投票",
            message = "确定要结束这个投票吗？结束后将无法再进行投票。",
            onDismiss = { pollEnd = null },
            actions = listOf(
                AppleAction("取消") { pollEnd = null },
                AppleAction("结束", AppleAction.Style.Destructive) {
                    vm.endPoll(m)
                    pollEnd = null
                }
            )
        )
    }

    packetView?.let { v ->
        RedPacketDetails(v = v, myName = myName, onDismiss = { packetView = null })
    }

    transferMsg?.let { m ->
        val from = if (isGroup) {
            members[m.sender]?.let { meta.nick(it.id, it.name) } ?: "成员"
        } else {
            vm.characterName()
        }
        TransferActionDialog(
            from = from,
            onAccept = { vm.respondTransfer(m, true); transferMsg = null },
            onDecline = { vm.respondTransfer(m, false); transferMsg = null },
            onDismiss = { transferMsg = null }
        )
    }

    if (summaryDue) {
        AppleDialog(
            title = "总结提醒",
            message = "对话已达到设定长度，你可以随时在“聊天设置”中点击“立即手动总结”来生成对话记忆。",
            onDismiss = vm::acknowledgeSummaryDue,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { vm.acknowledgeSummaryDue() })
        )
    }

    menuMsg?.let { m ->
        MessageMenu(
            m = m,
            onDismiss = { menuMsg = null },
            onEdit = { editMsg = m; menuMsg = null },
            onCopy = {
                clipboard.setText(AnnotatedString(m.content))
                menuMsg = null
            },
            onRecall = {
                menuMsg = null
                vm.recall(m) { notice = "操作失败" to "该消息发送已超过2分钟，无法撤回。" }
            },
            onQuote = { vm.quote(m); menuMsg = null },
            onSelect = { picked = setOf(m.id); menuMsg = null }
        )
    }

    editMsg?.let { m ->
        AppleInputDialog(
            title = "编辑消息",
            initial = m.content,
            confirmText = "保存",
            multiline = true,
            onConfirm = { vm.edit(m.id, it.trim()); editMsg = null },
            onDismiss = { editMsg = null }
        )
    }

    if (confirmDelete) {
        AppleDialog(
            title = "确认删除",
            message = "确定要删除选中的 ${picked.size} 条消息吗？",
            onDismiss = { confirmDelete = false },
            actions = listOf(
                AppleAction("取消") { confirmDelete = false },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    vm.delete(picked)
                    picked = emptySet()
                    confirmDelete = false
                }
            )
        )
    }

    sharing?.let { list ->
        ShareRecordPage(
            sourceId = cid,
            messages = list,
            nameOf = nameOf,
            onClose = { sharing = null },
            onSent = { count ->
                sharing = null
                picked = emptySet()
                notice = "分享成功" to "聊天记录已成功分享到 $count 个会话中。"
            }
        )
    }

    notice?.let { (t, msg) ->
        AppleDialog(
            title = t,
            message = msg,
            onDismiss = closeNotice,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { closeNotice() })
        )
    }

    if (needApi) {
        AppleDialog(
            title = "还没设置接口",
            onDismiss = { needApi = false },
            actions = listOf(
                AppleAction("取消") { needApi = false },
                AppleAction("去设置", AppleAction.Style.Bold) {
                    needApi = false
                    onOpenApiSettings()
                }
            )
        )
    }
}
