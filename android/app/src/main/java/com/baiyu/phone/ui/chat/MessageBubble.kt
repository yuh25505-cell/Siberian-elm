package com.baiyu.phone.ui.chat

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.domain.reply.Quote
import com.baiyu.phone.domain.reply.QuoteCodec
import com.baiyu.phone.domain.template.CardKind
import com.baiyu.phone.ui.components.RoleTag
import com.baiyu.phone.ui.components.RoleTagData
import com.baiyu.phone.ui.components.StickerImage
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
 * 一条消息。平时点一下：语音/图片展开或收起文字，转账卡片触发收款，红包卡片触发领取或看详情，
 * 投票卡片点选项投票、点底部按钮结束或看结果；
 * 对方的语音条点一下会连着后面同一个人的语音条一起展开并念出来，再点一下全部收起；
 * 长按：弹出消息菜单；多选模式下点一下：选中或取消选中。线下模式的叙事显示成整宽卡片。
 * speaker 不为空时（群聊里成员说的话），气泡上面带名字和身份标签。气泡两边都带头像和头像框。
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
    var open by remember { mutableStateOf(false) }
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
    val highlight = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent
    Row(
        modifier = Modifier.fillMaxWidth().background(highlight).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selecting) {
            Text(
                text = if (selected) "●" else "○",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 18.sp,
                modifier = Modifier.padding(start = 4.dp, end = 8.dp)
            )
        }
        Box(Modifier.weight(1f)) {
            when (m.type) {
                MessageType.RECALLED, MessageType.PAT, MessageType.NARRATIVE, MessageType.SYSTEM, MessageType.STATUS ->
                    CenterNotice(m.content, tap, onLongPress)
                MessageType.LOVERS_INVITE -> InviteCard(m, { if (selecting) onTap() else onInviteTap() }, onLongPress)
                MessageType.LOVERS_DISCONNECT -> DisconnectCard(m, { if (selecting) onTap() }, onLongPress)
                MessageType.WAIMAI -> WaimaiRow(m, speaker, myName, selecting, onTap, onLongPress)
                MessageType.OFFLINE -> OfflineCard(m.content, tap, onLongPress)
                MessageType.ELEME -> Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    ElemeCard(m, { if (selecting) onTap() }, onLongPress)
                    Spacer(Modifier.width(8.dp))
                    BubbleAvatar(m, speaker, myName)
                }
                MessageType.KK_ITEM -> Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (m.role == "user") Arrangement.End else Arrangement.Start
                ) {
                    if (m.role != "user") {
                        BubbleAvatar(m, speaker, myName)
                        Spacer(Modifier.width(8.dp))
                    }
                    KkShareCard(m, tap, onLongPress, openable = !selecting)
                    if (m.role == "user") {
                        Spacer(Modifier.width(8.dp))
                        BubbleAvatar(m, speaker, myName)
                    }
                }
                MessageType.TRANSFER -> Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (m.role == "user") Arrangement.End else Arrangement.Start
                ) {
                    if (m.role != "user") {
                        BubbleAvatar(m, speaker, myName)
                        Spacer(Modifier.width(8.dp))
                    }
                    TransferCard(
                        m = m,
                        onTap = { if (selecting) onTap() else onTransferTap() },
                        onLongPress = onLongPress
                    )
                    if (m.role == "user") {
                        Spacer(Modifier.width(8.dp))
                        BubbleAvatar(m, speaker, myName)
                    }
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
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CenterNotice(text: String, onTap: () -> Unit, onLongPress: () -> Unit) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .padding(vertical = 4.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        textAlign = TextAlign.Center
    )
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
    val pictureOnly = stickerImage || realPhoto
    val showSpeaker = speaker != null && !isUser
    val link = remember(m.extra, m.type) {
        if (m.type == MessageType.TEXT) ShareLinkCodec.decode(m.extra) else null
    }
    val location = remember(m.content, m.type) {
        if (m.type == MessageType.TEXT) LocationCodec.decode(m.content) else null
    }
    var reading by remember { mutableStateOf(false) }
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
    val borderColor = (cardStyle?.borderColor ?: styled.borderColor)?.current()
    val borderWidth = cardStyle?.borderWidth ?: styled.borderWidth ?: 0
    val radius = cardStyle?.radius ?: styled.radius
    // 没改过圆角时用网页版的形状：靠头像的那个上角小一点。
    val corner = when {
        radius != null -> RoundedCornerShape(radius.dp)
        link != null || location != null -> RoundedCornerShape(12.dp)
        isUser -> RoundedCornerShape(topStart = 8.dp, topEnd = 2.dp, bottomEnd = 8.dp, bottomStart = 8.dp)
        else -> RoundedCornerShape(topStart = 2.dp, topEnd = 8.dp, bottomEnd = 8.dp, bottomStart = 8.dp)
    }
    val background = when {
        pictureOnly -> Color.Transparent
        link != null || location != null -> cardStyle?.fill?.current() ?: colors.surface
        isUser -> templateFill ?: theme?.mine ?: Color.White.copy(alpha = 0.75f)
        else -> templateFill ?: theme?.other ?: Color.White.copy(alpha = 0.7f)
    }
    val webText = Color(0xFF585858)
    val textColor = when {
        link != null || location != null -> if (isUser) Color.White else colors.onSurface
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
                Modifier.clickable(enabled = !selecting && showSpeaker) { onAvatarTap() }
            )
        }
    }
    val timeLabel: @Composable () -> Unit = {
        Text(time, fontSize = 11.sp, color = Color(0xFF999999), maxLines = 1, modifier = Modifier.padding(bottom = 5.dp))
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
                                Modifier.border(borderWidth.dp, borderColor ?: colors.outlineVariant, corner)
                            }
                        )
                        .combinedClickable(
                            onClick = { if (link != null && !selecting) reading = true else onTap() },
                            onLongClick = onLongPress
                        )
                        .padding(
                            horizontal = if (pictureOnly) 0.dp else 12.dp,
                            vertical = if (pictureOnly) 0.dp else 8.dp
                        )
                ) {
                    when (m.type) {
                        MessageType.VOICE -> {
                            Revealable(
                                title = "▶  ${(m.content.length / 3).coerceIn(1, 60)}″",
                                detail = m.content,
                                open = open,
                                color = textColor
                            )
                            VoicePlayback(m)
                        }
                        MessageType.IMAGE, MessageType.NAI_IMAGE -> if (realPhoto) {
                            StickerImage(m.extra, 200.dp, Modifier.clip(RoundedCornerShape(10.dp)))
                        } else {
                            Revealable(
                                title = "🖼  图片",
                                detail = m.content,
                                open = open,
                                color = textColor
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
                            CardText(cardText) { ShareLinkBody(link) }
                        } else if (location != null) {
                            CardText(cardText) { LocationBody(location, isUser, myName) }
                        } else {
                            Column {
                                if (quote != null) QuoteBlock(quote, textColor)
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
}

@Composable
private fun QuoteBlock(q: Quote, color: Color) {
    Column(
        modifier = Modifier
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(8.dp)
    ) {
        Text(text = "回复 ${q.sender}:", color = color.copy(alpha = 0.7f), fontSize = 12.sp)
        Text(
            text = q.content,
            color = color.copy(alpha = 0.85f),
            fontSize = 13.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 语音、图片：先显示一行，点一下展开文字内容，再点收起。 */
@Composable
private fun Revealable(title: String, detail: String, open: Boolean, color: Color) {
    Column {
        val size = LocalChatLook.current.fontSize
        Text(text = title, color = color, fontSize = size.sp)
        if (open) {
            Text(
                text = detail,
                color = color,
                fontSize = (size - 1).sp,
                lineHeight = (size + 5).sp,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}
