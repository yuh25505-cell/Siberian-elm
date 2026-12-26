package com.baiyu.phone.ui.lovers

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.lovers.Focus
import com.baiyu.phone.data.lovers.LoversStore
import com.baiyu.phone.domain.lovers.LoversRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.service.PomodoroAlarm
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 正在进行的专注。放在页面外面，离开页面再回来还在计时。 */
private class Running(
    private val app: Context,
    val cid: String,
    val task: String,
    val minutes: Int,
    val countdown: Boolean,
    val every: Int
) {
    val startedAt = System.currentTimeMillis()
    var paused by mutableStateOf(false)
        private set
    private var banked = 0L
    private var since = SystemClock.elapsedRealtime()
    val lines = mutableStateListOf<String>()
    val breaks = mutableStateListOf<String>()
    var greeted = false
    var spoken = 0L
    var music by mutableStateOf(false)
        private set
    private var player: MediaPlayer? = null
    private var ready = false

    init {
        remind()
    }

    private fun remind() {
        val left = minutes * 60_000L - seconds() * 1000
        if (countdown && left > 0) PomodoroAlarm.schedule(app, left, task)
    }

    fun play(uri: Uri) {
        stopMusic()
        val p = MediaPlayer()
        try {
            p.setDataSource(app, uri)
            p.isLooping = true
            p.setVolume(0.5f, 0.5f)
            p.setOnPreparedListener {
                ready = true
                if (!paused) it.start()
            }
            p.setOnErrorListener { _, _, _ -> stopMusic(); true }
            p.prepareAsync()
            player = p
            PomodoroAlarm.onRing = { stopMusic() }
            music = true
        } catch (_: Exception) {
            p.release()
        }
    }

    fun cancelReminder() = PomodoroAlarm.cancel(app)

    fun stopMusic() {
        player?.release()
        player = null
        ready = false
        music = false
    }

    fun seconds(): Long = (banked + if (paused) 0L else SystemClock.elapsedRealtime() - since) / 1000

    fun toggle() {
        if (paused) since = SystemClock.elapsedRealtime() else banked += SystemClock.elapsedRealtime() - since
        paused = !paused
        if (paused) PomodoroAlarm.cancel(app) else remind()
        if (ready) {
            if (paused) player?.pause() else player?.start()
        }
    }
}

private object Pomodoro {
    var running by mutableStateOf<Running?>(null)

    fun finish(store: LoversStore) {
        val r = running ?: return
        running = null
        val total = r.minutes * 60L
        val done = !r.countdown || r.seconds() >= total
        val secs = if (r.countdown) minOf(r.seconds(), total) else r.seconds()
        r.stopMusic()
        // 到点结束的保留提醒，让它照常弹出
        if (!done) r.cancelReminder()
        val record = Focus(newId(), r.task, r.startedAt, secs, done, r.lines.toList(), r.breaks.toList())
        store.update(r.cid) { it.copy(focuses = listOf(record) + it.focuses) }
    }
}

