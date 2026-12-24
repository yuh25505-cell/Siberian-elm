package com.baiyu.phone.ui.characters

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar

private class Badge(val level: Int, val name: String, val url: String)

private val BADGES = listOf(
    Badge(100, "初识心动", "https://i.postimg.cc/DZSsNzMB/5BF06FFB38AAF2B394F89F6270D328D5.png"),
    Badge(300, "星光闪烁", "https://i.postimg.cc/L47gJRb3/7227080E4BF5950D1B182043D1F734DB.png"),
    Badge(700, "热情如火", "https://i.postimg.cc/yNQcnRvT/BD0C0CC3C6692D736014BACE73C07F8E.png"),
    Badge(1500, "唯一王冠", "https://i.postimg.cc/B6jDzvVh/92DD1E30EFEEC589E3BE0FFB630F8B4E.png"),
    Badge(5000, "永恒之钻", "https://i.postimg.cc/C1RD2KQc/B0E2B3034728540DA4198357D5B8131C.png")
)

/** 亲密关系：火花每天 15 分，每条消息 0.2 分（和网页版一样）。 */
@Composable
internal fun IntimacyPanel(days: Int, today: Int, total: Int, onDismiss: () -> Unit) {
    val score = (days * 15 + total * 0.2).toInt()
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
                    GroupedList {
                        BADGES.forEachIndexed { i, badge ->
                            val unlocked = score >= badge.level
                            if (i > 0) RowDivider()
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    badge.url, null,
                                    Modifier.size(40.dp).alpha(if (unlocked) 1f else 0.25f)
                                )
                                Text(badge.name, fontSize = 17.sp, modifier = Modifier.weight(1f).padding(start = 12.dp))
                                Text(
                                    if (unlocked) "已解锁" else "${badge.level}分解锁",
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
