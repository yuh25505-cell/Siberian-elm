package com.baiyu.phone.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.repo.ChatRepository
import com.baiyu.phone.domain.reply.Quote
import com.baiyu.phone.domain.reply.QuoteCodec
import com.baiyu.phone.domain.template.CardKind
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.RoleTag
import com.baiyu.phone.ui.components.RoleTagData
import com.baiyu.phone.ui.components.StickerImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 群聊里一条消息是谁说的：名字（设过群昵称就是群昵称）、头像图片路径、名字旁的身份标签。单聊不用传。 */
data class Speaker(
    val name: String,
    val avatarPath: String,
    val tags: List<RoleTagData> = emptyList(),
    val id: String = ""
)

/**
 * 一条消息。平时点一下：语音展开或收起文字，描述的照片弹出描述，转账卡片触发收款，红包卡片触发领取或看详情，
 * 投票卡片点选项投票、点底部按钮结束或看结果，撤回提示弹出原文；
 * 对方的语音条点一下会连着后面同一个人的语音条一起展开并念出来，再点一下全部收起；
 * 长按：弹出消息菜单；多选模式下点一下：选中或取消选中。线下模式的叙事显示成整宽卡片。
 * 正在等回复时：群聊在底部显示“成员们正在输入...”，单聊不占位（顶栏已经在提示）。
 * speaker 不为空时（群聊里成员说的话），气泡上面带名字和身份标签。气泡两边都带头像和头像框，点对方头像拍一拍。
 * myName 是我在群里的名字（红包、投票卡片用它判断“我领了/我投了”）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    m: MessageEntity,
    selecting: Boolean,
    selected: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onTransferTap: () -> Unit,
    speaker: Speaker? = null,
    myName: String = "我",
    onPacketTap: () -> Unit = {},
    onPollVote: (String) -> Unit = {},
    onPollFooter: () -> Unit = {},
    onAvatarTap: () -> Unit = {},
    onInviteTap: () -> Unit = {}
) {
    if (m.type == MessageType.INNER_VOICE || m.type == MessageType.SUMMARY || m.type == MessageType.HINT) return
    if (m.status == MessageStatus.PENDING && m.content.isEmpty()) {
        SideEffect { FreshReply.expect(m) }
        if (speaker != null) {
            Text(
                "成员们正在输入...",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
            )
        }
        return
    }
    var open by remember { mutableStateOf(false) }
    var showRecall by remember { mutableStateOf(false) }
    val view = LocalView.current
    val aiVoice = m.type == MessageType.VOICE && m.role != "user"
    val chain by VoiceChain.state.collectAsState()
    val scope = rememberCoroutineScope()
    val appCtx = LocalContext.current.applicationContext
    val shown = if (aiVoice) m.id in chain.ids else open
    val tap: () -> Unit = {
        if (selecting) {
            onTap()
        } else if (aiVoice) {
            scope.launch { VoiceChain.toggle(appCtx, m) }
        } else {
            open = !open
        }
    }
    Box(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        when (m.type) {
            MessageType.RECALLED -> {
                // 对方刚发完就撤回：先让我看一眼原消息，再缩小淡出变成撤回提示。
                var peek by remember(m.id, m.type) {
                    mutableStateOf(m.extra.isNotBlank() && FreshReply.take(m))
                }
                if (peek) {
                    RecallFade({ peek = false }) {
                        SideBubble(
                            m.copy(type = MessageType.TEXT, content = m.extra, extra = ""),
                            false, {}, {}, speaker, selecting, myName, onAvatarTap
                        )
                    }
                } else {
                    CenterNotice(
                        m.content,
                        { if (selecting) onTap() else if (m.extra.isNotBlank()) showRecall = true },
                        onLongPress
                    )
                }
            }
            MessageType.PAT -> {
                // 对方刚拍过来的那一下，屏幕抖一下；翻旧记录不抖。
                LaunchedEffect(m.id, m.type) {
                    if (FreshReply.take(m)) shakeScreen(view)
                }
                CenterNotice(m.content, tap, onLongPress)
            }
            MessageType.SYSTEM, MessageType.STATUS -> CenterNotice(m.content, tap, onLongPress)
            MessageType.NARRATIVE -> NarrativeNotice(m.content, tap, onLongPress)
            MessageType.LOVERS_INVITE -> CardRow(m, speaker, myName) {
                InviteCard(m, { if (selecting) onTap() }, onLongPress)
            }
            MessageType.LOVERS_DISCONNECT -> CardRow(m, speaker, myName) {
                DisconnectCard(m, { if (selecting) onTap() }, onLongPress)
            }
            MessageType.WAIMAI -> WaimaiRow(m, speaker, myName, selecting, onTap, onLongPress)
            MessageType.OFFLINE -> OfflineCard(m.content, tap, onLongPress)
            MessageType.ELEME -> CardRow(m, speaker, myName) {
                ElemeCard(m, { if (selecting) onTap() }, onLongPress)
            }
            MessageType.KK_ITEM -> CardRow(m, speaker, myName) {
                KkShareCard(m, tap, onLongPress, openable = !selecting)
            }
            MessageType.TRANSFER -> CardRow(m, speaker, myName) {
                TransferCard(
                    m = m,
                    onTap = { if (selecting) onTap() else onTransferTap() },
                    onLongPress = onLongPress
                )
            }
            MessageType.RED_PACKET -> RedPacketRow(
                m = m,
                myName = myName,
                speaker = speaker,
                onTap = { if (selecting) onTap() else onPacketTap() },
                onLongPress = onLongPress
            )
            MessageType.POLL -> PollRow(
                m = m,
                myName = myName,
                speaker = speaker,
                onVote = { if (selecting) onTap() else onPollVote(it) },
                onFooter = { if (selecting) onTap() else onPollFooter() },
                onLongPress = onLongPress
            )
            else -> SideBubble(m, shown, tap, onLongPress, speaker, selecting, myName, onAvatarTap)
        }
        // 和网页版一样：选中的消息在头像那一侧盖一个蓝色小勾。
        if (selected) {
            val mine = m.role == "user"
            Box(
                Modifier
                    .align(if (mine) Alignment.CenterEnd else Alignment.CenterStart)
                    .offset(x = if (mine) 10.dp else (-10).dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) { Text("✔", color = Color.White, fontSize = 12.sp) }
        }
    }
    if (showRecall) {
        AppleDialog(
            title = "已撤回的消息",
            message = recalledText(m.extra),
            onDismiss = { showRecall = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { showRecall = false })
        )
    }
}

/** 原消息停 1.5～2.5 秒，再用 0.3 秒缩小淡出（和网页版一样）。 */
@Composable
private fun RecallFade(onDone: () -> Unit, content: @Composable () -> Unit) {
    val left = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        delay((1500L..2500L).random())
        left.animateTo(0f, tween(300))
        onDone()
    }
    Box(
        Modifier.graphicsLayer {
            alpha = left.value
            scaleX = 0.8f + 0.2f * left.value
            scaleY = 0.8f + 0.2f * left.value
        }
    ) { content() }
}

