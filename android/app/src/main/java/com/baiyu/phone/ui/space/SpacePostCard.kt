package com.baiyu.phone.ui.space

import com.baiyu.phone.ui.chat.current
import com.baiyu.phone.ui.chat.corner
import com.baiyu.phone.ui.chat.borderModifier
import com.baiyu.phone.ui.chat.CardText
import com.baiyu.phone.domain.template.CardStyle
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.favorite.FavoriteStore
import com.baiyu.phone.data.space.ME
import com.baiyu.phone.data.space.PostType
import com.baiyu.phone.data.space.SpaceComment
import com.baiyu.phone.data.space.SpacePost
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.StrokeIcon
import com.baiyu.phone.ui.components.isNightLook
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// 网页版“文字图”的封面图
private const val TEXT_IMAGE_COVER = "https://i.postimg.cc/KYr2qRCK/1.jpg"
private const val FAVORITE_SOURCE = "来自动态"

// 图标路径照抄网页版（24×24）
private val HEART_ICON = listOf(
    "M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"
)
private val STAR_ICON = listOf(
    "M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z"
)
private val PEOPLE_ICON = listOf(
    "M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2",
    "M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z",
    "M23 21v-2a4 4 0 0 0-3-3.87",
    "M16 3.13a4 4 0 0 1 0 7.75"
)

