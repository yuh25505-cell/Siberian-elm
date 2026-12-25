package com.baiyu.phone.ui.taobao

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.taobao.DEFAULT_DOLLS
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Rose = Color(0xFFB58E8E)

/** 奖励等级、金额、概率、颜色都和网页版一样。 */
private enum class Tier(val label: String, val value: Double, val weight: Int, val color: Color) {
    Small("零钱", 10.0, 40, Color(0xFFEDD1D1)),
    Mid("红包", 50.0, 30, Color(0xFFD4A5A5)),
    Big("巨款", 100.0, 15, Color(0xFFB58E8E)),
    Bad("扣除", -20.0, 10, Color(0xFF9E9E9E)),
    Mystery("神秘", 0.0, 5, Color(0xFFC9C0BB)),
}

private data class Doll(val key: Int, val image: String, val tier: Tier, val x: Float, val bottom: Float)

private fun randomTier(): Tier {
    var n = Random.nextInt(Tier.values().sumOf { it.weight })
    for (t in Tier.values()) {
        if (n < t.weight) return t
        n -= t.weight
    }
    return Tier.Small
}

private fun newPool(images: List<String>): List<Doll> = List(Random.nextInt(10, 16)) {
    Doll(it, images.random(), randomTier(), 0.1f + Random.nextFloat() * 0.8f, 6f + Random.nextFloat() * 70f)
}

