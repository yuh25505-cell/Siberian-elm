package com.baiyu.phone.ui.lovers

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.lovers.Comment
import com.baiyu.phone.data.lovers.Diary
import com.baiyu.phone.data.lovers.Letter
import com.baiyu.phone.data.lovers.LoversStore
import com.baiyu.phone.data.lovers.Moment
import com.baiyu.phone.data.lovers.Question
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.domain.lovers.LoversRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

val LovePink = Color(0xFFFF4F79)

/** 在一起第几天；没记第一天返回 null。 */
fun loveDays(start: String): Long? =
    runCatching { abs(ChronoUnit.DAYS.between(LocalDate.parse(start), LocalDate.now())) + 1 }.getOrNull()

/** 恋人空间：先选人，再进两个人的空间。页面在这里切换。 */
@Composable
fun LoversScreen() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { LoversStore.get(app) }
    val spaces by store.spaces.collectAsStateWithLifecycle()
    val characters by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val singles = characters.filter { !it.isGroup }
    var current by rememberSaveable { mutableStateOf<String?>(null) }
    var opening by remember { mutableStateOf<CharacterEntity?>(null) }

    val chosen = singles.firstOrNull { it.id == current }
    val space = current?.let { spaces[it] }
    if (chosen != null && space != null) {
        BackHandler { current = null }
        LoveSpacePage(chosen, store)
    } else {
        val colors = MaterialTheme.colorScheme
        Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().padding(horizontal = 16.dp)) {
            Text("情侣空间", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, modifier = Modifier.padding(vertical = 12.dp))
            if (singles.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("还没有角色", color = colors.onSurfaceVariant)
                }
            } else LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(singles, key = { it.id }) { c ->
                    val s = spaces[c.id]
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.surface)
                            .clickable { if (s == null) { opening = c } else { current = c.id } }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(c.avatarPath, c.name, 52.dp)
                        Text(c.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, modifier = Modifier.weight(1f).padding(start = 14.dp))
                        if (s == null) Text("开启", color = LovePink, fontWeight = FontWeight.SemiBold)
                        else Text(loveDays(s.start)?.let { "♥ $it 天" } ?: "♥", color = LovePink, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    opening?.let { c ->
        AppleDialog(
            title = "和“${c.name}”开启情侣空间？",
            actions = listOf(
                AppleAction("取消") { opening = null },
                AppleAction("开启", AppleAction.Style.Bold) { store.open(c.id); current = c.id; opening = null }
            ),
            onDismiss = { opening = null }
        )
    }
}