private fun clock(s: Long) =
    if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PomodoroPage(c: CharacterEntity, store: LoversStore) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val spaces by store.spaces.collectAsStateWithLifecycle()
    val records = spaces[c.id]?.focuses.orEmpty()
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val runner = remember { LoversRunner(ChatClient()) }
    val format = remember { SimpleDateFormat("M月d日 HH:mm", Locale.CHINA) }

    var task by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf(25) }
    var countdown by remember { mutableStateOf(true) }
    var every by remember { mutableStateOf(10) }
    var seconds by remember { mutableStateOf(0L) }
    var stopping by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var viewing by remember { mutableStateOf<Focus?>(null) }
    var deleting by remember { mutableStateOf<Focus?>(null) }
    var choosingMusic by remember { mutableStateOf(false) }
    var linking by remember { mutableStateOf(false) }
    var said by remember { mutableStateOf("") }
    var replying by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { Pomodoro.running?.play(it) }
    }

    val run = Pomodoro.running?.takeIf { it.cid == c.id }

    fun talk(r: Running, scene: String) {
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) return
        scope.launch {
            try {
                r.lines.add(runner.focus(cfg, c, r.task, scene))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                r.lines.add("没有回应：${e.message}")
            }
        }
    }

    fun chat(r: Running) {
        val text = said.trim()
        val cfg = app.apiSettings.config.value
        if (text.isEmpty() || replying || !cfg.ready) return
        said = ""
        r.breaks.add("我：$text")
        replying = true
        scope.launch {
            try {
                r.breaks.add("${c.name}：" + runner.rest(cfg, c, r.task, r.breaks.toList()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                r.breaks.add("没有回应：${e.message}")
            } finally {
                replying = false
            }
        }
    }

    LaunchedEffect(run) {
        val r = run ?: return@LaunchedEffect
        if (!r.greeted) {
            r.greeted = true
            talk(r, "刚刚开始")
        }
        while (true) {
            seconds = r.seconds()
            if (r.countdown && seconds >= r.minutes * 60L) {
                Pomodoro.finish(store)
                notice = "专注完成！" to "恭喜你完成了一次专注时光，休息一下吧！"
                break
            }
            if (r.every > 0 && !r.paused) {
                val n = seconds / (r.every * 60L)
                if (n > r.spoken) {
                    r.spoken = n
                    talk(r, "已经专注了${seconds / 60}分钟")
                }
            }
            delay(500)
        }
    }

    if (run != null) {
        Column(
            Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding().imePadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(run.task, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground, textAlign = TextAlign.Center)
            val shownClock = clock(if (run.countdown) (run.minutes * 60L - seconds).coerceAtLeast(0) else seconds)
            if (run.paused) {
                Text(shownClock, fontSize = 40.sp, fontWeight = FontWeight.Light, color = colors.onBackground, modifier = Modifier.padding(top = 12.dp))
            } else Box(Modifier.padding(top = 32.dp).size(260.dp), contentAlignment = Alignment.Center) {
                val part = if (run.countdown) 1f - seconds / (run.minutes * 60f) else (seconds % 60) / 60f
                val track = colors.surface
                Canvas(Modifier.fillMaxSize()) {
                    val line = Stroke(14.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(track, 0f, 360f, false, style = line)
                    drawArc(LovePink, -90f, 360f * part.coerceIn(0f, 1f), false, style = line)
                }
                Text(
                    shownClock,
                    fontSize = 56.sp, fontWeight = FontWeight.Light, color = colors.onBackground
                )
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(vertical = 20.dp), reverseLayout = true, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items((if (run.paused) run.breaks else run.lines).toList().asReversed()) {
                    Text(
                        it, color = colors.onSurface,
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(colors.surface).padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
            if (run.paused) Row(
                Modifier.fillMaxWidth().padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BasicTextField(
                    value = said, onValueChange = { said = it }, singleLine = true,
                    textStyle = TextStyle(color = colors.onSurface, fontSize = 16.sp),
                    cursorBrush = SolidColor(LovePink),
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).background(colors.surface).padding(horizontal = 16.dp, vertical = 11.dp),
                    decorationBox = { field ->
                        Box {
                            if (said.isEmpty()) Text("休息聊天", color = colors.onSurfaceVariant, fontSize = 16.sp)
                            field()
                        }
                    }
                )
                Pill(if (replying) "…" else "发送", true) { chat(run) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Pill("♫", run.music) { choosingMusic = true }
                Pill(if (run.paused) "继续" else "暂停", false) { run.toggle() }
                Pill("结束", true) { stopping = true }
            }
        }
    } else {
        LazyColumn(
            Modifier.fillMaxSize().background(colors.background).statusBarsPadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
        ) {
            item { Text("番茄钟", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = colors.onBackground) }
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.surface).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BasicTextField(
                        value = task, onValueChange = { task = it }, singleLine = true,
                        textStyle = TextStyle(color = colors.onSurface, fontSize = 18.sp, textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(LovePink),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { field ->
                            Box(contentAlignment = Alignment.Center) {
                                if (task.isEmpty()) Text("专注任务", color = colors.onSurfaceVariant, fontSize = 18.sp)
                                field()
                            }
                        }
                    )
                    Segments(listOf("倒计时", "正计时"), if (countdown) 0 else 1) { countdown = it == 0 }
                    if (countdown) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Pill("−", false) { minutes = (minutes - 5).coerceAtLeast(5) }
                        Text("$minutes 分钟", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        Pill("+", false) { minutes = (minutes + 5).coerceAtMost(180) }
                    }
                    val gaps = listOf(0, 5, 10, 15)
                    Segments(listOf("不打扰", "5分钟", "10分钟", "15分钟"), gaps.indexOf(every)) { every = gaps[it] }
                    Pill("开始专注", true) {
                        if (task.isBlank()) {
                            notice = "请输入一个专注任务！" to null
                        } else {
                            Pomodoro.finish(store)
                            seconds = 0
                            Pomodoro.running = Running(app, c.id, task.trim(), minutes, countdown, every)
                        }
                    }
                }
            }
            items(records, key = { it.id }) { f ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.surface)
                        .combinedClickable(onClick = { viewing = f }, onLongClick = { deleting = f }).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(f.task, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        Text(format.format(Date(f.time)), fontSize = 12.sp, color = colors.onSurfaceVariant)
                    }
                    Text(clock(f.seconds), color = if (f.done) LovePink else colors.onSurfaceVariant, fontSize = 20.sp)
                }
            }
        }
    }

    if (choosingMusic) AppleDialog(
        title = "背景音乐",
        onDismiss = { choosingMusic = false },
        actions = listOf(
            AppleAction("从手机选择") { choosingMusic = false; picker.launch("audio/*") },
            AppleAction("使用网络链接") { choosingMusic = false; linking = true },
            AppleAction("关闭音乐", AppleAction.Style.Destructive) { choosingMusic = false; run?.stopMusic() },
            AppleAction("取消", AppleAction.Style.Bold) { choosingMusic = false }
        )
    )
    if (linking) AppleInputDialog(
        title = "音乐链接", initial = "", confirmText = "播放",
        onConfirm = { v ->
            linking = false
            if (v.trim().startsWith("http")) run?.play(Uri.parse(v.trim()))
        },
        onDismiss = { linking = false }
    )
    if (stopping) AppleDialog(
        title = "结束本次专注？",
        onDismiss = { stopping = false },
        actions = listOf(
            AppleAction("取消") { stopping = false },
            AppleAction("结束", AppleAction.Style.Destructive) {
                stopping = false
                Pomodoro.finish(store)
                notice = "专注结束" to "你中断了本次专注。"
            }
        )
    )
    notice?.let { (title, text) ->
        AppleDialog(
            title = title,
            message = text,
            onDismiss = { notice = null },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null })
        )
    }
    viewing?.let { f ->
        AppleDialog(
            title = f.task,
            message = (f.lines + if (f.breaks.isEmpty()) emptyList() else listOf("—— 休息聊天 ——") + f.breaks)
                .joinToString("\n\n").ifBlank { "没有对话" },
            onDismiss = { viewing = null },
            actions = listOf(AppleAction("关闭", AppleAction.Style.Bold) { viewing = null })
        )
    }
    deleting?.let { f ->
        AppleDialog(
            title = "删除这条记录？",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.update(c.id) { s -> s.copy(focuses = s.focuses.filterNot { it.id == f.id }) }
                    deleting = null
                }
            )
        )
    }
}

@Composable
private fun Pill(text: String, filled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
        color = if (filled) Color.White else LovePink,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (filled) LovePink else colors.background)
            .clickable(onClick = onClick).padding(horizontal = 26.dp, vertical = 11.dp)
    )
}

@Composable
private fun Segments(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(colors.background).padding(3.dp)) {
        labels.forEachIndexed { i, label ->
            Text(
                label, fontSize = 14.sp, textAlign = TextAlign.Center,
                color = if (i == selected) Color.White else colors.onSurface,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                    .background(if (i == selected) LovePink else Color.Transparent)
                    .clickable { onSelect(i) }.padding(vertical = 7.dp)
            )
        }
    }
}
