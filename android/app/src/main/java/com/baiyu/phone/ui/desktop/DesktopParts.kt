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

/** 能被拖动的一块：平时不动，编辑状态下手指拖着走，松手记下位置。 */
@Composable
fun Movable(key: String, c: DesktopCtx, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val density = LocalDensity.current.density
    val saved = c.ds.offsets[key] ?: (0f to 0f)
    var dx by remember(saved) { mutableFloatStateOf(saved.first) }
    var dy by remember(saved) { mutableFloatStateOf(saved.second) }
    var m = modifier.offset { IntOffset((dx * density).roundToInt(), (dy * density).roundToInt()) }
    if (c.editing) {
        m = m
            .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
            .pointerInput(key) {
                detectDragGestures(onDragEnd = { c.onMoved(key, dx, dy) }) { change, drag ->
                    change.consume()
                    dx += drag.x / density
                    dy += drag.y / density
                }
            }
    }
    Box(m) { content() }
}

private fun labelStyle(c: DesktopCtx, size: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    color = c.label,
    fontSize = size.sp,
    fontWeight = weight,
    shadow = if (c.shadow) Shadow(Color.Black.copy(alpha = 0.45f), blurRadius = 3f) else null
)

/** 可以点一下改字的文字。 */
@Composable
fun DesktopText(
    key: String,
    default: String,
    c: DesktopCtx,
    modifier: Modifier = Modifier,
    size: Int = 13,
    weight: FontWeight = FontWeight.Normal,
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

/** 可以点一下换图的图片，没有图时显示一个“＋”。 */
@Composable
fun DesktopImage(key: String, c: DesktopCtx, shape: Shape, modifier: Modifier) {
    val path = c.ds.images[key].orEmpty()
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
            .clickable(enabled = !c.editing) { c.onImage(key) },
        contentAlignment = Alignment.Center
    ) {
        if (path.isNotBlank()) {
            AsyncImage(
                model = File(path),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        } else {
            Text("＋", fontSize = 22.sp, color = Color(0xFF8E8E93))
        }
    }
}

/** 应用图标：圆角方块 + 名字。自己换过图就显示图，没换就显示默认的彩色图标。 */
@Composable
fun AppIcon(
    id: String,
    label: String,
    glyph: String,
    tint: Color,
    c: DesktopCtx,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val path = c.ds.images["icon-$id"].orEmpty()
    Column(
        modifier = modifier
            .width(72.dp)
            .clickable(enabled = !c.editing, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.85f), tint))),
            contentAlignment = Alignment.Center
        ) {
            if (path.isNotBlank()) {
                AsyncImage(
                    model = File(path),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                Text(glyph, fontSize = 28.sp)
            }
        }
        Text(
            text = c.ds.texts["name-$id"]?.takeIf { it.isNotBlank() } ?: label,
            style = labelStyle(c, 11),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

private val Glass: Color
    @Composable get() = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
private val GlassText: Color
    @Composable get() = MaterialTheme.colorScheme.onSurface
private val GlassSub: Color
    @Composable get() = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)

/** 个人资料卡：横幅、头像、昵称、账号、签名、地点。 */
@Composable
fun ProfileCard(c: DesktopCtx) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Glass)
    ) {
        Box(Modifier.fillMaxWidth().height(120.dp)) {
            DesktopImage("profile.banner", c, RoundedCornerShape(0.dp), Modifier.matchParentSize())
        }
        Row(Modifier.padding(horizontal = 14.dp)) {
            Box(Modifier.offset(y = (-26).dp).size(64.dp), contentAlignment = Alignment.Center) {
                DesktopImage(
                    "profile.avatar", c, CircleShape,
                    Modifier.fillMaxSize().border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                )
                FrameOverlay(c.profileFrame, 64.dp)
            }
            Column(Modifier.padding(start = 12.dp, top = 6.dp)) {
                DesktopText("profile.name", "你的昵称", c, size = 17, weight = FontWeight.SemiBold, color = GlassText, maxLines = 1)
                DesktopText("profile.id", "@your_id", c, size = 12, color = GlassSub, maxLines = 1)
            }
        }
        Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp).offset(y = (-12).dp)) {
            DesktopText("profile.bio", "点击这里编辑你的个性签名", c, size = 13, color = GlassText)
            DesktopText("profile.loc", "📍 点击编辑地点", c, size = 12, color = GlassSub, maxLines = 1)
        }
    }
}

