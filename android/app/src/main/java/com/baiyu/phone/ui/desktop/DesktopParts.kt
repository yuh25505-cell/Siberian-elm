package com.baiyu.phone.ui.desktop

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.data.settings.DesktopState
import com.baiyu.phone.ui.components.FrameOverlay
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** 桌面上所有零件共用的东西：当前的自定义内容、是不是在编辑拖动、颜色，以及点文字/点图片/拖完以后要做什么。 */
class DesktopCtx(
    val ds: DesktopState,
    val editing: Boolean,
    val label: Color,
    val shadow: Boolean,
    val profileFrame: String,
    val onText: (key: String, current: String) -> Unit,
    val onImage: (key: String) -> Unit,
    val onMoved: (key: String, x: Float, y: Float) -> Unit
)

/** 拖动位置的存放名前缀。换了新布局以后，不带这个前缀的旧位置直接清掉。 */
const val OFFSET_PREFIX = "v2:"

/** 能被拖动的一块：平时不动，编辑状态下会轻轻抖动、套一圈虚线框，手指拖着走，松手记下位置。 */
@Composable
fun Movable(key: String, c: DesktopCtx, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val density = LocalDensity.current.density
    val id = OFFSET_PREFIX + key
    val saved = c.ds.offsets[id] ?: (0f to 0f)
    var dx by remember(saved) { mutableFloatStateOf(saved.first) }
    var dy by remember(saved) { mutableFloatStateOf(saved.second) }
    var m = modifier.offset { IntOffset((dx * density).roundToInt(), (dy * density).roundToInt()) }
    if (c.editing) {
        val jiggle by rememberInfiniteTransition(label = "jiggle").animateFloat(
            -1f, 1f, infiniteRepeatable(tween(250), RepeatMode.Reverse), label = "jiggle"
        )
        m = m
            .pointerInput(key) {
                detectDragGestures(onDragEnd = { c.onMoved(id, dx, dy) }) { change, drag ->
                    change.consume()
                    dx += drag.x / density
                    dy += drag.y / density
                }
            }
            .rotate(jiggle)
            .drawBehind {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.6f),
                    cornerRadius = CornerRadius(14.dp.toPx()),
                    style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
                )
            }
    }
    Box(m) { content() }
}

/** 网页版各个位置默认用的图，没自己换过图时显示。 */
private const val ANIME = "https://i.postimg.cc/qRqpK5kP/anime-avatar.jpg"
private const val BANNER = "https://i.postimg.cc/k495F4W5/profile-banner.jpg"

val DESKTOP_ICON_URLS: Map<String, String> = mapOf(
    "qq" to "https://i.postimg.cc/MTC3Tkw8/IMG-6436.jpg",
    "book" to "https://i.postimg.cc/HWf1JKzn/IMG-6435.jpg",
    "phone" to "https://i.postimg.cc/RVwpwr0r/IMG-8348.jpg",
    "weibo" to "https://i.postimg.cc/PqBY5wBq/weibo-icon.png",
    "forum" to "https://i.postimg.cc/pr0T3WfC/douban-icon.png",
    "love" to "https://i.postimg.cc/d1wZ39xW/lovers-space-icon.png",
    "x" to "https://i.postimg.cc/8P1H0vQ8/x-logo.png",
    "game" to "https://i.postimg.cc/P5gL5z2g/game-controller-icon.png",
    "taobao" to "https://i.postimg.cc/k47tXg1j/taologo.png",
    "date" to "https://i.postimg.cc/W36mYgP5/DAL-icon.jpg",
    "kk" to "https://i.postimg.cc/MGwrL0nf/kitty.png",
    "tutu" to "https://i.postimg.cc/k4fZKVXP/tu-tu.png",
    "api" to "https://i.postimg.cc/MK8rJ8t7/IMG-6438.jpg",
    "studio" to "https://i.postimg.cc/W3sLz11s/clapperboard-icon.png",
    "font" to "https://i.postimg.cc/pXxk1JXk/IMG-6442.jpg",
    "look" to "https://i.postimg.cc/T1j03pQr/IMG-6440.jpg"
)

/** 现在是不是深色（跟着软件的日间/夜间/跟随系统走）。 */
@Composable
fun isDarkDesktop(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

private fun textShadow(c: DesktopCtx): Shadow? =
    if (c.shadow) Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 2f), 8f) else null

private fun labelStyle(c: DesktopCtx, size: Int, weight: FontWeight = FontWeight.Medium) = TextStyle(
    color = c.label,
    fontSize = size.sp,
    fontWeight = weight,
    shadow = textShadow(c)
)

