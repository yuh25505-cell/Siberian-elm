package com.baiyu.phone.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.music.LyricsBar
import com.baiyu.phone.data.music.MusicStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialogFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** 悬浮歌词条本次运行里的临时状态。 */
private object BarState {
    var dismissed by mutableStateOf(false)
    var position by mutableStateOf<Offset?>(null)
}

private fun parseColor(hex: String): Color? =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()

/** 播放页里的“悬浮/隐藏”开关。进过播放页后，之前手动关掉的歌词条会重新出现。 */
@Composable
internal fun LyricsFloatSwitch() {
    val context = LocalContext.current
    val store = remember { MusicStore.get(context) }
    val state by store.value.collectAsState()
    LaunchedEffect(Unit) { BarState.dismissed = false }
    val on = state.bar.show
    Text(
        if (on) "悬浮" else "隐藏",
        color = MaterialTheme.colorScheme.primary,
        fontSize = 17.sp,
        modifier = Modifier.alpha(if (on) 1f else 0.5f)
            .clickable { store.setBar(state.bar.copy(show = !on)) }
            .padding(vertical = 8.dp),
    )
}

/** 盖在整个应用上面的悬浮歌词条：可拖动，点一下出现设置和关闭按钮。 */
@Composable
internal fun FloatingLyrics() {
    val context = LocalContext.current
    val store = remember { MusicStore.get(context) }
    val state by store.value.collectAsState()
    val config = state.bar
    if (ListenSession.chatId == null || !config.show || BarState.dismissed) return

    val track = state.tracks.firstOrNull { it.id == ListenSession.currentId }
    var line by remember { mutableStateOf("♪") }
    var tools by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }

    LaunchedEffect(track?.id) {
        line = "♪"
        if (track == null) return@LaunchedEffect
        val lines = if (track.local) emptyList() else withContext(Dispatchers.IO) { load(track) }
        if (lines.isEmpty()) {
            line = "♪ 暂无歌词 ♪"
            return@LaunchedEffect
        }
        while (true) {
            val now = ListenSession.position()
            val time = lines.lastOrNull { it.first <= now }?.first
            line = if (time == null) "♪ ♪ ♪" else lines.first { it.first == time }.second
            delay(300)
        }
    }
    LaunchedEffect(tools) {
        if (tools) {
            delay(3000)
            tools = false
        }
    }

    // 没选颜色时跟着日间/夜间走；背景较深时用白字
    val color = parseColor(config.color)
        ?: if (config.bgOpacity >= 40) Color.White else MaterialTheme.colorScheme.onBackground
    val shadow = if (color.luminance() > 0.5f) Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 2f), 6f) else null

    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        var size by remember { mutableStateOf(IntSize.Zero) }
        val top = with(LocalDensity.current) { 50.dp.toPx() }
        val limit by rememberUpdatedState(
            Offset(
                (constraints.maxWidth - size.width).coerceAtLeast(0).toFloat(),
                (constraints.maxHeight - size.height).coerceAtLeast(0).toFloat(),
            )
        )
        val home by rememberUpdatedState(Offset(limit.x / 2, top))
        Box(
            Modifier
                .offset {
                    val p = BarState.position ?: home
                    IntOffset(p.x.coerceIn(0f, limit.x).roundToInt(), p.y.coerceIn(0f, limit.y).roundToInt())
                }
                .width(minOf(maxWidth * 0.9f, 320.dp))
                .onSizeChanged { size = it }
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        val p = (BarState.position ?: home) + drag
                        BarState.position = Offset(p.x.coerceIn(0f, limit.x), p.y.coerceIn(0f, limit.y))
                    }
                }
                .pointerInput(Unit) { detectTapGestures { tools = true } },
        ) {
            Text(
                line,
                color = color,
                fontSize = config.fontSize.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                style = LocalTextStyle.current.copy(shadow = shadow),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = config.bgOpacity / 100f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
            if (tools) {
                Row(Modifier.align(Alignment.TopEnd), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BarButton("⚙\uFE0E") { settings = true }
                    BarButton("×") { BarState.dismissed = true }
                }
            }
        }
    }

    if (settings) LyricsSettings(config, store::setBar) { settings = false }
}

@Composable
private fun BarButton(symbol: String, onClick: () -> Unit) {
    Box(
        Modifier.size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f))
            .border(1.dp, Color.White, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = Color.White, fontSize = 13.sp, lineHeight = 13.sp)
    }
}

private val swatches = listOf("", "#FFFFFF", "#000000", "#FF375F", "#FF9F0A", "#30D158", "#0A84FF", "#BF5AF2")

@Composable
private fun LyricsSettings(config: LyricsBar, onChange: (LyricsBar) -> Unit, onClose: () -> Unit) {
    var hex by remember { mutableStateOf(config.color) }
    val colors = MaterialTheme.colorScheme
    AppleDialogFrame(
        onDismiss = onClose,
        actions = listOf(
            AppleAction("恢复默认") {
                hex = ""
                onChange(LyricsBar())
            },
            AppleAction("完成", AppleAction.Style.Bold, onClose),
        ),
    ) {
        Text("悬浮歌词设置", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text("字体大小 ${config.fontSize}", fontSize = 13.sp, modifier = Modifier.padding(top = 14.dp))
        Slider(
            value = config.fontSize.toFloat(),
            onValueChange = { onChange(config.copy(fontSize = it.roundToInt())) },
            valueRange = 12f..24f,
        )
        Text("背景不透明度 ${config.bgOpacity}%", fontSize = 13.sp)
        Slider(
            value = config.bgOpacity.toFloat(),
            onValueChange = { onChange(config.copy(bgOpacity = it.roundToInt())) },
            valueRange = 0f..100f,
        )
        Text("字体颜色", fontSize = 13.sp)
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            swatches.forEach { value ->
                val fill = parseColor(value)?.let { SolidColor(it) }
                    ?: Brush.horizontalGradient(0.5f to Color.White, 0.5f to Color.Black)
                Box(
                    Modifier.size(24.dp).clip(CircleShape).background(fill)
                        .border(
                            if (config.color == value) 3.dp else 1.dp,
                            if (config.color == value) colors.primary else colors.outlineVariant,
                            CircleShape,
                        )
                        .clickable {
                            hex = value
                            onChange(config.copy(color = value))
                        },
                )
            }
        }
        BasicTextField(
            value = hex,
            onValueChange = {
                hex = it.trim().take(7)
                if (hex.length == 7 && parseColor(hex) != null) onChange(config.copy(color = hex.uppercase()))
            },
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(color = colors.onSurface, fontSize = 15.sp, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(colors.background).padding(vertical = 8.dp),
        )
    }
}
