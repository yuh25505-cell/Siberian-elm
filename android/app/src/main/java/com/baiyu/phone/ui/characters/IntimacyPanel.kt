package com.baiyu.phone.ui.characters

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar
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

/** 解锁记录存成“门槛分:解锁时间”，多条用逗号隔开。 */
private fun decode(raw: String?): List<Pair<Int, Long>> = raw.orEmpty().split(",").mapNotNull {
    val p = it.split(":")
    val level = p.getOrNull(0)?.toIntOrNull()
    val time = p.getOrNull(1)?.toLongOrNull()
    if (level == null || time == null) null else level to time
}

private fun encode(list: List<Pair<Int, Long>>) = list.joinToString(",") { "${it.first}:${it.second}" }

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 32.dp, top = 12.dp, bottom = 4.dp)
    )
}

/** 亲密关系：火花每天 15 分，每条消息 0.2 分（和网页版一样）。解锁的徽章可以佩戴，解锁过程留记录。 */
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

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column {
                ScreenTopBar(
                    title = "亲密关系",
                    leading = { TextButton(onClick = onDismiss) { Text("完成", fontSize = 17.sp) } },
                    trailing = {}
                )
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "$score",
                        fontSize = 56.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
                    )
                    GroupedList {
                        GroupedValueRow("火花天数", "$days 天") {}
                        RowDivider()
                        GroupedValueRow("今日消息", "$today 条") {}
                        RowDivider()
                        GroupedValueRow("累计消息", "$total 条") {}
                    }

                    SectionTitle("亲密徽章")
                    GroupedList {
                        Row(
                            Modifier.fillMaxWidth().clickable { store.pick(key, "") }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                                Text("🚫", fontSize = 24.sp)
                            }
                            Text("不佩戴", fontSize = 17.sp, modifier = Modifier.weight(1f).padding(start = 12.dp))
                            if (worn.isBlank()) {
                                Text("佩戴中", fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        BADGES.forEach { badge ->
                            val unlocked = score >= badge.level
                            RowDivider()
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable(enabled = unlocked) { store.pick(key, badge.url) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    badge.url, null,
                                    Modifier.size(40.dp).alpha(if (unlocked) 1f else 0.25f)
                                )
                                Text(badge.name, fontSize = 17.sp, modifier = Modifier.weight(1f).padding(start = 12.dp))
                                if (worn == badge.url) {
                                    Text("佩戴中", fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                                } else {
                                    Text(
                                        if (unlocked) "已解锁" else "${badge.level}分解锁",
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    SectionTitle("解锁记录")
                    val shown = records.sortedByDescending { it.second }
                        .mapNotNull { r -> BADGES.firstOrNull { it.level == r.first }?.let { it to r.second } }
                    if (shown.isEmpty()) {
                        Text(
                            "暂无已解锁的徽章",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
                        )
                    } else {
                        GroupedList {
                            shown.forEachIndexed { i, (badge, time) ->
                                if (i > 0) RowDivider()
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(badge.url, null, Modifier.size(24.dp))
                                    Text(badge.name, fontSize = 17.sp, modifier = Modifier.weight(1f).padding(start = 12.dp))
                                    Text(
                                        DateFormat.getDateInstance().format(Date(time)),
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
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
