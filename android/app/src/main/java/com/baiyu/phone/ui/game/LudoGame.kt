package com.baiyu.phone.ui.game

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private val Pink = Color(0xFFFF375F)
private val Blue = Color(0xFF0A84FF)
private const val END = 41

/** 一局“心动飞行棋”。和网页版一样不保存对局。 */
class LudoViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as BaiyuApp
    private val client = ChatClient()
    private var job: Job? = null

    var screen by mutableStateOf("hall")
    var who by mutableStateOf<CharacterEntity?>(null)
        private set
    var mine by mutableStateOf(-1)
        private set
    var his by mutableStateOf(-1)
        private set
    var myTurn by mutableStateOf(true)
        private set
    var busy by mutableStateOf(false)
        private set
    var winner by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
    val log = mutableStateListOf<String>()

    fun start(c: CharacterEntity?) {
        if (c == null) {
            message = "请选择一位玩伴"
            return
        }
        job?.cancel()
        who = c
        mine = -1
        his = -1
        winner = null
        busy = false
        myTurn = kotlin.random.Random.nextBoolean()
        log.clear()
        log.add("游戏开始！掷出6点即可起飞。")
        screen = "play"
        if (!myTurn) play(false)
    }

    fun roll() {
        if (myTurn && !busy && winner == null) play(true)
    }

    private fun play(userFirst: Boolean) {
        busy = true
        job = viewModelScope.launch {
            if (userFirst) move(true)
            while (!myTurn && winner == null) move(false)
            busy = false
        }
    }

    private suspend fun move(me: Boolean) {
        val c = who ?: return
        val name = if (me) "你" else c.name
        if (!me) delay(1500)
        val pos = if (me) mine else his
        val dice = when {
            pos >= 0 -> (1..6).random()
            kotlin.random.Random.nextBoolean() -> 6
            else -> (1..5).random()
        }
        log.add("$name 掷出了 $dice 点！")
        if (pos < 0) {
            if (dice == 6) {
                set(me, 0)
                log.add("$name 的棋子起飞了！")
                if (!me) say("你掷出了6点，可以再行动一次！")
            } else {
                myTurn = !me
            }
            return
        }
        val next = pos + dice
        if (next >= END) {
            set(me, END)
            winner = name
            log.add("🎉 $name 到达了终点！")
            say(if (me) "你赢得了这场游戏！" else "我赢得了这场游戏！")
            return
        }
        set(me, next)
        if (next == (if (me) his else mine)) {
            set(!me, -1)
            log.add("💥 $name 踩中了 ${if (me) c.name else "你"}！")
            say(if (me) "你刚刚把我踢回了起点！" else "我刚刚把你的棋子踢回了起点！")
        }
        if (dice == 6) {
            if (!me) say("你掷出了6点，可以再行动一次！")
        } else {
            myTurn = !me
        }
    }

    private fun set(me: Boolean, value: Int) {
        if (me) mine = value else his = value
    }

    private suspend fun say(event: String) {
        val c = who ?: return
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) return
        val prompt = "# 角色扮演指令\n你正在和你的伴侣(你)玩一场心动的线上飞行棋游戏。\n你的名字是\"${c.name}\"，你的人设是：${c.aiPersona}\n" +
            "你的回复必须完全符合你的人设，自然地表达你的情绪。\n\n# 游戏当前状态\n- 你的棋子位置: $his\n- 对方的棋子位置: $mine\n\n" +
            "# 刚刚发生的事件\n$event\n\n# 你的任务\n根据以上所有信息，生成一段符合你人设的回应。可以包含动作、心理活动和对话。\n\n" +
            "# 输出格式\n你的回复【必须且只能】是一个严格的JSON对象: {\"speech\": \"你的回应...\"}"
        try {
            val raw = client.complete(cfg, prompt, listOf("user" to "请开始你的行动。"))
            val speech = JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1)).optString("speech")
            if (speech.isNotBlank()) log.add("${c.name}：$speech")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = "出错了：${e.message}"
        }
    }

    fun quit() {
        job?.cancel()
        busy = false
        screen = "hall"
    }
}

@Composable
internal fun LudoScreen(vm: LudoViewModel) {
    if (vm.screen == "play") LudoPlay(vm) else LudoSetup(vm)
}

@Composable
private fun LudoSetup(vm: LudoViewModel) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val singles = all.filter { !it.isGroup }
    var picked by remember { mutableStateOf("") }
    val who = singles.firstOrNull { it.id == picked } ?: singles.firstOrNull()

    BackHandler { vm.quit() }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
    ) {
        Text("🎲", fontSize = 72.sp)
        Text("心动飞行棋", color = MaterialTheme.colorScheme.onBackground, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            singles.forEach { c ->
                Column(Modifier.width(68.dp).clickable { picked = c.id }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.border(3.dp, if (who?.id == c.id) Pink else Color.Transparent, CircleShape).padding(5.dp)) {
                        Avatar(c.avatarPath, c.name, 54.dp)
                    }
                    Text(c.name, color = MaterialTheme.colorScheme.onBackground, fontSize = 12.sp, maxLines = 1)
                }
            }
        }
        if (singles.isEmpty()) Text("还没有角色", color = MaterialTheme.colorScheme.onSurfaceVariant)
        LudoButton("开始", true) { vm.start(who) }
    }
}

@Composable
private fun LudoPlay(vm: LudoViewModel) {
    val who = vm.who ?: return
    var leaving by remember { mutableStateOf(false) }
    val list = rememberLazyListState()

    BackHandler { if (vm.winner != null) vm.quit() else leaving = true }
    LaunchedEffect(vm.log.size) { if (vm.log.isNotEmpty()) list.animateScrollToItem(vm.log.lastIndex) }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // 蛇形棋盘：横排走到头，下一行掉头
            (0..END).chunked(7).forEachIndexed { row, cells ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (if (row % 2 == 0) cells else cells.reversed()).forEach { i ->
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (i == END) Pink.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center,
                        ) {
                            val here = (if (vm.mine == i) "🔵" else "") + (if (vm.his == i) "🔴" else "")
                            Text(here.ifEmpty { if (i == END) "🏁" else "" }, fontSize = if (vm.mine == i && vm.his == i) 12.sp else 20.sp)
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Text("🔵 你${if (vm.mine < 0) " · 待起飞" else ""}", color = Blue, fontWeight = FontWeight.SemiBold)
            Text("🔴 ${who.name}${if (vm.his < 0) " · 待起飞" else ""}", color = Pink, fontWeight = FontWeight.SemiBold)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vm.log) { line ->
                Text(
                    line,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface).padding(12.dp),
                )
            }
        }
        when {
            vm.winner != null -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LudoButton("返回大厅", true) { vm.quit() }
                LudoButton("再来一局", true) { vm.start(who) }
            }
            else -> LudoButton(if (vm.myTurn && !vm.busy) "🎲 掷骰子" else "请稍候…", vm.myTurn && !vm.busy) { vm.roll() }
        }
    }

    if (leaving) {
        AppleDialog(
            title = "退出这局游戏？",
            actions = listOf(
                AppleAction("取消") { leaving = false },
                AppleAction("退出", AppleAction.Style.Destructive) {
                    leaving = false
                    vm.quit()
                },
            ),
            onDismiss = { leaving = false },
        )
    }
}

@Composable
private fun LudoButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = Color.White,
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (enabled) Pink else Pink.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 32.dp, vertical = 13.dp),
    )
}
