package com.baiyu.phone.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

private class Battery(val image: String, val text: String)

private val LOW = listOf(
    0.4f to Battery("https://i.postimg.cc/T2yKJ0DV/40.jpg", "有点饿了，可以去找充电器惹"),
    0.2f to Battery("https://i.postimg.cc/qB9zbKs9/20.jpg", "赶紧的充电，要饿死了"),
    0.1f to Battery("https://i.postimg.cc/ThMMVfW4/10.jpg", "已阵亡，还有30秒爆炸")
)
private val CHARGING = Battery("https://i.postimg.cc/3NDQ0dWG/image.jpg", "窝爱泥，电量吃饱饱")

/** 和网页版一样：电量掉到 40%、20%、10% 或插上充电器时弹一下，2 秒后或点一下关闭。 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun BatteryAlert() {
    val context = LocalContext.current.applicationContext
    var alert by remember { mutableStateOf<Battery?>(null) }
    var shown by remember { mutableStateOf(CHARGING) }

    DisposableEffect(Unit) {
        var lastLevel = -1f
        var lastCharging = false
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent == null) return
                val raw = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (raw < 0 || scale <= 0) return
                val level = raw / scale.toFloat()
                val charging = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                if (lastLevel >= 0f) {
                    if (!charging) {
                        LOW.lastOrNull { level <= it.first && lastLevel > it.first }?.let { alert = it.second }
                    } else if (!lastCharging) {
                        alert = CHARGING
                    }
                }
                lastLevel = level
                lastCharging = charging
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }

    LaunchedEffect(alert) {
        alert?.let {
            shown = it
            delay(2000)
            alert = null
        }
    }

    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    AnimatedVisibility(visible = alert != null, enter = fadeIn(tween(300)), exit = fadeOut(tween(300))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable(remember { MutableInteractionSource() }, indication = null) { alert = null },
            contentAlignment = Alignment.Center
        ) {
            Column(
                Modifier
                    .animateEnterExit(
                        enter = scaleIn(spring(dampingRatio = 0.55f), initialScale = 0.9f),
                        exit = scaleOut(targetScale = 0.9f)
                    )
                    .width(280.dp)
                    .shadow(12.dp, RoundedCornerShape(15.dp))
                    .clip(RoundedCornerShape(15.dp))
                    .background(if (dark) Color(0xFF2C2C2E) else Color(0xFFFAFAFA))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AsyncImage(model = shown.image, contentDescription = null, modifier = Modifier.size(100.dp))
                Spacer(Modifier.height(15.dp))
                Text(
                    shown.text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (dark) Color(0xFFF2F2F7) else Color(0xFF333333),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
