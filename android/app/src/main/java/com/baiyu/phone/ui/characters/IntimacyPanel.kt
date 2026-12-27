package com.baiyu.phone.ui.characters

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.WebModal
import com.baiyu.phone.ui.components.isDarkLook
import java.text.DateFormat
import java.util.Date

private class Badge(val level: Int, val name: String, val url: String)

private val BADGES = listOf(
    Badge(100, "初识心动", "https://i.postimg.cc/DZSsNzMB/5BF06FFB38AAF2B394F89F6270D328D5.png"),
    Badge(300, "星光闪烁", "https://i.postimg.cc/L47gJRb3/7227080E4BF5950D1B182043D1F734DB.png"),
    Badge(700, "热情如火", "https://i.postimg.cc/yNQcnRvT/BD0C0CC3C6692D736014BACE73C07F8E.png"),
    Badge(1500, "唯一王冠", "https://i.postimg.cc/B6jDzvVh/92DD1E30EFEEC589E3BE0FFB630F8B4E.png"),
    Badge(5000, "永恒之钻", "https://i.postimg.cc/C1RD2KQc/B0E2B3034728540DA4198357D5B8131C.png")
)

private val PINK = Color(0xFFFF69B4)

/** 解锁记录存成“门槛分:解锁时间”，多条用逗号隔开。 */
private fun decode(raw: String?): List<Pair<Int, Long>> = raw.orEmpty().split(",").mapNotNull {
    val p = it.split(":")
    val level = p.getOrNull(0)?.toIntOrNull()
    val time = p.getOrNull(1)?.toLongOrNull()
    if (level == null || time == null) null else level to time
}

private fun encode(list: List<Pair<Int, Long>>) = list.joinToString(",") { "${it.first}:${it.second}" }

@Composable
private fun SectionTitle(text: String, color: Color) {
    Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).height(16.dp).background(Color(0xFF8E6AC5)))
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = color, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun BadgeItem(badge: Badge?, unlocked: Boolean, worn: Boolean, onClick: () -> Unit) {
    val dark = isDarkLook()
    Column(
        Modifier.width(64.dp).clickable(enabled = unlocked, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(52.dp)
                .shadow(if (worn) 8.dp else 0.dp, CircleShape, ambientColor = PINK, spotColor = PINK)
                .clip(CircleShape)
                .background(
                    if (unlocked) (if (dark) Color(0xFF4A2C3C) else Color(0xFFFFEFF7))
                    else (if (dark) Color(0xFF3A3344) else Color(0xFFE9E4ED))
                )
                .border(2.dp, if (worn) PINK else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (badge == null) {
                Text("🚫", fontSize = 24.sp)
            } else {
                AsyncImage(
                    badge.url, badge.name,
                    Modifier.fillMaxSize().alpha(if (unlocked) 1f else 0.6f),
                    contentScale = ContentScale.Crop,
                    colorFilter = if (unlocked) null
                    else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
                )
            }
        }
        Text(
            badge?.name ?: "不佩戴", fontSize = 12.sp, textAlign = TextAlign.Center,
            color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 5.dp)
        )
        if (badge != null) {
            Text(
                if (unlocked) "已解锁" else "${badge.level}分解锁",
                fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 亲密关系：火花每天 15 分，每条消息 0.2 分（和网页版一样）。解锁的徽章可以佩戴，解锁过程留记录。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IntimacyPanel(cid: String, days: Int, today: Int, total: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember { LookStore.get(context) }
    val looks by store.value.collectAsStateWithLifecycle()
    val score = (days * 15 + total * 0.2).toInt()
    val records = decode(looks.unlocks[cid])
    val key = LookStore.badgeKey(cid)
    val worn = looks.picks[key].orEmpty()
    var unlockedName by remember { mutableStateOf<String?>(null) }

    // 打开面板时检查有没有新达标的徽章，有就记下来并弹提示
    LaunchedEffect(score) {
        val old = decode(store.value.value.unlocks[cid])
        val have = old.map { it.first }.toSet()
        val fresh = BADGES.filter { score >= it.level && it.level !in have }
        if (fresh.isNotEmpty()) {
            val now = System.currentTimeMillis()
            store.setUnlocks(cid, encode(old + fresh.map { it.level to now }))
            unlockedName = fresh.last().name
        }
    }

    val dark = isDarkLook()
    val purple = if (dark) Color(0xFFC3A9E8) else Color(0xFF6A4C95)
    val block = if (dark) Color(0x14FFFFFF) else Color(0x80FFFFFF)

    WebModal(
        title = "亲密关系",
        onDismiss = onDismiss,
        background = if (dark) Color(0xFF2A2530) else Color(0xFFF7F3F8),
        titleColor = purple,
        action = {
            Text("×", fontSize = 24.sp, modifier = Modifier.clickable(onClick = onDismiss).padding(horizontal = 5.dp))
        }
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("当前亲密值", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("$score", fontSize = 48.sp, fontWeight = FontWeight.Bold, color = PINK)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("🔥 火花天数" to "$days 天", "💬 今日消息" to "$today 条", "📈 累计消息" to "$total 条")
                    .forEach { (label, value) ->
                        Row(
                            Modifier.fillMaxWidth().background(block, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(label, fontSize = 14.sp)
                            Text(value, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
            }
            Column {
                SectionTitle("亲密徽章", purple)
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(15.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(15.dp)
                ) {
                    BadgeItem(null, true, worn.isBlank()) { store.pick(key, "") }
                    BADGES.forEach { badge ->
                        BadgeItem(badge, score >= badge.level, worn == badge.url) { store.pick(key, badge.url) }
                    }
                }
            }
            Column {
                SectionTitle("解锁记录", purple)
                val shown = records.sortedByDescending { it.second }
                    .mapNotNull { r -> BADGES.firstOrNull { it.level == r.first }?.let { it to r.second } }
                Column(
                    Modifier.fillMaxWidth().background(block, RoundedCornerShape(8.dp)).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (shown.isEmpty()) {
                        Text(
                            "暂无已解锁的徽章", fontSize = 13.sp, textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth()
                        )
                    }
                    shown.forEach { (badge, time) ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(badge.url, null, Modifier.size(16.dp))
                            Text(badge.name, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
                            Text(
                                DateFormat.getDateInstance().format(Date(time)),
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    unlockedName?.let { name ->
        AppleDialog(
            title = "新徽章已解锁！",
            actions = listOf(AppleAction("好的", AppleAction.Style.Bold) { unlockedName = null }),
            onDismiss = { unlockedName = null },
            message = "恭喜你们解锁了新的亲密徽章：$name"
        )
    }
}
