package com.baiyu.phone.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.domain.template.DecorAnim
import com.baiyu.phone.domain.template.DecorKind
import com.baiyu.phone.domain.template.DecorShape
import com.baiyu.phone.domain.template.TplDecor
import java.io.File

/** 模板里写的装饰，画在消息区域上。不挡住手指，点下去还是点到消息。 */
@Composable
internal fun DecorLayer(items: List<TplDecor>) {
    if (items.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        items.forEachIndexed { index, d ->
            key(index, d) { DecorItem(d, w * (d.x / 100f), h * (d.y / 100f)) }
        }
    }
}

/** 来回摆动的 0～1。 */
@Composable
private fun waveState(): State<Float> = rememberInfiniteTransition(label = "decorWave").animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "wave"
)

/** 一圈一圈转的角度。 */
@Composable
private fun turnState(): State<Float> = rememberInfiniteTransition(label = "decorTurn").animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing)),
    label = "turn"
)

@Composable
private fun DecorItem(d: TplDecor, left: Dp, top: Dp) {
    val color = d.color?.current() ?: MaterialTheme.colorScheme.primary
    // 只有需要动的装饰才开动画，静止的装饰不费电。
    val still = remember { mutableFloatStateOf(0f) }
    val wave: State<Float> = when (d.anim) {
        DecorAnim.BOUNCE, DecorAnim.BREATHE, DecorAnim.FLOAT -> waveState()
        else -> still
    }
    val turn: State<Float> = if (d.anim == DecorAnim.SPIN) turnState() else still
    val fade = remember { Animatable(if (d.anim == DecorAnim.FADE) 0f else 1f) }
    LaunchedEffect(d.anim) {
        if (d.anim == DecorAnim.FADE) fade.animateTo(1f, tween(1200))
    }
    Box(
        Modifier
            .offset(left, top)
            .graphicsLayer {
                var dx = 0f
                var dy = 0f
                var scale = d.scale / 100f
                var rotation = d.rotate.toFloat()
                when (d.anim) {
                    DecorAnim.BOUNCE -> dy = -12.dp.toPx() * wave.value
                    DecorAnim.BREATHE -> scale *= 1f + 0.1f * wave.value
                    DecorAnim.SPIN -> rotation += turn.value
                    DecorAnim.FLOAT -> {
                        dx = 10.dp.toPx() * (wave.value * 2f - 1f)
                        dy = 6.dp.toPx() * (wave.value * 2f - 1f)
                    }
                    else -> Unit
                }
                translationX = dx
                translationY = dy
                scaleX = scale
                scaleY = scale
                rotationZ = rotation
                alpha = d.alpha / 100f * fade.value
            }
    ) {
        when (d.kind) {
            DecorKind.TEXT -> Text(text = d.text, color = color, fontSize = d.fontSize.sp)
            DecorKind.IMAGE -> DecorImage(d)
            DecorKind.SHAPE -> Box(
                Modifier
                    .size(d.w.dp, d.h.dp)
                    .background(color, if (d.shape == DecorShape.CIRCLE) CircleShape else RoundedCornerShape(8.dp))
            )
        }
    }
}

/** 图片装饰：按名字去图片素材里找，找不到就什么都不画。 */
@Composable
private fun DecorImage(d: TplDecor) {
    val context = LocalContext.current.applicationContext
    val store = remember { LookStore.get(context) }
    val looks by store.value.collectAsStateWithLifecycle()
    val path = looks.picks[LookStore.TEMPLATE_IMAGE + d.text].orEmpty()
    if (path.isBlank()) return
    AsyncImage(
        model = File(path),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.size(d.w.dp, d.h.dp)
    )
}