/** 一个“气泡 + 圆图 + 小字”的小组件。 */
@Composable
fun CircleWidget(prefix: String, c: DesktopCtx) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(120.dp)) {
        Box(
            Modifier.clip(RoundedCornerShape(14.dp)).background(Glass).padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            DesktopText("$prefix.bubble", "点击编辑文字", c, size = 12, color = GlassText, align = TextAlign.Center)
        }
        DesktopImage("$prefix.image", c, CircleShape, Modifier.padding(vertical = 8.dp).size(84.dp))
        DesktopText("$prefix.sub", "点击编辑文字", c, size = 12, align = TextAlign.Center)
    }
}

/** 第二页左上角：圆图 + 气泡 + 一个扁胶囊 + 一个圆形小气泡。 */
@Composable
fun SecondPageWidget(c: DesktopCtx) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(130.dp)) {
        DesktopImage("p2.image", c, CircleShape, Modifier.size(84.dp))
        Box(
            Modifier.padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(Glass)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            DesktopText("p2.bubble", "点击编辑文字", c, size = 12, color = GlassText, align = TextAlign.Center)
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(Glass).padding(horizontal = 12.dp, vertical = 5.dp)) {
                DesktopText("p2.capsule", "可编辑", c, size = 11, color = GlassText, maxLines = 1)
            }
            Box(Modifier.size(40.dp).clip(CircleShape).background(Glass), contentAlignment = Alignment.Center) {
                DesktopText("p2.circle", "文字", c, size = 11, color = GlassText, maxLines = 1, align = TextAlign.Center)
            }
        }
    }
}

/** 透明音乐组件：封面、转动的唱片、歌名、跳动的音浪。 */
@Composable
fun MusicWidget(c: DesktopCtx) {
    val t = rememberInfiniteTransition(label = "music")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "spin")
    val wave by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "wave")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.4f)).padding(12.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(96.dp)) {
            DesktopImage("music.cover", c, RoundedCornerShape(14.dp), Modifier.align(Alignment.CenterStart).width(170.dp).height(90.dp))
            Box(
                Modifier.align(Alignment.CenterEnd).size(96.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)).padding(10.dp)
            ) {
                DesktopImage("music.record", c, CircleShape, Modifier.matchParentSize().rotate(spin))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            DesktopText("music.title", "点击编辑歌名", c, size = 13, weight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1)
            Row(Modifier.height(18.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(18) { i ->
                    val h = 4f + 14f * abs(sin((wave + i * 0.11f) * 2f * PI.toFloat()))
                    Box(Modifier.width(2.dp).height(h.dp).clip(RoundedCornerShape(1.dp)).background(c.label.copy(alpha = 0.85f)))
                }
            }
        }
    }
}

/** 月份组件：大号月份 + 头像 + 三行可改文字。 */
@Composable
fun NoteWidget(c: DesktopCtx) {
    Column(Modifier.width(150.dp).clip(RoundedCornerShape(18.dp)).background(Glass).padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            DesktopText("note.month", "12", c, size = 34, weight = FontWeight.Bold, color = GlassText, maxLines = 1)
            DesktopImage("note.avatar", c, CircleShape, Modifier.size(40.dp))
        }
        listOf(1, 2, 3).forEach { i ->
            Spacer(Modifier.height(6.dp))
            DesktopText("note.t$i", "可编辑文字", c, size = 12, color = GlassText, maxLines = 1)
            if (i < 3) Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
        }
    }
}

@Composable
fun dockColor(): Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
