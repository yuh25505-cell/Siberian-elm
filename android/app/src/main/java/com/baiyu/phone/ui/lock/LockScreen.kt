package com.baiyu.phone.ui.lock

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, M月d日", Locale.CHINA)
private val TEXT_SHADOW = Shadow(Color.Black.copy(alpha = 0.4f), Offset(0f, 8f), 20f)

/**
 * 锁屏：盖在整个应用上面，显示大时间和日期，向上轻扫解锁。
 * 设了密码就在轻扫之后弹出输入框；输错会左右抖一下并清空，取消后锁屏滑回原位。
 * 壁纸没设时用紫蓝渐变，和网页版一样。
 */
@Composable
fun LockOverlay(onUnlocked: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val ds by app.desktop.value.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var height by remember { mutableFloatStateOf(1f) }
    var asking by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }

    BackHandler { }

    fun slideAway() {
        scope.launch {
            offset.animateTo(-height, tween(300))
            onUnlocked()
        }
    }

    fun slideBack() {
        scope.launch { offset.animateTo(0f, tween(300)) }
    }

    val hintAlpha = (1f + offset.value / (height * 0.3f)).coerceIn(0f, 1f)
    // 提示文字一呼一吸地上下浮动，一轮 2 秒
    val pulse by rememberInfiniteTransition(label = "hint").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "hint"
    )

    Box(Modifier.fillMaxSize().onSizeChanged { height = it.height.toFloat() }) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = offset.value }
                .pointerInput(ds.lockPassword) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (offset.value < -height * 0.25f) {
                                if (ds.lockPassword.isBlank()) {
                                    slideAway()
                                } else {
                                    asking = true
                                    slideBack()
                                }
                            } else {
                                slideBack()
                            }
                        },
                        onDragCancel = { slideBack() },
                        onVerticalDrag = { change, amount ->
                            change.consume()
                            scope.launch { offset.snapTo((offset.value + amount).coerceIn(-height, 0f)) }
                        }
                    )
                }
        ) {
            if (ds.lockWallpaper.isNotBlank()) {
                AsyncImage(
                    model = File(ds.lockWallpaper),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF764BA2), Color(0xFF667EEA)),
                            start = Offset.Zero,
                            end = Offset.Infinite
                        )
                    )
                )
            }

            Column(
                Modifier.fillMaxWidth().statusBarsPadding().padding(top = 80.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = now.format(TIME_FORMAT),
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 80.sp,
                        fontWeight = FontWeight.ExtraLight,
                        shadow = TEXT_SHADOW
                    )
                )
                Text(
                    text = now.format(DATE_FORMAT),
                    style = TextStyle(color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium, shadow = TEXT_SHADOW),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Box(
                Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 50.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Text(
                    text = "向上轻扫以解锁",
                    style = TextStyle(color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium, shadow = TEXT_SHADOW),
                    modifier = Modifier.graphicsLayer {
                        alpha = hintAlpha * (0.7f + 0.3f * pulse)
                        translationY = -5.dp.toPx() * pulse
                    }
                )
            }
        }
    }

    if (asking) {
        PasswordDialog(
            correct = ds.lockPassword,
            onSuccess = {
                asking = false
                slideAway()
            },
            onCancel = { asking = false }
        )
    }
}

/** 密码弹窗：和网页版一样的毛玻璃小卡片，下面两个实心按钮。 */
@Composable
private fun PasswordDialog(correct: String, onSuccess: () -> Unit, onCancel: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var wrong by remember { mutableIntStateOf(0) }
    val shake = remember { Animatable(0f) }
    val focus = remember { FocusRequester() }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val card = if (dark) Color(0xFF2C2C2E).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.92f)
    val main = if (dark) Color(0xFFF5F5F7) else Color(0xFF333333)
    val field = if (dark) Color(0xFF1C1C1E) else Color.White.copy(alpha = 0.7f)
    val line = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.1f)

    LaunchedEffect(Unit) {
        delay(120)
        runCatching { focus.requestFocus() }
    }
    LaunchedEffect(wrong) {
        if (wrong > 0) {
            listOf(-5f, 5f, -5f, 5f, -5f, 5f, -5f, 5f, -5f, 0f).forEach { shake.animateTo(it, tween(40)) }
        }
    }

    fun submit() {
        if (text == correct) {
            onSuccess()
        } else {
            text = ""
            wrong++
        }
    }

    Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier
                .offset { IntOffset(shake.value.dp.roundToPx(), 0) }
                .width(280.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(card)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            Text(text = "请输入密码", color = main, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            var focused by remember { mutableStateOf(false) }
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(field)
                    .border(1.dp, if (focused) MaterialTheme.colorScheme.primary else line, RoundedCornerShape(8.dp))
                    .padding(12.dp)
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { if (it.length <= 20) text = it },
                    singleLine = true,
                    maxLines = 1,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    textStyle = TextStyle(color = main, fontSize = 16.sp, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { focused = it.isFocused }
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PasswordButton(
                    "取消",
                    if (dark) Color(0xFF3A3A3C) else Color(0xFFE9ECEF),
                    if (dark) Color(0xFFF5F5F7) else Color(0xFF495057),
                    Modifier.weight(1f),
                    onCancel
                )
                PasswordButton("进入", MaterialTheme.colorScheme.primary, Color.White, Modifier.weight(1f)) { submit() }
            }
        }
    }
}

@Composable
private fun PasswordButton(text: String, background: Color, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = color, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}
