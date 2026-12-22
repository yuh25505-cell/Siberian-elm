package com.baiyu.phone.ui.lovers

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.lovers.Letter
import com.baiyu.phone.data.lovers.Question
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun day(time: Long) = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.CHINA).format(Date(time))

@Composable
fun LoveAvatars(c: CharacterEntity) {
    val context = LocalContext.current
    val looks by LookStore.get(context).value.collectAsStateWithLifecycle()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Avatar(looks.picks[LookStore.myAvatar(c.id)].orEmpty(), c.myName.ifBlank { "我" }, 68.dp)
        Text("♥", fontSize = 26.sp, color = LovePink)
        Avatar(c.avatarPath, c.name, 68.dp)
    }
}

/** 苹果样式的分段切换。 */
@Composable
fun LoveTabs(selected: Int, onPick: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
            .clip(RoundedCornerShape(10.dp)).background(colors.onBackground.copy(alpha = 0.08f)).padding(2.dp)
    ) {
        listOf("说说", "情书", "问答", "心情", "分享").forEachIndexed { i, name ->
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                    .background(if (selected == i) colors.surface else Color.Transparent)
                    .clickable { onPick(i) }.padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            }
        }
    }
}

@Composable
fun LetterList(letters: List<Letter>, name: String, onOpen: (Letter) -> Unit) {
    val colors = MaterialTheme.colorScheme
    if (letters.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
            Text("还没有情书", color = colors.onSurfaceVariant)
        }
    } else LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(letters, key = { it.id }) { l ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 6.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 6.dp))
                    .background(colors.surface).clickable { onOpen(l) }.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(if (l.mine) "✉ 寄给$name" else "💌 ${name}寄来", fontWeight = FontWeight.SemiBold, color = LovePink)
                Text(l.text, maxLines = 2, overflow = TextOverflow.Ellipsis, color = colors.onSurface)
                Text(day(l.time), fontSize = 12.sp, color = colors.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuestionList(
    questions: List<Question>,
    onAsk: (Question) -> Unit,
    onDelete: (Question) -> Unit,
    onAnswer: (Question) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    if (questions.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
            Text("还没有问题", color = colors.onSurfaceVariant)
        }
    } else LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(questions, key = { it.id }) { q ->
            Column(
                Modifier.fillMaxWidth().combinedClickable(onClick = {}, onLongClick = { onDelete(q) }),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (q.mine) Bubble(q.text, LovePink, Color.White, Modifier.align(Alignment.End))
                else Bubble(q.text, colors.surface, colors.onSurface, Modifier.align(Alignment.Start))
                if (q.answer.isBlank()) {
                    Text(
                        if (q.mine) "请TA回答" else "回答", color = LovePink, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(if (q.mine) Alignment.Start else Alignment.End)
                            .clickable { if (q.mine) onAsk(q) else onAnswer(q) }.padding(6.dp)
                    )
                } else if (q.mine) Bubble(q.answer, colors.surface, colors.onSurface, Modifier.align(Alignment.Start))
                else Bubble(q.answer, LovePink, Color.White, Modifier.align(Alignment.End))
            }
        }
    }
}

@Composable
private fun Bubble(text: String, back: Color, ink: Color, modifier: Modifier) {
    Text(
        text, color = ink,
        modifier = modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(20.dp)).background(back)
            .padding(horizontal = 15.dp, vertical = 10.dp)
    )
}

/** 信纸页：看一封信。 */
@Composable
fun LetterPage(
    letter: Letter,
    name: String,
    answered: Boolean,
    onReply: () -> Unit,
    onAskReply: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var deleting by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        Column(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.surface)
                .verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(if (letter.mine) "亲爱的$name" else "亲爱的你", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            Text(letter.text, fontSize = 17.sp, lineHeight = 30.sp, color = colors.onSurface)
            Column(Modifier.align(Alignment.End), horizontalAlignment = Alignment.End) {
                Text(if (letter.mine) "我" else name, color = LovePink, fontWeight = FontWeight.SemiBold)
                Text(day(letter.time), fontSize = 12.sp, color = colors.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Text("删除", color = Color(0xFFFF3B30), modifier = Modifier.clickable { deleting = true }.padding(10.dp))
            if (!letter.mine) Text("回信", color = LovePink, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onReply).padding(10.dp))
            else if (!answered) Text("请TA回信", color = LovePink, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onAskReply).padding(10.dp))
        }
    }
    if (deleting) AppleDialog(
        title = "删除这封情书？",
        actions = listOf(
            AppleAction("取消") { deleting = false },
            AppleAction("删除", AppleAction.Style.Destructive) { deleting = false; onDelete() }
        ),
        onDismiss = { deleting = false }
    )
}

/** 整页写信。 */
@Composable
fun LetterEditor(name: String, onCancel: () -> Unit, onSend: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var text by rememberSaveable { mutableStateOf("") }
    var leaving by remember { mutableStateOf(false) }
    fun cancel() {
        if (text.isBlank()) {
            onCancel()
        } else {
            leaving = true
        }
    }
    BackHandler { cancel() }
    Column(Modifier.fillMaxSize().background(colors.surface).statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 22.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("取消", color = LovePink, fontSize = 17.sp, modifier = Modifier.clickable { cancel() })
            Text(
                "寄出", color = if (text.isBlank()) colors.onSurfaceVariant else LovePink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(enabled = text.isNotBlank()) { onSend(text.trim()) }
            )
        }
        Text("亲爱的$name", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            textStyle = TextStyle(color = colors.onSurface, fontSize = 17.sp, lineHeight = 30.sp),
            cursorBrush = SolidColor(LovePink),
            modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 16.dp)
        )
    }
    if (leaving) AppleDialog(
        title = "放弃这封信？",
        actions = listOf(
            AppleAction("继续写") { leaving = false },
            AppleAction("放弃", AppleAction.Style.Destructive) { leaving = false; onCancel() }
        ),
        onDismiss = { leaving = false }
    )
}
