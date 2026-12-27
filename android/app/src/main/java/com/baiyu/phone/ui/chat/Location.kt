package com.baiyu.phone.ui.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.ui.components.WebAlert
import com.baiyu.phone.ui.components.WebField
import com.baiyu.phone.ui.components.WebFormButton
import com.baiyu.phone.ui.components.WebLabel
import com.baiyu.phone.ui.components.WebModal
import com.baiyu.phone.ui.components.WebModalButton
import com.baiyu.phone.ui.components.WebRemoveButton
import kotlinx.coroutines.launch

/** 定位。mine / theirs 是相对发送人说的：“我的位置”就是发送人的位置。 */
internal data class LocationInfo(val mine: String, val theirs: String, val distance: String, val points: List<String>)

/** 和网页版一样，定位就是一段纯文字，直接存在消息正文里。 */
internal object LocationCodec {
    private const val PREFIX = "[SEND_LOCATION]"

    fun encode(l: LocationInfo): String = buildString {
        append(PREFIX)
        if (l.mine.isNotBlank()) append(" 我的位置: ").append(l.mine)
        if (l.theirs.isNotBlank()) append(" | 你的位置: ").append(l.theirs)
        append(" | 相距: ").append(l.distance)
        if (l.points.isNotEmpty()) append(" | 途经点: ").append(l.points.joinToString(", "))
    }

    fun decode(raw: String): LocationInfo? {
        val text = raw.trim()
        if (!text.startsWith(PREFIX)) return null
        val map = text.removePrefix(PREFIX).split('|').mapNotNull { part ->
            val at = part.indexOfFirst { it == ':' || it == '：' }
            if (at < 0) null else part.substring(0, at).trim() to part.substring(at + 1).trim()
        }.toMap()
        val distance = map["相距"].orEmpty()
        if (distance.isBlank()) return null
        val points = map["途经点"].orEmpty().split(',', '，').map { it.trim() }.filter { it.isNotEmpty() }
        return LocationInfo(map["我的位置"].orEmpty(), map["你的位置"].orEmpty(), distance, points)
    }
}

private val UserPin = Color(0xFF007AFF)
private val AiPin = Color(0xFFFF2D55)

/** 聊天里的定位卡片：上面是路线图，下面是两个人的位置和距离。 */
@Composable
internal fun LocationBody(l: LocationInfo, fromUser: Boolean, myName: String) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val colors = MaterialTheme.colorScheme
    val cid = AppState.openChatId
    val aiName by produceState("Ta", cid) {
        if (cid != null) app.db.characterDao().get(cid)?.let { value = it.name }
    }
    val userPlace = if (fromUser) l.mine else l.theirs
    val aiPlace = if (fromUser) l.theirs else l.mine
    Column(Modifier.width(220.dp)) {
        RouteMap(userPlace.isNotBlank(), aiPlace.isNotBlank(), l.points)
        if (aiPlace.isNotBlank()) Text("$aiName: $aiPlace", color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
        if (userPlace.isNotBlank()) Text("$myName: $userPlace", color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("相距 ${l.distance}", color = colors.onSurfaceVariant, fontSize = 12.sp)
    }
}

@Composable
private fun RouteMap(hasUser: Boolean, hasAi: Boolean, points: List<String>) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = colors.onSurface, fontSize = 10.sp)
    val paw = TextStyle(fontSize = 11.sp)
    Canvas(
        Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(10.dp)).background(colors.background)
    ) {
        val sx = size.width / 230f
        val sy = size.height / 90f
        val path = Path().apply {
            moveTo(20 * sx, 45 * sy)
            if (points.isEmpty()) quadraticTo(115 * sx, 10 * sy, 210 * sx, 45 * sy)
            else cubicTo(80 * sx, 70 * sy, 150 * sx, 20 * sy, 210 * sx, 45 * sy)
        }
        drawPath(
            path,
            colors.outline,
            style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
        )
        if (hasUser) drawCircle(UserPin, 6.dp.toPx(), Offset(20 * sx, 45 * sy))
        if (hasAi) drawCircle(AiPin, 6.dp.toPx(), Offset(210 * sx, 45 * sy))

        fun label(text: String, style: TextStyle, x: Float, y: Float) {
            val result = measurer.measure(
                text,
                style,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = (64 * sx).toInt())
            )
            val left = (x - result.size.width / 2f).coerceIn(0f, (size.width - result.size.width).coerceAtLeast(0f))
            drawText(result, topLeft = Offset(left, y - result.size.height / 2f))
        }

        points.forEachIndexed { i, name ->
            val t = (i + 1f) / (points.size + 1f)
            val u = 1 - t
            val x = u * u * u * 20 + 3 * u * u * t * 80 + 3 * u * t * t * 150 + t * t * t * 210
            val y = u * u * u * 45 + 3 * u * u * t * 70 + 3 * u * t * t * 20 + t * t * t * 45
            val off = if (i % 2 == 0) 18f else -10f
            val footY = y + off
            label("🐾", paw, x * sx, footY * sy)
            label(name, labelStyle, x * sx, (footY + if (off > 0) 12f else -12f) * sy)
        }
    }
}