@Composable
internal fun ClawMachinePage(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { TaobaoStore.get(app) }
    val state by store.value.collectAsStateWithLifecycle()
    val balance by app.wallet.balance.collectAsStateWithLifecycle()
    var managing by rememberSaveable { mutableStateOf(false) }

    BackHandler(onBack = onClose)
    if (managing) {
        DollManagerPage(store) { managing = false }
        return
    }

    val images = state.dolls.ifEmpty { DEFAULT_DOLLS }
    var round by remember { mutableStateOf(0) }
    var pool by remember(round) { mutableStateOf(newPool(images)) }
    var caught by remember { mutableStateOf<Doll?>(null) }
    var busy by remember { mutableStateOf(false) }
    var width by remember { mutableStateOf(300f) }
    var message by remember { mutableStateOf<String?>(null) }
    var missed by remember { mutableStateOf(false) }
    var mystery by remember { mutableStateOf<CompletableDeferred<String?>?>(null) }
    val clawX = remember { Animatable(0.5f) }
    val clawY = remember { Animatable(0f) }
    val fall = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun grab() {
        if (busy) return
        busy = true
        scope.launch {
            clawY.animateTo(0.7f, tween(1000))
            val target = pool
                .filter { abs(it.x - clawX.value) * width < 30f }
                .minByOrNull { abs(it.x - clawX.value) }
            if (target != null) {
                caught = target
                pool = pool - target
            }
            delay(500)
            clawY.animateTo(0f, tween(1000))
            clawX.animateTo(0.15f, tween(1000, easing = LinearEasing))
            if (target == null) {
                missed = true
            } else {
                fall.animateTo(1f, tween(500))
                var value = target.tier.value
                val result: String
                if (target.tier == Tier.Mystery) {
                    val answer = CompletableDeferred<String?>()
                    mystery = answer
                    val input = answer.await()
                    mystery = null
                    value = input?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
                    result = if (input == null) "你放弃了神秘奖励。" else "神秘力量生效！余额增加了 ${yuan(value)}"
                } else if (value < 0) {
                    result = "哎呀！抓到了恶作剧娃娃！扣除 ${yuan(-value)}"
                } else {
                    result = "恭喜！抓到了 ${target.tier.label} 娃娃，获得 ${yuan(value)}！"
                }
                if (value != 0.0) {
                    app.wallet.set(app.wallet.balance.value + value)
                    store.addRecord(value, "抓娃娃机奖励")
                }
                message = result
                caught = null
                fall.snapTo(0f)
            }
            clawX.animateTo(0.5f, tween(500))
            busy = false
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("✕", fontSize = 22.sp, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.clickable(onClick = onClose).padding(6.dp))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("LUCK BOX", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Rose)
                Text(yuan(balance), fontSize = 15.sp, color = MaterialTheme.colorScheme.onBackground)
            }
            Text("⚙️", fontSize = 22.sp, modifier = Modifier.clickable(enabled = !busy) { managing = true }.padding(6.dp))
        }

        BoxWithConstraints(
            Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface),
        ) {
            val w = maxWidth
            val h = maxHeight
            SideEffect { width = w.value }
            Box(Modifier.align(Alignment.BottomStart).padding(8.dp).size(width = 72.dp, height = 22.dp).clip(RoundedCornerShape(8.dp)).background(Rose.copy(alpha = 0.35f)))
            pool.forEach { d ->
                DollImage(d.image, Modifier.offset(x = w * d.x - 32.dp, y = h - 64.dp - d.bottom.dp).size(64.dp))
            }
            val top = h * clawY.value
            Box(Modifier.offset(x = w * clawX.value - 2.dp).size(width = 4.dp, height = top + 16.dp).background(Rose))
            Box(Modifier.offset(x = w * clawX.value - 28.dp, y = top + 14.dp).size(width = 56.dp, height = 14.dp).clip(RoundedCornerShape(7.dp)).background(Rose))
            caught?.let { d ->
                val from = top + 26.dp
                val y = from + (h - 64.dp - from) * fall.value
                DollImage(d.image, Modifier.offset(x = w * clawX.value - 32.dp, y = y).size(64.dp))
            }
            Text(if (caught == null) "︵" else "︶", fontSize = 26.sp, color = Rose, modifier = Modifier.offset(x = w * clawX.value - 13.dp, y = top + 22.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(52.dp)) {
                var start = -90f
                Tier.values().forEach { t ->
                    val sweep = if (pool.isEmpty()) 0f else 360f * pool.count { it.tier == t } / pool.size
                    drawArc(t.color, start, sweep, useCenter = true)
                    start += sweep
                }
            }
            Column(Modifier.padding(start = 14.dp)) {
                Tier.values().forEach { t ->
                    val n = pool.count { it.tier == t }
                    if (n > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(t.color))
                            Text("${t.label} ${n}个", fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
        }

        BoxWithConstraints(
            Modifier.fillMaxWidth().height(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)
                .pointerInput(busy) {
                    if (!busy) {
                        detectHorizontalDragGestures { change, dx ->
                            change.consume()
                            val step = dx / size.width
                            scope.launch { clawX.snapTo((clawX.value + step).coerceIn(0.1f, 0.9f)) }
                        }
                    }
                },
        ) {
            Box(Modifier.offset(x = maxWidth * clawX.value - 20.dp, y = 4.dp).size(40.dp).clip(CircleShape).background(Rose))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)
                    .clickable(enabled = !busy) {
                        round++
                        scope.launch { clawX.snapTo(0.5f) }
                    },
                contentAlignment = Alignment.Center,
            ) { Text("↻", fontSize = 26.sp, color = Rose) }
            Box(
                Modifier.size(84.dp).clip(CircleShape).background(if (busy) Rose.copy(alpha = 0.4f) else Rose)
                    .clickable(enabled = !busy) { grab() },
                contentAlignment = Alignment.Center,
            ) { Text("抓", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White) }
            Spacer(Modifier.size(52.dp))
        }
    }

    mystery?.let { answer ->
        AppleInputDialog(
            title = "抓到神秘娃娃！输入金额",
            initial = "",
            confirmText = "确定",
            onConfirm = { answer.complete(it) },
            onDismiss = { answer.complete(null) },
        )
    }
    message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }), onDismiss = { message = null })
    }
    if (missed) {
        AppleDialog(
            title = "好可惜！",
            message = "差一点点就抓到了！再试一次？",
            actions = listOf(AppleAction("加油", AppleAction.Style.Bold) { missed = false }),
            onDismiss = { missed = false },
        )
    }
}
