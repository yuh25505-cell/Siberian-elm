package com.baiyu.phone.ui.lovers

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.lovers.Comment
import com.baiyu.phone.data.lovers.Diary
import com.baiyu.phone.data.lovers.Moment
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Date
import java.util.Locale

private val MOODS = listOf("😊", "😄", "😍", "😢", "😠", "🤔", "😴", "🤢")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MomentList(
    moments: List<Moment>,
    name: String,
    onAsk: (Moment) -> Unit,
    onComment: (Moment) -> Unit,
    onDelete: (Moment) -> Unit,
    onDeleteComment: (Moment, Comment) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    if (moments.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
            Text("还没有说说", color = colors.onSurfaceVariant)
        }
    } else LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(moments, key = { it.id }) { m ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.surface)
                    .combinedClickable(onClick = {}, onLongClick = { onDelete(m) }).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (m.mine) "我" else name, fontWeight = FontWeight.SemiBold, color = LovePink)
                    Text(SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(m.time)), fontSize = 12.sp, color = colors.onSurfaceVariant)
                }
                Text(m.text, fontSize = 17.sp, color = colors.onSurface)
                m.comments.forEach { cm ->
                    Text(
                        "${if (cm.mine) "我" else name}：${cm.text}",
                        fontSize = 14.sp, color = colors.onSurface,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(colors.onSurface.copy(alpha = 0.06f))
                            .combinedClickable(onClick = {}, onLongClick = { onDeleteComment(m, cm) })
                            .padding(10.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Text("评论", color = LovePink, modifier = Modifier.clickable { onComment(m) })
                    if (m.mine && m.comments.none { !it.mine }) {
                        Text("请TA评论", color = LovePink, modifier = Modifier.clickable { onAsk(m) })
                    }
                }
            }
        }
    }
}

/** 心情月历：上面是本月心情罐，下面是日历。 */
@Composable
fun DiaryCalendar(diaries: Map<String, Diary>, onDay: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var monthText by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(monthText)
    val today = LocalDate.now()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 110.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${month.year}年${month.monthValue}月", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, modifier = Modifier.weight(1f))
            Text("‹", fontSize = 28.sp, color = LovePink, modifier = Modifier.clickable { monthText = month.minusMonths(1).toString() }.padding(horizontal = 14.dp))
            Text("›", fontSize = 28.sp, color = LovePink, modifier = Modifier.clickable { monthText = month.plusMonths(1).toString() }.padding(horizontal = 14.dp))
        }
        val jar = diaries.filterKeys { it.startsWith(monthText) }.toSortedMap().values
            .flatMap { listOf(it.mood, it.theirMood) }.filter { it.isNotBlank() }
        if (jar.isNotEmpty()) {
            Text(
                jar.joinToString(" "), fontSize = 22.sp, color = colors.onSurface,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 36.dp, bottomEnd = 36.dp))
                    .background(colors.surface).padding(18.dp)
            )
        }
        val blanks = month.atDay(1).dayOfWeek.value % 7
        val cells: List<Int?> = List(blanks) { null } + (1..month.lengthOfMonth()).toList()
        Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            listOf("日", "一", "二", "三", "四", "五", "六").forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text(it, fontSize = 12.sp, color = colors.onSurfaceVariant) }
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                for (i in 0 until 7) {
                    val n = week.getOrNull(i)
                    Box(Modifier.weight(1f).height(52.dp), contentAlignment = Alignment.Center) {
                        if (n != null) {
                            val date = month.atDay(n)
                            val d = diaries[date.toString()]
                            val ring = if (date == today) LovePink else Color.Transparent
                            Column(
                                Modifier.size(46.dp).clip(CircleShape).border(1.5.dp, ring, CircleShape)
                                    .clickable(enabled = !date.isAfter(today)) { onDay(date.toString()) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text("$n", fontSize = 13.sp, color = if (date.isAfter(today)) colors.onSurfaceVariant.copy(alpha = 0.4f) else colors.onBackground)
                                if (d != null) Text(d.mood + d.theirMood, fontSize = 11.sp, color = colors.onBackground)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 某天的日记页。 */
@Composable
fun DiaryPage(day: String, diary: Diary, name: String, onEdit: () -> Unit, onAsk: () -> Unit, onDelete: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var deleting by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(day, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        if (diary.text.isNotBlank()) DiaryCard(diary.mood, "我", diary.text)
        if (diary.theirText.isNotBlank()) DiaryCard(diary.theirMood, name, diary.theirText)
        else Text("请TA写日记", color = LovePink, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onAsk).padding(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Text("删除", color = Color(0xFFFF3B30), modifier = Modifier.clickable { deleting = true }.padding(10.dp))
            Text("编辑", color = LovePink, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onEdit).padding(10.dp))
        }
    }
    if (deleting) AppleDialog(
        title = "删除这天的日记？",
        actions = listOf(
            AppleAction("取消") { deleting = false },
            AppleAction("删除", AppleAction.Style.Destructive) { deleting = false; onDelete() }
        ),
        onDismiss = { deleting = false }
    )
}

@Composable
private fun DiaryCard(mood: String, who: String, text: String) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.surface).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("$mood $who", fontWeight = FontWeight.SemiBold, color = LovePink)
        Text(text, fontSize = 16.sp, lineHeight = 26.sp, color = colors.onSurface)
    }
}

/** 整页编辑：发说说（不带心情）和写日记（带心情）共用。 */
@Composable
fun LoveEditor(
    title: String,
    withMood: Boolean,
    initialText: String = "",
    initialMood: String = "",
    onCancel: () -> Unit,
    onDone: (String, String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var text by rememberSaveable { mutableStateOf(initialText) }
    var mood by rememberSaveable { mutableStateOf(initialMood) }
    var leaving by remember { mutableStateOf(false) }
    val ready = text.isNotBlank() && (!withMood || mood.isNotBlank())
    fun cancel() {
        if (text == initialText && mood == initialMood) {
            onCancel()
        } else {
            leaving = true
        }
    }
    BackHandler { cancel() }
    Column(Modifier.fillMaxSize().background(colors.surface).statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 22.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("取消", color = LovePink, fontSize = 17.sp, modifier = Modifier.clickable { cancel() })
            Text(title, color = colors.onSurface, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).wrapContentWidth())
            Text(
                "完成", color = if (ready) LovePink else colors.onSurfaceVariant, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(enabled = ready) { onDone(text.trim(), mood) }
            )
        }
        if (withMood) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MOODS.forEach {
                Box(
                    Modifier.size(38.dp).clip(CircleShape)
                        .background(if (mood == it) LovePink.copy(alpha = 0.3f) else Color.Transparent)
                        .clickable { mood = it },
                    contentAlignment = Alignment.Center
                ) { Text(it, fontSize = 24.sp) }
            }
        }
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            textStyle = TextStyle(color = colors.onSurface, fontSize = 17.sp, lineHeight = 28.sp),
            cursorBrush = SolidColor(LovePink),
            modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 16.dp)
        )
    }
    if (leaving) AppleDialog(
        title = "放弃编辑？",
        actions = listOf(
            AppleAction("继续写") { leaving = false },
            AppleAction("放弃", AppleAction.Style.Destructive) { leaving = false; onCancel() }
        ),
        onDismiss = { leaving = false }
    )
}