/** 填写定位和轨迹的居中弹窗。 */
@Composable
internal fun LocationDialog(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    var mine by remember { mutableStateOf("") }
    var theirs by remember { mutableStateOf("") }
    var distance by remember { mutableStateOf("") }
    val points = remember { mutableStateListOf<String>() }
    var sending by remember { mutableStateOf(false) }
    var missing by remember { mutableStateOf(false) }

    fun clean(s: String) = s.replace("|", " ").trim()

    fun send() {
        if (sending) return
        if (distance.isBlank() || (mine.isBlank() && theirs.isBlank())) {
            missing = true
            return
        }
        val cid = AppState.openChatId ?: return
        sending = true
        val info = LocationInfo(clean(mine), clean(theirs), clean(distance), points.map(::clean).filter { it.isNotEmpty() })
        scope.launch {
            val now = System.currentTimeMillis()
            app.db.messageDao().save(
                MessageEntity(newId(), cid, "user", LocationCodec.encode(info), MessageStatus.DONE, now, MessageType.TEXT, "")
            )
            app.db.characterDao().touch(cid, "[位置]", now)
            onClose()
        }
    }

    WebModal(
        title = "发送定位与轨迹",
        onDismiss = onClose,
        footer = {
            WebModalButton("取消", false, Modifier.weight(1f), onClose)
            WebModalButton("发送", true, Modifier.weight(1f)) { send() }
        }
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 15.dp, end = 15.dp, top = 15.dp, bottom = 5.dp)) {
            WebLabel("我的位置 (起点)")
            WebField(mine, { mine = it }, "例如：市中心的咖啡馆")
            WebLabel("Ta的位置 (终点)", Modifier.padding(top = 20.dp))
            WebField(theirs, { theirs = it }, "例如：海边的灯塔")
            WebLabel("相距", Modifier.padding(top = 20.dp))
            WebField(distance, { distance = it }, "例如：约5公里 (必填)")
            HorizontalDivider(Modifier.padding(vertical = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
            WebLabel("行动轨迹 (可选，按顺序填写)")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                points.forEachIndexed { i, p ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WebField(p, { points[i] = it }, "途经点${i + 1}", Modifier.weight(1f))
                        WebRemoveButton { points.removeAt(i) }
                    }
                }
            }
            WebFormButton("+ 添加途经点", secondary = true, modifier = Modifier.padding(top = 12.dp, bottom = 10.dp)) {
                points.add("")
            }
        }
    }

    if (missing) {
        WebAlert("“我的位置”和“Ta的位置”至少要填写一个，且“相距”为必填项！") { missing = false }
    }
}
