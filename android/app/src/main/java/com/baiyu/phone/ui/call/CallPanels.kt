package com.baiyu.phone.ui.call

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.domain.call.CallInvite
import com.baiyu.phone.domain.call.CallState
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

internal val CallBg = Color(0xFF1C1C1E)
internal val CallGreen = Color(0xFF4CD964)
internal val CallRed = Color(0xFFFF3B30)
internal val CallSoft = Color(0xFFE0E0E0)
internal val CallSub = Color(0xFFCCCCCC)

/** 头像 + 名字 + 一行说明。 */
@Composable
private fun CallerInfo(avatar: String, name: String, text: String) {
    Box(Modifier.border(3.dp, Color.White.copy(alpha = 0.5f), CircleShape).padding(3.dp)) {
        Avatar(avatar, name, 74.dp)
    }
    Text(
        name, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp, bottom = 5.dp)
    )
    Text(text, fontSize = 14.sp, color = CallSub, textAlign = TextAlign.Center)
}

@Composable
private fun LabeledButton(label: String, button: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        button()
        Text(label, fontSize = 13.sp, color = CallSoft)
    }
}

/** 有人打来：网页版样子的居中深色卡片，下面“拒绝”和“接听”。铃声由 CallHost 负责。 */
@Composable
fun IncomingCall(inv: CallInvite, chat: CharacterEntity?, onAccept: () -> Unit, onDecline: () -> Unit) {
    val pulse = rememberInfiniteTransition(label = "ring")
    val beat by pulse.animateFloat(
        1f, 1.1f, infiniteRepeatable(tween(750), RepeatMode.Reverse), label = "beat"
    )
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Column(
            Modifier
                .width(280.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xF0282828))
                .padding(horizontal = 20.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CallerInfo(
                chat?.avatarPath.orEmpty(), inv.title,
                if (inv.group) "${inv.requester} 邀请你加入群视频" else "邀请你视频通话"
            )
            Row(Modifier.fillMaxWidth().padding(top = 30.dp), horizontalArrangement = Arrangement.SpaceAround) {
                LabeledButton("拒绝") {
                    CallCircle(CallIcon.HANG_UP, "拒绝", CallRed, size = 60.dp, iconSize = 30.dp, onClick = onDecline)
                }
                LabeledButton("接听") {
                    CallCircle(
                        CallIcon.ACCEPT, "接听", CallGreen, Modifier.scale(beat),
                        size = 60.dp, iconSize = 30.dp, onClick = onAccept
                    )
                }
            }
        }
    }
}

/** 我打出去，等对方决定。 */
@Composable
fun OutgoingCall(s: CallState, chat: CharacterEntity?, onCancel: () -> Unit) {
    WhiteStatusIcons()
    Column(
        Modifier.fillMaxSize().background(CallBg).pointerInput(Unit) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CallerInfo(
            chat?.avatarPath.orEmpty(), s.title,
            if (s.group) "正在呼叫所有成员..." else "正在呼叫..."
        )
        Box(Modifier.padding(top = 80.dp)) {
            LabeledButton("取消") {
                CallCircle(CallIcon.HANG_UP, "取消", CallRed, size = 60.dp, iconSize = 30.dp, onClick = onCancel)
            }
        }
    }
}

/** 通话缩小后的圆形头像浮窗：可以拖动，点一下回到通话。 */
@Composable
fun MinimizedCall(s: CallState, avatar: String, onRestore: () -> Unit) {
    var x by remember { mutableFloatStateOf(0f) }
    var y by remember { mutableFloatStateOf(0f) }
    val pulse = rememberInfiniteTransition(label = "float")
    val glow by pulse.animateFloat(
        1f, 0.3f, infiniteRepeatable(tween(750), RepeatMode.Reverse), label = "glow"
    )
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 120.dp, end = 20.dp), contentAlignment = Alignment.TopEnd) {
        Box(
            Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .size(70.dp)
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        x += drag.x
                        y += drag.y
                    }
                }
                .clip(CircleShape)
                .clickable(onClick = onRestore),
            contentAlignment = Alignment.Center
        ) {
            Avatar(avatar, s.title, 70.dp)
            Box(Modifier.fillMaxSize().border(3.dp, Color(0xFF4CAF50).copy(alpha = glow), CircleShape))
        }
    }
}

/** 通话计时，每秒刷新，显示成 分:秒。 */
@Composable
internal fun rememberTimer(startedAt: Long): String {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAt) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val sec = ((now - startedAt) / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(sec / 60, sec % 60)
}
