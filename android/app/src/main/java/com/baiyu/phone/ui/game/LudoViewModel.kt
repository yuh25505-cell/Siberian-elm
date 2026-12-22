package com.baiyu.phone.ui.game

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.game.LudoBankStore
import com.baiyu.phone.data.game.LudoQuestion
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

internal const val LUDO_END = 41

/** 网页版“默认题库”：前一组双方都答，后一组一人答、对方评价。 */
private val defaultBank = listOf(
    "如果我们一起去旅行，你最想去哪里，为什么？",
    "你认为一段完美的关系中，最不可或缺的三个要素是什么？",
    "分享一件最近因为我而让你感到心动或开心的小事。",
    "回忆一下，我们第一次见面时，你对我的第一印象是什么？",
    "如果我们可以一起学习一项新技能，你希望是什么？",
    "描述一个你最希望和我一起度过的完美周末。",
    "你觉得我们之间最有默契的一件事是什么？",
    "如果用一种动物来形容我，你觉得是什么？为什么？",
    "在未来的一年里，你最想和我一起完成的一件事是什么？",
    "分享一部你最近很喜欢、并且想推荐给我一起看的电影或剧。",
    "我们下次约会，你希望穿什么风格的衣服？",
).map { LudoQuestion(it, true) } + listOf(
    "描述一下我最让你心动的一个瞬间。",
    "诚实地说，我做的哪件事曾经让你偷偷生过气？",
    "如果我有一种超能力，你希望是什么？",
    "给我三个最贴切的标签。",
    "在你心里，我的形象和你的理想型有多接近？",
    "分享一个你觉得我可能不知道的，关于你的小秘密。",
    "如果我们的故事是一首歌，你觉得歌名应该叫什么？",
    "说一件你觉得我做得比你好/更擅长的事情。",
    "如果可以回到我们认识的任意一天，你会选择哪一天，想做什么？",
    "用三个词来形容你眼中的我们的关系。",
).map { LudoQuestion(it, false) }

/** 一局“心动飞行棋”。和网页版一样不保存对局。 */
class LudoViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as BaiyuApp
    private val client = ChatClient()
    private var job: Job? = null
    private var rerollJob: Job? = null
    private var answer: CompletableDeferred<String>? = null
    private var cells by mutableStateOf(emptyMap<Int, LudoQuestion>())
    /** 记录里哪几行是角色说的话：行号 → 原话。 */
    private val speeches = mutableStateMapOf<Int, String>()

    var screen by mutableStateOf("hall")
    /** 开局用的题库编号，空字符串是自带的默认题库。 */
    var bankId by mutableStateOf("")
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
    /** 正在换说法的是第几行，null 表示没有。 */
    var rerolling by mutableStateOf<Int?>(null)
        private set
    /** 正在等我输入时的提示，null 表示不用输入。 */
    var asking by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
    val log = mutableStateListOf<String>()

    fun hasQuestion(index: Int) = index in cells

    fun canReroll(index: Int) = index in speeches

    fun start(c: CharacterEntity?) {
        if (c == null) {
            message = "请选择一位玩伴"
            return
        }
        job?.cancel()
        stopReroll()
        speeches.clear()
        who = c
        mine = -1
        his = -1
        winner = null
        asking = null
        busy = false
        val pool = LudoBankStore.get(app).load().firstOrNull { it.id == bankId }?.questions ?: defaultBank
        // 题目随机放到第 2 格到终点之间
        cells = (1..LUDO_END).shuffled().zip(pool).toMap()
        myTurn = kotlin.random.Random.nextBoolean()
        log.clear()
        log.add("游戏开始！掷出6点即可起飞。")
        screen = "play"
        if (!myTurn) play(false)
    }

    fun roll() {
        if (myTurn && !busy && winner == null) play(true)
    }

    fun submit(text: String) {
        answer?.complete(text)
    }

    /** 让角色把某一句换个说法，失败时保留原话。 */
    fun reroll(index: Int) {
        val old = speeches[index] ?: return
        val c = who ?: return
        if (rerolling != null) return
        rerolling = index
        rerollJob = viewModelScope.launch {
            val speech = ask("你之前说了：“$old”。请换一种说法，但表达类似的情绪或意思。")
            if (speech.isNotBlank()) {
                log[index] = "${c.name}：$speech"
                speeches[index] = speech
            }
            rerolling = null
        }
    }

    private fun stopReroll() {
        rerollJob?.cancel()
        rerolling = null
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
        if (next >= LUDO_END) {
            set(me, LUDO_END)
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
        val question = cells[next]
        if (question != null) {
            quiz(me, question)
            myTurn = !me
        } else if (dice == 6) {
            if (!me) say("你掷出了6点，可以再行动一次！")
        } else {
            myTurn = !me
        }
    }

    private suspend fun quiz(me: Boolean, q: LudoQuestion) {
        log.add("【${if (q.both) "共同回答" else "一人回答，一人评价"}】抽到的问题是：“${q.text}”")
        val reply = "现在请根据你的人设，详细回答这个问题：“${q.text}”"
        val first = if (me) input("轮到你回答问题") else say(reply)
        delay(1500)
        if (q.both) {
            if (me) say(reply) else input("轮到你回答问题")
        } else if (me) {
            say("对于问题“${q.text}”，对方的回答是：“$first”。现在请你以你的角色身份，对这个回答详细地发表一下看法或感受。")
        } else {
            input("说说你对Ta回答的看法")
        }
        log.add("本轮问答结束，游戏继续！")
    }

    private suspend fun input(hint: String): String {
        val waiting = CompletableDeferred<String>()
        answer = waiting
        asking = hint
        val text = waiting.await()
        asking = null
        log.add("你：$text")
        return text
    }

    private fun set(me: Boolean, value: Int) {
        if (me) mine = value else his = value
    }

    /** 角色说一句话并记进记录里。 */
    private suspend fun say(event: String): String {
        val c = who ?: return ""
        val speech = ask(event)
        if (speech.isNotBlank()) {
            log.add("${c.name}：$speech")
            speeches[log.lastIndex] = speech
        }
        return speech
    }

    private suspend fun ask(event: String): String {
        val c = who ?: return ""
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) return ""
        val prompt = "# 角色扮演指令\n你正在和你的伴侣(你)玩一场心动的线上飞行棋游戏。\n你的名字是\"${c.name}\"，你的人设是：${c.aiPersona}\n" +
            "你的回复必须完全符合你的人设，自然地表达你的情绪。\n\n# 游戏当前状态\n- 你的棋子位置: $his\n- 对方的棋子位置: $mine\n\n" +
            "# 刚刚发生的事件\n$event\n\n# 你的任务\n根据以上所有信息，生成一段符合你人设的回应。可以包含动作、心理活动和对话。\n\n" +
            "# 输出格式\n你的回复【必须且只能】是一个严格的JSON对象: {\"speech\": \"你的回应...\"}"
        return try {
            val raw = client.complete(cfg, prompt, listOf("user" to "请开始你的行动。"))
            JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1)).optString("speech")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = "出错了：${e.message}"
            ""
        }
    }

    fun quit() {
        job?.cancel()
        stopReroll()
        busy = false
        asking = null
        screen = "hall"
    }
}