/** 撤回的文字消息看原文；别的类型只说撤回的是什么。 */
private fun recalledText(extra: String): String {
    if (!extra.startsWith(ChatRepository.RECALL_TYPE_MARK)) return "原文: \"$extra\""
    val kind = when (extra.removePrefix(ChatRepository.RECALL_TYPE_MARK)) {
        MessageType.VOICE -> "语音"
        MessageType.STICKER -> "表情"
        MessageType.IMAGE, MessageType.NAI_IMAGE -> "图片"
        else -> "其他"
    }
    return "撤回了一条[$kind]类型的消息"
}

/** 线下模式的叙事：整宽圆角卡片，左对齐，行距大一点方便读长段文字。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OfflineCard(text: String, onTap: () -> Unit, onLongPress: () -> Unit) {
    Text(
        text = text.ifEmpty { "…" },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 16.sp,
        lineHeight = 26.sp
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SideBubble(
    m: MessageEntity,
    open: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    speaker: Speaker?,
    selecting: Boolean,
    myName: String,
    onAvatarTap: () -> Unit
) {
    val isUser = m.role == "user"
    val colors = MaterialTheme.colorScheme
    val stickerImage = m.type == MessageType.STICKER && m.extra.isNotBlank()
    val realPhoto = (m.type == MessageType.IMAGE && isUser || m.type == MessageType.NAI_IMAGE) &&
        m.extra.startsWith("/")
    val describedPhoto = (m.type == MessageType.IMAGE || m.type == MessageType.NAI_IMAGE) && !realPhoto
    val pictureOnly = stickerImage || realPhoto || describedPhoto
    val showSpeaker = speaker != null && !isUser
    val link = remember(m.extra, m.type) {
        if (m.type == MessageType.TEXT) ShareLinkCodec.decode(m.extra) else null
    }
    val location = remember(m.content, m.type) {
        if (m.type == MessageType.TEXT) LocationCodec.decode(m.content) else null
    }
    val webCard = link != null || location != null
    val gift = link != null && isGiftCard(link)
    var reading by remember { mutableStateOf(false) }
    var describing by remember { mutableStateOf(false) }
    var patName by remember { mutableStateOf<String?>(null) }
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val look = LocalChatLook.current
    val theme = chatTheme(look.theme)
    val size = look.fontSize
    val template = LocalPageTemplate.current
    val side = if (isUser) template.mine else template.other
    val styled = side.bubble
    val avatarFirst = if (isUser) !side.avatarOuter else side.avatarOuter
    val templateFill = styled.fill?.current()
    val templateText = styled.text?.current()
    val cardStyle = when {
        link != null -> template.card(CardKind.LINK)
        location != null -> template.card(CardKind.LOCATION)
        else -> null
    }
    val cardText = cardStyle?.text?.current()
    val web = webCardColors()
    val borderColor = (cardStyle?.borderColor ?: styled.borderColor)?.current()
    val borderWidth = cardStyle?.borderWidth ?: styled.borderWidth ?: if (webCard) 1 else 0
    val radius = cardStyle?.radius ?: styled.radius
    // 没改过圆角时用网页版的形状：靠头像的那个上角小一点。
    val corner = when {
        radius != null -> RoundedCornerShape(radius.dp)
        location != null || gift -> RoundedCornerShape(12.dp)
        link != null -> RoundedCornerShape(10.dp)
        isUser -> RoundedCornerShape(topStart = 8.dp, topEnd = 2.dp, bottomEnd = 8.dp, bottomStart = 8.dp)
        else -> RoundedCornerShape(topStart = 2.dp, topEnd = 8.dp, bottomEnd = 8.dp, bottomStart = 8.dp)
    }
    val background = when {
        pictureOnly -> Color.Transparent
        webCard -> cardStyle?.fill?.current() ?: web.card
        isUser -> templateFill ?: theme?.mine ?: Color.White.copy(alpha = 0.75f)
        else -> templateFill ?: theme?.other ?: Color.White.copy(alpha = 0.7f)
    }
    val webText = Color(0xFF585858)
    val textColor = when {
        webCard -> web.title
        isUser -> templateText ?: theme?.mineText ?: webText
        m.status == MessageStatus.ERROR -> colors.error
        else -> templateText ?: theme?.otherText ?: webText
    }
    val quote = remember(m.extra, m.type) {
        if (m.type == MessageType.TEXT) QuoteCodec.decode(m.extra) else null
    }
    val time = remember(m.createdAt) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(m.createdAt)) }
    val avatar: @Composable () -> Unit = {
        if (isUser) {
            BubbleAvatar(m, speaker, myName)
        } else {
            BubbleAvatar(
                m, speaker, myName,
                Modifier.clickable(enabled = !selecting) {
                    if (showSpeaker) {
                        onAvatarTap()
                    } else {
                        scope.launch { patName = app.db.characterDao().get(m.characterId)?.name }
                    }
                }
            )
        }
    }
    val timeLabel: @Composable () -> Unit = {
        Text(time, fontSize = 11.sp, color = Color(0xFF999999), maxLines = 1, modifier = Modifier.padding(bottom = 5.dp))
    }
    val padH = if (pictureOnly || location != null || gift) 0.dp else 12.dp
    val padV = when {
        pictureOnly || location != null || gift -> 0.dp
        link != null -> 12.dp
        else -> 8.dp
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (side.showAvatar && avatarFirst) {
            avatar()
            Spacer(Modifier.width(12.dp))
        }
        Column(horizontalAlignment = if (isUser) Alignment.End else Alignment.Start) {
            if (speaker != null && showSpeaker) {
                Row(
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = speaker.name,
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 120.dp)
                    )
                    speaker.tags.forEach { RoleTag(it) }
                }
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isUser) timeLabel()
                Box(
                    modifier = Modifier
                        .widthIn(max = 230.dp)
                        .clip(corner)
                        .background(background)
                        .then(
                            if (pictureOnly || borderWidth == 0) {
                                Modifier
                            } else {
                                Modifier.border(
                                    borderWidth.dp,
                                    borderColor ?: if (webCard) web.line else colors.outlineVariant,
                                    corner
                                )
                            }
                        )
                        .combinedClickable(
                            onClick = {
                                when {
                                    selecting -> onTap()
                                    link != null -> reading = true
                                    describedPhoto -> describing = true
                                    else -> onTap()
                                }
                            },
                            onLongClick = onLongPress
                        )
                        .padding(horizontal = padH, vertical = padV)
                ) {
                    when (m.type) {
                        MessageType.VOICE -> {
                            VoiceBar(m.content, open, textColor, isUser)
                            VoicePlayback(m)
                        }
                        MessageType.IMAGE, MessageType.NAI_IMAGE -> if (realPhoto) {
                            StickerImage(m.extra, 200.dp, Modifier.clip(RoundedCornerShape(10.dp)))
                        } else {
                            AsyncImage(
                                model = DESCRIBED_PHOTO,
                                contentDescription = "照片",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier.width(180.dp).clip(RoundedCornerShape(12.dp))
                            )
                        }
                        MessageType.STICKER -> if (stickerImage) {
                            StickerImage(m.extra, 120.dp, Modifier.clip(RoundedCornerShape(12.dp)))
                        } else {
                            Text(
                                text = "[表情] ${m.content}",
                                color = textColor,
                                fontSize = size.sp
                            )
                        }
                        else -> if (link != null) {
                            ShareLinkBody(link, cardText)
                        } else if (location != null) {
                            LocationBody(location, isUser, myName, cardText)
                        } else {
                            Column {
                                if (quote != null) QuoteBlock(quote)
                                Text(
                                    text = m.content.ifEmpty { "…" },
                                    color = textColor,
                                    fontSize = size.sp,
                                    lineHeight = (size * 1.5f).sp
                                )
                            }
                        }
                    }
                }
                if (!isUser) timeLabel()
            }
        }
        if (side.showAvatar && !avatarFirst) {
            Spacer(Modifier.width(12.dp))
            avatar()
        }
    }
    if (reading && link != null) ShareLinkReader(link) { reading = false }
    if (describing) {
        AppleDialog(
            title = "照片描述",
            message = m.content,
            onDismiss = { describing = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { describing = false })
        )
    }
    patName?.let { name ->
        PatDialog(
            name = name,
            onConfirm = { suffix ->
                patName = null
                scope.launch { app.repository.addUserPat(m.characterId, name, suffix) }
            },
            onDismiss = { patName = null }
        )
    }
}

/** 气泡里的引用块：网页版样式，左边一条竖线。 */
@Composable
private fun QuoteBlock(q: Quote) {
    val dark = webDark()
    val accent = if (dark) Color(0xFFA0CFF1) else MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.04f))
            .drawBehind { drawRect(accent, size = Size(2.dp.toPx(), size.height)) }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(text = "回复 ${q.sender}:", color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(text = q.content, color = Color(0xFF8A8A8A), fontSize = 14.sp)
    }
}
