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
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialogFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, M月d日", Locale.CHINA)
private val TEXT_SHADOW = Shadow(Color.Black.copy(alpha = 0.35f), blurRadius = 8f)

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
                Modifier.fillMaxWidth().statusBarsPadding().padding(top = 90.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = now.format(TIME_FORMAT),
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 78.sp,
                        fontWeight = FontWeight.Light,
                        shadow = TEXT_SHADOW
                    )
                )
                Text(
                    text = now.format(DATE_FORMAT),
                    style = TextStyle(color = Color.White, fontSize = 19.sp, shadow = TEXT_SHADOW),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Box(
                Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 36.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Text(
                    text = "向上轻扫以解锁",
                    style = TextStyle(color = Color.White, fontSize = 15.sp, shadow = TEXT_SHADOW),
                    modifier = Modifier.graphicsLayer { alpha = hintAlpha }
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

@Composable
private fun PasswordDialog(correct: String, onSuccess: () -> Unit, onCancel: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var wrong by remember { mutableIntStateOf(0) }
    val shake = remember { Animatable(0f) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(120)
        runCatching { focus.requestFocus() }
    }
    LaunchedEffect(wrong) {
        if (wrong > 0) {
            listOf(-12f, 12f, -9f, 9f, -5f, 5f, 0f).forEach { shake.animateTo(it, tween(45)) }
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

    AppleDialogFrame(
        onDismiss = onCancel,
        actions = listOf(
            AppleAction("取消", onClick = onCancel),
            AppleAction("进入", AppleAction.Style.Bold) { submit() }
        )
    ) {
        Text(text = "请输入密码", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Box(
            modifier = Modifier
                .padding(top = 12.dp)
                .offset { IntOffset(shake.value.dp.roundToPx(), 0) }
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(10.dp)
        ) {
            BasicTextField(
                value = text,
                onValueChange = { if (it.length <= 20) text = it },
                singleLine = true,
                maxLines = 1,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
        }
    }
}
