package com.baiyu.phone.ui.date

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/** 约会大作战的主色：玫瑰粉。日间夜间都用它，底色跟随系统主题。 */
internal val Rose = Color(0xFFFF5C8A)
internal val Gold = Color(0xFFFFC53D)

private val palettes = listOf(
    Color(0xFFFF9A9E) to Color(0xFFFECFEF),
    Color(0xFFA18CD1) to Color(0xFFFBC2EB),
    Color(0xFF84FAB0) to Color(0xFF8FD3F4),
    Color(0xFFFFD194) to Color(0xFFFF8E9E),
    Color(0xFF89F7FE) to Color(0xFF66A6FF),
    Color(0xFFF6D365) to Color(0xFFFDA085),
)

private val emojis = listOf("🌹", "🌙", "☕", "🌊", "🎡", "📚", "🍷", "🌸", "🎬", "🌃")

@Composable
internal fun isDark() = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** 按场景名字挑一组渐变色，夜间会压暗一些。 */
@Composable
internal fun sceneColors(name: String): Pair<Color, Color> {
    val p = palettes[abs(name.hashCode()) % palettes.size]
    return if (isDark()) lerp(p.first, Color.Black, 0.55f) to lerp(p.second, Color.Black, 0.55f) else p
}

internal fun sceneEmoji(name: String) = emojis[abs(name.hashCode() / 7) % emojis.size]

/** 页面顶部一行：左右各一个文字按钮，中间是标题。约会自己的样子，不用共用顶部栏。 */
@Composable
internal fun DateHeader(
    title: String,
    left: String? = null,
    onLeft: () -> Unit = {},
    right: List<Pair<String, () -> Unit>> = emptyList(),
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (left != null) {
            Text(left, color = Rose, fontSize = 17.sp, modifier = Modifier.clickable { onLeft() }.padding(end = 14.dp))
        }
        Text(
            title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = if (left == null) 30.sp else 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        right.forEach { (label, click) ->
            Text(
                label,
                color = Rose,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { click() }.padding(start = 16.dp),
            )
        }
    }
}

/** 五颗心的数值条，0~100，每颗心代表 20。 */
@Composable
internal fun Hearts(label: String, value: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, modifier = Modifier.padding(end = 4.dp))
        repeat(5) { i ->
            val fill = ((value - i * 20) / 20f).coerceIn(0f, 1f)
            Text("♥", color = lerp(Color.White.copy(alpha = 0.3f), color, fill), fontSize = 16.sp)
        }
    }
}

/** 整行宽的圆角按钮。 */
@Composable
internal fun DateButton(text: String, filled: Boolean = true, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (filled) Rose else Rose.copy(alpha = 0.14f))
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (filled) Color.White else Rose, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** 按网页版算评级：三项都满是完美之夜，浪漫满是浪漫之夜，性欲满是激情之夜，否则期待之夜。 */
internal fun ratingOf(romance: Int, lust: Int, completion: Int): Pair<String, String> = when {
    romance >= 100 && lust >= 100 && completion >= 100 -> "完美之夜 🎊" to "perfect"
    romance >= 100 -> "浪漫之夜 ❤️" to "romantic"
    lust >= 100 -> "激情之夜 ⭐" to "passionate"
    else -> "期待之夜" to "anticipation"
}

@Composable
internal fun ratingColors(type: String): Pair<Color, Color> = when (type) {
    "perfect" -> Color(0xFFFFB347) to Color(0xFFFF5C8A)
    "romantic" -> Color(0xFFFF8FAB) to Color(0xFFFF5C8A)
    "passionate" -> Color(0xFFFFDE59) to Color(0xFFFF9F0A)
    else -> if (isDark()) Color(0xFF3A3A55) to Color(0xFF55557A) else Color(0xFFB8C6DB) to Color(0xFF8E9EAB)
}