/** 可以点一下改字的文字。给了 color 就用这个颜色、不带阴影。 */
@Composable
fun DesktopText(
    key: String,
    default: String,
    c: DesktopCtx,
    modifier: Modifier = Modifier,
    size: Int = 13,
    weight: FontWeight = FontWeight.Medium,
    color: Color? = null,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = 2
) {
    val text = c.ds.texts[key] ?: default
    val base = labelStyle(c, size, weight)
    Text(
        text = text,
        style = if (color != null) base.copy(color = color, shadow = null) else base,
        textAlign = align,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.clickable(enabled = !c.editing) { c.onText(key, text) }
    )
}

/** 可以点一下换图的图片，没换过就显示网页版的默认图。 */
@Composable
fun DesktopImage(key: String, c: DesktopCtx, shape: Shape, default: String, modifier: Modifier) {
    val path = c.ds.images[key].orEmpty()
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .clickable(enabled = !c.editing) { c.onImage(key) }
    ) {
        AsyncImage(
            model = if (path.isNotBlank()) File(path) else default,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
    }
}

/** 应用图标：55 的圆角方块 + 名字。自己换过图就显示换的图，没换就显示网页版的默认图标。 */
@Composable
fun AppIcon(
    id: String,
    label: String,
    c: DesktopCtx,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val path = c.ds.images["icon-$id"].orEmpty()
    Column(
        modifier = modifier
            .widthIn(min = 55.dp)
            .clickable(enabled = !c.editing, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier
                .size(55.dp)
                .shadow(4.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFFF0F2F5))
        ) {
            AsyncImage(
                model = if (path.isNotBlank()) File(path) else DESKTOP_ICON_URLS[id],
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
        Text(
            text = c.ds.texts["name-$id"]?.takeIf { it.isNotBlank() } ?: label,
            style = labelStyle(c, 13),
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

/** 个人资料卡：横幅、居中头像、渐变信息区（昵称、账号、签名、地点）。 */
@Composable
fun ProfileCard(c: DesktopCtx) {
    val dark = isDarkDesktop()
    val cardColor = if (dark) Color(0xFF1C1C1E) else Color.White
    val main = if (dark) Color(0xFFF9FAFB) else Color(0xFF1C1C1E)
    val bio = if (dark) Color(0xFFF9FAFB) else Color(0xFF333333)
    val sub = if (dark) Color(0xFF9CA3AF) else Color(0xFF8A8A8A)
    Box(Modifier.widthIn(max = 380.dp).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        DesktopImage(
            "profile.banner", c, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), BANNER,
            Modifier.fillMaxWidth().height(150.dp)
        )
        Column(
            Modifier
                .padding(top = 126.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(0.2f to cardColor.copy(alpha = 0.85f), 1f to cardColor.copy(alpha = 0f)))
                .padding(start = 15.dp, end = 15.dp, top = 54.dp, bottom = 15.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DesktopText("profile.name", "你的昵称", c, size = 18, weight = FontWeight.SemiBold, color = main, maxLines = 1)
            DesktopText("profile.id", "@your_id", c, Modifier.padding(top = 2.dp), size = 13, weight = FontWeight.Normal, color = sub, maxLines = 1)
            DesktopText("profile.bio", "点击这里编辑你的个性签名", c, Modifier.padding(top = 10.dp), size = 14, weight = FontWeight.Normal, color = bio, align = TextAlign.Center)
            Box(
                Modifier
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (dark) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.05f))
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                DesktopText("profile.loc", "📍 点击编辑地点", c, size = 12, weight = FontWeight.Normal, color = sub, maxLines = 1)
            }
        }
        Box(Modifier.padding(top = 80.dp).size(80.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.matchParentSize().shadow(6.dp, CircleShape).background(Color.White).padding(4.dp)) {
                DesktopImage("profile.avatar", c, CircleShape, ANIME, Modifier.fillMaxSize())
            }
            FrameOverlay(c.profileFrame, 80.dp)
        }
    }
}

@Composable
private fun bubbleColor(): Color =
    if (isDarkDesktop()) Color(0xFF374151).copy(alpha = 0.9f) else Color.White.copy(alpha = 0.9f)

/** 一个“带小尖角的气泡 + 圆图 + 小字”的小组件。 */
@Composable
fun CircleWidget(prefix: String, default: String, c: DesktopCtx, modifier: Modifier = Modifier) {
    val bubble = bubbleColor()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .drawBehind {
                    val w = 6.dp.toPx()
                    val tail = androidx.compose.ui.graphics.Path().apply {
                        moveTo(size.width / 2 - w, size.height)
                        lineTo(size.width / 2 + w, size.height)
                        lineTo(size.width / 2, size.height + w)
                        close()
                    }
                    drawPath(tail, bubble)
                }
                .clip(RoundedCornerShape(20.dp))
                .background(bubble)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            DesktopText("$prefix.bubble", "点击编辑文字", c, align = TextAlign.Center, maxLines = 3)
        }
        Box(
            Modifier
                .padding(vertical = 8.dp)
                .size(65.dp)
                .border(2.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                .padding(3.dp)
        ) {
            DesktopImage("$prefix.image", c, CircleShape, default, Modifier.fillMaxSize())
        }
        DesktopText("$prefix.sub", "点击编辑文字", c, align = TextAlign.Center, maxLines = 3)
    }
}

/** 第二页左上角：圆图压着长气泡，下面一个扁胶囊和一个圆形小气泡。 */
@Composable
fun SecondPageWidget(c: DesktopCtx) {
    val pill = if (isDarkDesktop()) Color(0xFF374151).copy(alpha = 0.6f) else Color.White.copy(alpha = 0.4f)
    Box(Modifier.width(150.dp), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.padding(top = 55.dp).fillMaxWidth()) {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(pill)
                    .padding(horizontal = 15.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                DesktopText("p2.bubble", "点击编辑文字", c, align = TextAlign.Center)
            }
            Row(
                Modifier.padding(top = 8.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.weight(1f).height(35.dp).clip(RoundedCornerShape(20.dp)).background(pill).padding(horizontal = 15.dp),
                    contentAlignment = Alignment.Center
                ) {
                    DesktopText("p2.capsule", "可编辑", c, maxLines = 1)
                }
                Box(Modifier.size(35.dp).clip(CircleShape).background(pill), contentAlignment = Alignment.Center) {
                    DesktopText("p2.circle", "文字", c, size = 12, maxLines = 1, align = TextAlign.Center)
                }
            }
        }
        Box(Modifier.size(65.dp).border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape).padding(2.dp)) {
            DesktopImage("p2.image", c, CircleShape, ANIME, Modifier.fillMaxSize())
        }
    }
}

