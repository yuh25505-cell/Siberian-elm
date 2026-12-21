package com.baiyu.phone.ui.date

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.date.DateRecord
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun day(ts: Long) = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ts))

/** 约会记录：一张张结算卡，点开看详情，长按删除。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DateHistoryPage(
    records: List<DateRecord>,
    avatarOf: (String) -> String,
    onDelete: (String) -> Unit,
    onClose: () -> Unit,
) {
    var open by remember { mutableStateOf<DateRecord?>(null) }
    var ask by remember { mutableStateOf<DateRecord?>(null) }
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        DateHeader("约会记录", left = "返回", onLeft = onClose)
        if (records.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(top = 60.dp), contentAlignment = Alignment.TopCenter) {
                Text("还没有任何约会记录哦", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(records, key = { it.id }) { r ->
                    val (c1, c2) = ratingColors(r.ratingType)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                            .background(Brush.horizontalGradient(listOf(c1, c2)))
                            .combinedClickable(onClick = { open = r }, onLongClick = { ask = r })
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(avatarOf(r.characterId), r.charName, 52.dp)
                        Column(Modifier.padding(start = 14.dp)) {
                            Text(r.rating, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("${r.charName} · ${r.sceneName}", color = Color.White.copy(alpha = 0.92f), fontSize = 14.sp, maxLines = 1)
                            Text(day(r.timestamp), color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
    open?.let { r ->
        DateSummaryCard(avatarOf(r.characterId), r.charName, r.sceneName, r.rating, r.ratingType, r.story, day(r.timestamp), null) { open = null }
    }
    ask?.let { r ->
        AppleDialog(
            title = "删除这条约会记录？",
            actions = listOf(
                AppleAction("取消") { ask = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    onDelete(r.id)
                    ask = null
                },
            ),
            onDismiss = { ask = null },
        )
    }
}