@Composable
private fun LoveSpacePage(c: CharacterEntity, store: LoversStore) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val spaces by store.spaces.collectAsStateWithLifecycle()
    val space = spaces[c.id] ?: return
    val scope = rememberCoroutineScope()
    val runner = remember { LoversRunner(ChatClient()) }
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f

    var tab by rememberSaveable { mutableStateOf(0) }
    var focusing by rememberSaveable { mutableStateOf(false) }
    var readingId by rememberSaveable { mutableStateOf<String?>(null) }
    var writingTo by rememberSaveable { mutableStateOf<String?>(null) }
    var posting by rememberSaveable { mutableStateOf(false) }
    var diaryDay by rememberSaveable { mutableStateOf<String?>(null) }
    var diaryEditing by rememberSaveable { mutableStateOf(false) }
    var commenting by remember { mutableStateOf<Moment?>(null) }
    var removing by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var asking by remember { mutableStateOf(false) }
    var dating by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    fun call(tip: String, block: suspend (ApiConfig) -> Unit) {
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) {
            message = "请先配置接口"
            return
        }
        busy = tip
        scope.launch {
            try {
                block(cfg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "失败了：${e.message}"
            } finally {
                busy = null
            }
        }
    }

    fun askReply(letter: Letter) = call("对方正在回信…") { cfg ->
        val text = runner.replyLetter(cfg, c, letter.text)
        store.update(c.id) { it.copy(letters = listOf(Letter(newId(), false, text, System.currentTimeMillis(), letter.id)) + it.letters) }
    }

    fun askAnswer(q: Question) = call("对方正在回答…") { cfg ->
        val text = runner.answer(cfg, c, q.text)
        store.update(c.id) { s -> s.copy(questions = s.questions.map { if (it.id == q.id) it.copy(answer = text) else it }) }
    }

    fun addComment(momentId: String, comment: Comment) = store.update(c.id) { s ->
        s.copy(moments = s.moments.map { if (it.id == momentId) it.copy(comments = it.comments + comment) else it })
    }

    fun askComment(m: Moment) = call("对方正在评论…") { cfg ->
        addComment(m.id, Comment(newId(), false, runner.comment(cfg, c, m.text)))
    }

    fun askDiary(day: String, diary: Diary) = call("对方正在写日记…") { cfg ->
        val (mood, text) = runner.diary(cfg, c, day, diary.mood, diary.text)
        store.update(c.id) { s ->
            val now = s.diaries[day] ?: diary
            s.copy(diaries = s.diaries + (day to now.copy(theirMood = mood, theirText = text)))
        }
    }

    fun openDay(day: String) {
        diaryDay = day
        diaryEditing = day !in space.diaries
    }

    val reading = space.letters.firstOrNull { it.id == readingId }
    val day = diaryDay
    if (focusing) {
        BackHandler { focusing = false }
        PomodoroPage(c, store)
    } else if (writingTo != null) {
        LetterEditor(c.name, onCancel = { writingTo = null }) { text ->
            val letter = Letter(newId(), true, text, System.currentTimeMillis(), writingTo.orEmpty())
            store.update(c.id) { it.copy(letters = listOf(letter) + it.letters) }
            writingTo = null
            readingId = null
            askReply(letter)
        }
    } else if (posting) {
        LoveEditor("发说说", withMood = false, onCancel = { posting = false }) { text, _ ->
            val m = Moment(newId(), true, text, System.currentTimeMillis())
            store.update(c.id) { it.copy(moments = listOf(m) + it.moments) }
            posting = false
            askComment(m)
        }
    } else if (day != null) {
        val old = space.diaries[day]
        if (diaryEditing || old == null) {
            LoveEditor(
                day, withMood = true, initialText = old?.text.orEmpty(), initialMood = old?.mood.orEmpty(),
                onCancel = { if (old == null) { diaryDay = null } else { diaryEditing = false } }
            ) { text, mood ->
                val next = old?.copy(mood = mood, text = text) ?: Diary(mood, text)
                store.update(c.id) { it.copy(diaries = it.diaries + (day to next)) }
                diaryEditing = false
                if (next.theirText.isBlank()) askDiary(day, next)
            }
        } else {
            BackHandler { diaryDay = null }
            DiaryPage(
                day, old, c.name,
                onEdit = { diaryEditing = true },
                onAsk = { askDiary(day, old) },
                onDelete = {
                    diaryDay = null
                    store.update(c.id) { it.copy(diaries = it.diaries - day) }
                }
            )
        }
    } else if (reading != null) {
        BackHandler { readingId = null }
        LetterPage(
            letter = reading,
            name = c.name,
            answered = space.letters.any { it.replyTo == reading.id },
            onReply = { writingTo = reading.id },
            onAskReply = { askReply(reading) },
            onDelete = {
                store.update(c.id) { s -> s.copy(letters = s.letters.filterNot { it.id == reading.id }) }
                readingId = null
            }
        )
    } else {
        val top = if (dark) listOf(Color(0xFF4A1F33), colors.background) else listOf(Color(0xFFFFD3DF), colors.background)
        Box(Modifier.fillMaxSize().background(colors.background)) {
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier.fillMaxWidth().background(Brush.verticalGradient(top)).statusBarsPadding().padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LoveAvatars(c)
                    Text(
                        loveDays(space.start)?.let { "$it 天" } ?: "记录第一天",
                        fontSize = if (space.start.isBlank()) 22.sp else 44.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground,
                        modifier = Modifier.clickable { dating = true }.padding(top = 10.dp)
                    )
                    Text(
                        "🍅 番茄钟", color = LovePink, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(50)).background(colors.surface)
                            .clickable { focusing = true }.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
                LoveTabs(tab) { tab = it }
                when (tab) {
                    0 -> MomentList(
                        space.moments, c.name,
                        onAsk = { askComment(it) },
                        onComment = { commenting = it },
                        onDelete = { m ->
                            removing = "删除这条说说？" to {
                                store.update(c.id) { s -> s.copy(moments = s.moments.filterNot { it.id == m.id }) }
                            }
                        },
                        onDeleteComment = { m, cm ->
                            removing = "删除这条评论？" to {
                                store.update(c.id) { s ->
                                    s.copy(moments = s.moments.map { x ->
                                        if (x.id == m.id) x.copy(comments = x.comments.filterNot { it.id == cm.id }) else x
                                    })
                                }
                            }
                        }
                    )
                    1 -> LetterList(space.letters, c.name) { readingId = it.id }
                    2 -> QuestionList(
                        space.questions,
                        onAsk = { askAnswer(it) },
                        onDelete = { q ->
                            removing = "删除这个问题？" to {
                                store.update(c.id) { s -> s.copy(questions = s.questions.filterNot { it.id == q.id }) }
                            }
                        }
                    )
                    else -> DiaryCalendar(space.diaries) { openDay(it) }
                }
            }
            Text(
                listOf("发说说", "写信", "提问", "写日记")[tab],
                color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp)
                    .clip(RoundedCornerShape(50)).background(LovePink)
                    .clickable {
                        when (tab) {
                            0 -> { posting = true }
                            1 -> { writingTo = "" }
                            2 -> { asking = true }
                            else -> openDay(LocalDate.now().toString())
                        }
                    }
                    .padding(horizontal = 36.dp, vertical = 13.dp)
            )
        }
    }

    if (dating) AppleInputDialog(
        title = "在一起的第一天", initial = space.start.ifBlank { LocalDate.now().toString() }, confirmText = "保存",
        onConfirm = { v ->
            dating = false
            val first = v.trim()
            if (runCatching { LocalDate.parse(first) }.isSuccess) {
                store.update(c.id) { it.copy(start = first) }
            } else {
                message = "日期要写成 2026-01-31 这样"
            }
        },
        onDismiss = { dating = false }
    )
    if (asking) AppleInputDialog(
        title = "问${c.name}一个问题", initial = "", confirmText = "发送",
        onConfirm = { v ->
            asking = false
            if (v.isNotBlank()) {
                val q = Question(newId(), v.trim(), "", System.currentTimeMillis())
                store.update(c.id) { it.copy(questions = listOf(q) + it.questions) }
                askAnswer(q)
            }
        },
        onDismiss = { asking = false }
    )
    commenting?.let { m ->
        AppleInputDialog(
            title = "评论", initial = "", confirmText = "发送",
            onConfirm = { v ->
                commenting = null
                if (v.isNotBlank()) addComment(m.id, Comment(newId(), true, v.trim()))
            },
            onDismiss = { commenting = null }
        )
    }
    removing?.let { (title, action) ->
        AppleDialog(
            title = title,
            actions = listOf(
                AppleAction("取消") { removing = null },
                AppleAction("删除", AppleAction.Style.Destructive) { action(); removing = null }
            ),
            onDismiss = { removing = null }
        )
    }
    busy?.let { AppleProgressDialog(it) }
    message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }), onDismiss = { message = null })
    }
}