/** 透明音乐组件：长方形封面、右侧叠着转动的水晶唱片、歌名、跳动的音浪。 */
@Composable
fun MusicWidget(c: DesktopCtx) {
    val t = rememberInfiniteTransition(label = "music")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(10000, easing = LinearEasing)), label = "spin")
    val wave by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart), label = "wave")
    Column(Modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().height(140.dp)) {
            val full = maxWidth
            DesktopImage(
                "music.cover", c, RoundedCornerShape(20.dp), BANNER,
                Modifier.width(full * 0.65f).height(140.dp)
            )
            Box(
                Modifier.align(Alignment.CenterEnd).offset(x = -(full * 0.045f)).width(full * 0.45f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(130.dp)
                        .rotate(spin)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.15f))
                        .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    DesktopImage(
                        "music.record", c, CircleShape, ANIME,
                        Modifier.size(78.dp).border(3.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                    )
                    Box(
                        Modifier.matchParentSize().background(
                            Brush.linearGradient(
                                0f to Color.White.copy(alpha = 0.4f),
                                0.4f to Color.Transparent,
                                0.6f to Color.Transparent,
                                1f to Color.White.copy(alpha = 0.1f)
                            )
                        )
                    )
                }
            }
        }
        DesktopText("music.title", "点击编辑歌名", c, Modifier.padding(start = 10.dp, top = 5.dp, bottom = 4.dp).fillMaxWidth(), size = 14, maxLines = 1)
        Row(
            Modifier.padding(horizontal = 10.dp).height(16.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeat(22) { i ->
                val h = 4f + 12f * abs(sin((wave + i * 0.13f) * PI.toFloat()))
                Box(Modifier.width(4.dp).height(h.dp).clip(RoundedCornerShape(4.dp)).background(c.label.copy(alpha = 0.9f)))
            }
        }
    }
}

/** 右下角的月份组件：小月份 + 小头像 + 三行右对齐的字，虚线分隔，没有底板。 */
@Composable
fun NoteWidget(c: DesktopCtx, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.padding(bottom = 5.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            DesktopText("note.month", "12", c, size = 25, weight = FontWeight.Light, maxLines = 1)
            Spacer(Modifier.weight(1f, fill = false).width(70.dp))
            DesktopImage("note.avatar", c, CircleShape, ANIME, Modifier.size(28.dp))
        }
        listOf(1, 2, 3).forEach { i ->
            DesktopText("note.t$i", "可编辑文字", c, Modifier.fillMaxWidth(), weight = FontWeight.Normal, align = TextAlign.End, maxLines = 1)
            if (i < 3) {
                Box(
                    Modifier.fillMaxWidth(0.6f).height(1.dp).drawBehind {
                        drawLine(
                            Color.White.copy(alpha = 0.3f), Offset(0f, 0f), Offset(size.width, 0f), size.height,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun dockColor(): Color =
    if (isDarkDesktop()) Color(0xFF374151).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.15f)