/** 网页版动态时间写法：刚刚 / 几分钟前 / 几小时前 / 月-日 时:分。 */
private fun postTime(at: Long): String {
    val minutes = (System.currentTimeMillis() - at) / 60000
    if (minutes < 1) return "刚刚"
    if (minutes < 60) return "${minutes}分钟前"
    if (minutes < 24 * 60) return "${minutes / 60}小时前"
    val sameYear = Calendar.getInstance().get(Calendar.YEAR) ==
        Calendar.getInstance().apply { timeInMillis = at }.get(Calendar.YEAR)
    return SimpleDateFormat(if (sameYear) "MM-dd HH:mm" else "yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(at))
}

@Composable
private fun FeedbackIcon(paths: List<String>, color: Color, filled: Boolean, onClick: () -> Unit) {
    Box(Modifier.clip(CircleShape).clickable(onClick = onClick).padding(3.dp)) {
        StrokeIcon(paths, 22.dp, color, fillColor = if (filled) color else null)
    }
}

/** 一条动态：头像名字、内容、爱心收藏召唤、点赞、评论、评论框；左滑删除。 */
@Composable
fun SpacePostCard(
    post: SpacePost,
    name: String,
    avatar: String,
    myAvatar: String,
    me: String,
    aiNames: Set<String>,
    busy: Boolean,
    opened: Boolean,
    onOpenedChange: (Boolean) -> Unit,
    onReact: () -> Unit,
    onEdit: () -> Unit,
    onSummon: () -> Unit,
    look: CardStyle = CardStyle()
) {
    val context = LocalContext.current
    val store = SpaceStore.get(context)
    val favorites = FavoriteStore.get(context)
    val favoriteItems by favorites.items.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val night = isNightLook()
    val clipboard = LocalClipboardManager.current
    var menu by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var hidden by remember { mutableStateOf(false) }
    var replyTo by rememberSaveable { mutableStateOf("") }
    var draft by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val liked = ME in post.likes
    val keepText = listOf(post.text, if (post.type == PostType.TEXT_IMAGE) post.desc else "")
        .filter { it.isNotBlank() }.joinToString("\n").ifBlank { "[图片]" }
    val saved = favoriteItems.filter { it.source == FAVORITE_SOURCE && it.author == name && it.text == keepText }

    val actionPx = with(LocalDensity.current) { 90.dp.toPx() }
    var dragging by remember { mutableStateOf(false) }
    var dragX by remember { mutableFloatStateOf(0f) }
    val settled by animateFloatAsState(if (opened) -actionPx else 0f, tween(300), label = "swipe")
    val shown = if (dragging) dragX else settled

    val shape = look.corner(12)

    CardText(look.text?.current()) {
        Box(Modifier.fillMaxWidth().padding(start = 15.dp, end = 15.dp, bottom = 20.dp).clip(shape)) {
            if (shown < 0f) {
                Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.End) {
                    Box(
                        Modifier.width(90.dp).fillMaxHeight().background(Color(0xFFFF3B30))
                            .clickable { onOpenedChange(false); deleting = true },
                        contentAlignment = Alignment.Center
                    ) { Text("删除", color = Color.White, fontWeight = FontWeight.Medium) }
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(shown.roundToInt(), 0) }
                    .clip(shape)
                    .background(look.fill?.current() ?: colors.surface)
                    .then(look.borderModifier(shape))
                    .draggable(
                        state = rememberDraggableState { d -> dragX = (dragX + d).coerceIn(-actionPx, 0f) },
                        orientation = Orientation.Horizontal,
                        onDragStarted = { dragX = settled; dragging = true },
                        onDragStopped = {
                            dragging = false
                            onOpenedChange(dragX < -actionPx / 2)
                        }
                    )
                    .padding(15.dp)
            ) {
                Row(Modifier.padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (avatar.startsWith("http")) {
                        AsyncImage(avatar, null, Modifier.size(40.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    } else {
                        Avatar(avatar, name, 40.dp)
                    }
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(postTime(post.at), fontSize = 12.sp, color = colors.onSurfaceVariant)
                    }
                    Text(
                        "…",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.clip(CircleShape).clickable { menu = true }.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                if (post.text.isNotBlank()) Text(post.text, fontSize = 14.sp, lineHeight = 22.sp)
                if (post.type == PostType.IMAGE && post.image.isNotBlank()) {
                    val top = if (post.text.isNotBlank()) 10.dp else 0.dp
                    if (post.more.isEmpty()) {
                        AsyncImage(
                            imageModel(post.image), null,
                            Modifier.padding(top = top).fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Row(Modifier.padding(top = top), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            (listOf(post.image) + post.more).forEach {
                                AsyncImage(
                                    imageModel(it), null,
                                    Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }
                if (post.type == PostType.TEXT_IMAGE) {
                    AsyncImage(
                        TEXT_IMAGE_COVER, null,
                        Modifier
                            .padding(top = if (post.text.isNotBlank()) 10.dp else 0.dp)
                            .fillMaxWidth().aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceVariant)
                            .clickable { hidden = true },
                        contentScale = ContentScale.Crop
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FeedbackIcon(HEART_ICON, if (liked) Color(0xFFFF5252) else colors.onSurfaceVariant, liked) {
                        store.updatePost(post.id) { it.copy(likes = if (liked) it.likes - ME else it.likes + ME) }
                    }
                    FeedbackIcon(
                        STAR_ICON,
                        if (saved.isNotEmpty()) Color(0xFFFFC107) else colors.onSurfaceVariant,
                        saved.isNotEmpty()
                    ) {
                        if (saved.isNotEmpty()) {
                            favorites.remove(saved.map { it.id }.toSet())
                            notice = "已取消收藏"
                        } else {
                            favorites.add(FAVORITE_SOURCE, name, keepText)
                            notice = "收藏成功！"
                        }
                    }
                    FeedbackIcon(PEOPLE_ICON, colors.onSurfaceVariant, false) {
                        if (!busy && post.commentsOn) onSummon()
                    }
                }
                if (post.likes.isNotEmpty()) {
                    val line = if (night) colors.outlineVariant else Color(0xFFE9EEF3)
                    HorizontalDivider(Modifier.padding(top = 5.dp), color = line)
                    Row(
                        Modifier.fillMaxWidth()
                            .background(if (night) colors.surfaceVariant else Color(0xFFF0F5FA))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StrokeIcon(HEART_ICON, 16.dp, colors.primary, fillColor = colors.primary)
                        Text(
                            post.likes.joinToString("、") { if (it == ME) me else it } + " 觉得很赞",
                            fontSize = 13.sp,
                            color = colors.primary
                        )
                    }
                    HorizontalDivider(color = line)
                }
                // 关掉评论的动态：只显示自己和 AI 角色的评论
                val comments = if (post.commentsOn) post.comments
                else post.comments.filter { it.name == me || it.name in aiNames }
                if (comments.isNotEmpty()) {
                    Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        comments.forEach { c ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    if (c.name != me) {
                                        replyTo = c.name
                                        focus.requestFocus()
                                    }
                                },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(Modifier.weight(1f)) {
                                    Text(
                                        c.name + if (c.replyTo.isBlank()) "" else " 回复 ${c.replyTo}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.primary
                                    )
                                    Text("：${c.text}", fontSize = 13.sp, modifier = Modifier.weight(1f, fill = false))
                                }
                                Text(
                                    "×",
                                    fontSize = 16.sp,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.clip(CircleShape).clickable {
                                        store.updatePost(post.id) { p -> p.copy(comments = p.comments.filter { it.id != c.id }) }
                                    }.padding(horizontal = 7.dp)
                                )
                            }
                        }
                    }
                }
                // 输入 @ 时弹出可提及的名字
                val at = Regex("@([^@\\s]*)$").find(draft)
                if (at != null) {
                    val names = (listOf(name) + post.comments.map { it.name })
                        .distinct()
                        .filter { it != me && it.contains(at.groupValues[1], ignoreCase = true) }
                    if (names.isNotEmpty()) {
                        Column(
                            Modifier.padding(start = 36.dp).fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surfaceVariant)
                        ) {
                            names.take(4).forEach { n ->
                                Text(
                                    n,
                                    fontSize = 14.sp,
                                    modifier = Modifier.fillMaxWidth()
                                        .clickable { draft = draft.substring(0, at.range.first) + "@$n " }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(top = 7.dp), color = colors.outlineVariant)
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (myAvatar.startsWith("http")) {
                        AsyncImage(myAvatar, null, Modifier.size(28.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    } else {
                        Avatar(myAvatar, me, 28.dp)
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontSize = 13.sp, color = colors.onSurface),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.weight(1f).focusRequester(focus),
                        decorationBox = { field ->
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (night) colors.surfaceVariant else Color(0xFFF0F2F5))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                if (draft.isEmpty()) {
                                    Text(
                                        if (replyTo.isBlank()) "友善的评论是交流的起点" else "回复 $replyTo:",
                                        fontSize = 13.sp,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                field()
                            }
                        }
                    )
                    Text(
                        "发送",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.primary)
                            .clickable {
                                val text = draft.trim()
                                if (text.isNotEmpty()) {
                                    val target = replyTo
                                    store.updatePost(post.id) {
                                        it.copy(comments = it.comments + SpaceComment(newId(), me, text, target))
                                    }
                                    draft = ""
                                    replyTo = ""
                                }
                            }
                            .padding(horizontal = 15.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    if (hidden) {
        AppleDialog(
            title = "图片内容",
            message = post.desc,
            onDismiss = { hidden = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { hidden = false })
        )
    }

    notice?.let {
        AppleDialog(
            title = it,
            onDismiss = { notice = null },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null })
        )
    }

    if (menu) {
        AppleDialog(
            title = name,
            onDismiss = { menu = false },
            actions = listOfNotNull(
                if (busy) null else AppleAction("让好友来看看") { menu = false; onReact() },
                AppleAction("编辑动态") { menu = false; onEdit() },
                AppleAction("复制内容") {
                    menu = false
                    clipboard.setText(AnnotatedString(post.text.ifBlank { post.desc }.ifBlank { "（无文字内容）" }))
                    notice = "复制成功"
                },
                AppleAction("取消", AppleAction.Style.Bold) { menu = false }
            )
        )
    }

    if (deleting) {
        AppleDialog(
            title = "删除动态",
            message = "确定要永久删除这条动态吗？",
            onDismiss = { deleting = false },
            actions = listOf(
                AppleAction("取消") { deleting = false },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    deleting = false
                    store.update { s -> s.copy(posts = s.posts.filter { it.id != post.id }) }
                }
            )
        )
    }
}
