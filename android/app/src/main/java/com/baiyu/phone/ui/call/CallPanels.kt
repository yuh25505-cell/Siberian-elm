package com.baiyu.phone.ui.call

import android.media.RingtoneManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.domain.call.CallInvite
import com.baiyu.phone.domain.call.CallState
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.delay

private val Green = Color(0xFF34C759)
private val Red = Color(0xFFFF3B30)

/** 一个圆形的大按钮，下面带文字。 */
@Composable
internal fun RoundButton(label: String, color: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .alpha(if (enabled) 1f else 0.4f)
                .clip(CircleShape)
                .background(color)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** 有人打来：整屏显示头像、名字、一句话，下面“拒绝”和“接听”，响铃直到处理。 */
@Composable
fun IncomingCall(inv: CallInvite, chat: CharacterEntity?, onAccept: () -> Unit, onDecline: () -> Unit) {
    val ctx = LocalContext.current
    DisposableEffect(Unit) {
        val ring = runCatching {
            RingtoneManager.getRingtone(ctx, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
        }.getOrNull()
        runCatching { ring?.play() }
        onDispose { runCatching { ring?.stop() } }
    }
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(bottom = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(120.dp))
                Avatar(chat?.avatarPath.orEmpty(), inv.title, 112.dp)
                Text(inv.title, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 20.dp))
                Text(
                    text = if (inv.group) "${inv.requester} 邀请你加入群视频" else "邀请你视频通话",
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Spacer(Modifier.weight(1f))
                Row(Modifier.fillMaxWidth().padding(horizontal = 56.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    RoundButton("拒绝", Red, onClick = onDecline)
                    RoundButton("接听", Green, onClick = onAccept)
                }
            }
        }
    }
}

/** 我打出去，等对方决定：显示对方头像、名字和“正在呼叫...”，可以取消。 */
@Composable
fun OutgoingCall(s: CallState, chat: CharacterEntity?, onCancel: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize().pointerInput(Unit) {},
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(bottom = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(120.dp))
            Avatar(chat?.avatarPath.orEmpty(), s.title, 112.dp)
            Text(s.title, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 20.dp))
            Text(
                text = if (s.group) "正在呼叫所有成员..." else "正在呼叫...",
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
            Spacer(Modifier.weight(1f))
            RoundButton("取消", Red, onClick = onCancel)
        }
    }
}

/** 通话缩小后挂在右上角的小浮窗：显示“通话中 分:秒”，点一下回到通话。 */
@Composable
fun MinimizedCall(s: CallState, onRestore: () -> Unit) {
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp, end = 12.dp), contentAlignment = Alignment.TopEnd) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Green)
                .clickable(onClick = onRestore)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text("通话中 ${rememberTimer(s.startedAt)}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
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
