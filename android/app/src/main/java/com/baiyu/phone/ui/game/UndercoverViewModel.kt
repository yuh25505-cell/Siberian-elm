package com.baiyu.phone.ui.game

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.domain.game.UndercoverRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.chat.ShareLink
import com.baiyu.phone.ui.chat.ShareLinkCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class SpyPlayer(
    val id: String, val name: String, val avatar: String, val persona: String, val isUser: Boolean,
    val role: String = "civilian", val word: String = "",
)

/** speaker 为 null 表示系统提示；speech 为 true 是发言。 */
data class SpyLine(val speaker: SpyPlayer?, val text: String, val speech: Boolean = false)

sealed class SpyWait {
    data class Identity(val title: String, val text: String, val done: CompletableDeferred<Unit>) : SpyWait()
    data class Speak(val hint: String, val done: CompletableDeferred<String>) : SpyWait()
    /** 结果：（投给谁，null为弃票, 理由）。 */
    data class Vote(val targets: List<SpyPlayer>, val canPass: Boolean, val done: CompletableDeferred<Pair<String?, String>>) : SpyWait()
}

fun spyRoleName(role: String) = when (role) {
    "undercover" -> "卧底"
    "whiteboard" -> "白板"
    else -> "平民"
}

/** 一局“谁是卧底”。和网页版一样不保存对局。 */
class UndercoverViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as BaiyuApp
    private val runner = UndercoverRunner(ChatClient())
    private var job: Job? = null

    var screen by mutableStateOf("hall")
    var players by mutableStateOf<List<SpyPlayer>>(emptyList())
        private set
    var out by mutableStateOf<Set<String>>(emptySet())
        private set
    val lines = mutableStateListOf<SpyLine>()
    var active by mutableStateOf<String?>(null)
        private set
    var wait by mutableStateOf<SpyWait?>(null)
        private set
    var winner by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var rerolling by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)

    private var civilianWord = ""
    private var undercoverWord = ""
    private var round = 1
    private var tieSpeaking = false

    private fun cfg() = app.apiSettings.config.value

    fun start(chosen: List<CharacterEntity>) {
        if (busy) return
        if (chosen.size < 2) {
            message = "游戏最少需要3人！当前手动选择了 ${chosen.size} 人。"
            return
        }
        if (!cfg().ready) {
            message = "请先配置接口"
            return
        }
        busy = true
        job = viewModelScope.launch {
            try {
                play(chosen)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "出错了：${e.message}"
            } finally {
                busy = false
                active = null
                wait = null
            }
        }
    }

    private fun system(text: String) {
        lines.add(SpyLine(null, text))
    }

    private suspend fun <T> askUser(w: SpyWait, done: CompletableDeferred<T>): T {
        wait = w
        return try {
            done.await()
        } finally {
            wait = null
        }
    }

    private suspend fun play(chosen: List<CharacterEntity>) {
        var words = runner.words(cfg())
        val fallback = words == null
        if (words == null) {
            words = listOf("牛奶" to "豆浆", "白菜" to "生菜", "饺子" to "馄饨", "手套" to "袜子", "情书" to "遗书").random()
        }
        civilianWord = words.first
        undercoverWord = words.second

        val profile = app.weibo.value.value.profile
        val me = SpyPlayer("user", profile.nickname.ifBlank { "我" }, profile.avatar, "", true)
        val seats = (listOf(me) + chosen.map { SpyPlayer(it.id, it.name, it.avatarPath, it.aiPersona, false) }).shuffled()
        val roles = when {
            seats.size <= 5 -> mutableListOf("undercover")
            seats.size <= 8 -> mutableListOf("undercover", "whiteboard")
            else -> mutableListOf("undercover", "undercover", "whiteboard")
        }
        while (roles.size < seats.size) roles.add("civilian")
        roles.shuffle()
        players = seats.mapIndexed { i, p ->
            val word = when (roles[i]) {
                "civilian" -> civilianWord
                "undercover" -> undercoverWord
                else -> ""
            }
            p.copy(role = roles[i], word = word)
        }
        out = emptySet()
        winner = null
        round = 1
        lines.clear()
        screen = "play"

        if (fallback) {
            val read = CompletableDeferred<Unit>()
            askUser(SpyWait.Identity("AI出题失败", "呜，AI今天没灵感了...将使用内置词库为你出题！", read), read)
        }
        system("游戏开始，第 $round 轮。请查看自己的词语。")
        val mine = players.first { it.isUser }
        val seen = CompletableDeferred<Unit>()
        askUser(
            SpyWait.Identity(
                "你的身份是：【${spyRoleName(mine.role)}】",
                if (mine.word.isNotEmpty()) "你的词语是：【${mine.word}】" else "你是一个白板，需要根据他人描述猜测平民词语。",
                seen,
            ),
            seen,
        )
        delay(1000)

        while (true) {
            tieSpeaking = false
            system("第 $round 轮发言开始，请依次描述自己的词语。")
            for (p in alive()) speak(p)
            delay(1000)
            system("描述结束，现在开始投票。")
            var votes = collectVotes(alive(), alive(), canPass = true)
            delay(2000)
            system("投票结束，正在计票...")
            delay(2000)
            var top = top(votes)
            if (top.size > 1) {
                system("出现平票: ${top.joinToString("、") { nameOf(it) }}。")
                system("平票玩家将进行补充发言，之后再次投票。")
                delay(2000)
                tieSpeaking = true
                val tied = alive().filter { it.id in top }
                for (p in tied) speak(p)
                system("补充发言结束，请在平票玩家中投票。")
                votes = collectVotes(alive().filter { it.id !in top }, tied, canPass = false)
                top = top(votes)
                if (top.size != 1) system("再次平票，本轮无人出局。") else eliminate(top[0], "PK投票结果：")
            } else if (top.size == 1) {
                eliminate(top[0], "")
            } else {
                system("本轮无人被投，无人出局。")
            }
            val left = alive()
            val bad = left.count { it.role != "civilian" }
            val result = when {
                bad == 0 -> "平民阵营"
                left.size - bad <= bad -> "卧底阵营"
                else -> null
            }
            if (result != null) {
                system("游戏结束！${result}胜利！")
                delay(2000)
                winner = result
                return
            }
            round++
            system("游戏继续...")
            delay(3000)
        }
    }

    private fun alive() = players.filter { it.id !in out }

    private fun nameOf(id: String) = players.firstOrNull { it.id == id }?.name.orEmpty()

    private fun top(votes: Map<String, Int>): List<String> {
        val max = votes.values.maxOrNull() ?: return emptyList()
        return votes.filterValues { it == max }.keys.toList()
    }

    private fun eliminate(id: String, prefix: String) {
        val p = players.firstOrNull { it.id == id } ?: return
        out = out + id
        system("$prefix【${p.name}】被淘汰！他/她的身份是【${spyRoleName(p.role)}】。")
    }

    private fun targetList(targets: List<SpyPlayer>) = targets.joinToString("\n") { "- ${it.name} (id: ${it.id})" }

    private fun history() = lines.filter { it.speech }.joinToString("\n") { "${it.speaker?.name}: ${it.text}" }

    private suspend fun aiSpeech(p: SpyPlayer): String = runner.speak(
        cfg(), p.name, p.persona, p.role, p.word, targetList(alive().filter { it.id != p.id }), history(), round, tieSpeaking,
    ) ?: "我想不出来，过。"

    private suspend fun speak(p: SpyPlayer) {
        active = p.id
        val text = if (p.isUser) {
            val done = CompletableDeferred<String>()
            askUser(SpyWait.Speak(if (tieSpeaking) "为自己辩解" else "描述你的词语", done), done)
        } else {
            aiSpeech(p)
        }
        lines.add(SpyLine(p, text, speech = true))
        active = null
        delay(1000)
    }

    private suspend fun collectVotes(voters: List<SpyPlayer>, targets: List<SpyPlayer>, canPass: Boolean): Map<String, Int> {
        val votes = LinkedHashMap<String, Int>()
        for (v in voters) {
            active = v.id
            val choices = targets.filter { it.id != v.id }
            val result: Pair<String?, String> = if (v.isUser) {
                val done = CompletableDeferred<Pair<String?, String>>()
                askUser(SpyWait.Vote(choices, canPass, done), done)
            } else {
                val ai = runner.vote(cfg(), v.name, v.persona, v.role, v.word, targetList(choices), history())
                when {
                    ai == null -> choices.randomOrNull()?.id to "思考超时，凭直觉投的。"
                    ai.first == v.id -> choices.randomOrNull()?.id to "我感觉有点混乱，随便投一个吧。"
                    else -> ai
                }
            }
            val id = result.first
            val target = targets.firstOrNull { it.id == id }
            if (id == null) {
                system("${v.name} 弃票了，理由是：“${result.second.ifBlank { "信息不足，无法判断。" }}”")
            } else if (target != null) {
                system("${v.name} 投票给了 ${target.name}，理由是：“${result.second.ifBlank { "未说明理由" }}”")
                votes[target.id] = (votes[target.id] ?: 0) + 1
            }
            delay(500)
        }
        active = null
        return votes
    }

    fun reroll(index: Int) {
        val line = lines.getOrNull(index) ?: return
        val p = line.speaker ?: return
        if (rerolling || p.isUser || !line.speech || winner != null) return
        rerolling = true
        viewModelScope.launch {
            try {
                val text = aiSpeech(p)
                if (lines.getOrNull(index) == line) lines[index] = line.copy(text = text)
            } finally {
                rerolling = false
            }
        }
    }

    fun quit() {
        job?.cancel()
        busy = false
        screen = "hall"
    }

    /** 聊天里显示成卡片，给角色的指令只放在 AI 看的内容里，和网页版一致。 */
    fun share(ids: List<String>) {
        val result = winner ?: return
        val roles = players.joinToString("\n") { "- ${it.name}: ${spyRoleName(it.role)}" }
        val record = lines.joinToString("\n") { if (it.speech) "${it.speaker?.name}: ${it.text}" else it.text }
        val body = "谁是卧底 - 游戏复盘\n\n胜利方：$result\n\n词语揭晓：\n- 平民词：$civilianWord\n- 卧底词：$undercoverWord\n\n玩家身份：\n$roles\n\n游戏过程回顾：\n$record"
        val content = "[系统指令：刚刚结束了一局“谁是卧底”，这是游戏复盘。请根据这个复盘内容，以你的角色人设，和用户聊聊刚才的游戏。]\n\n$body"
        val card = ShareLinkCodec.encode(ShareLink("谁是卧底 - 游戏复盘", "点击查看详细复盘记录", "游戏中心", body))
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            app.db.withTransaction {
                ids.forEach { id ->
                    app.db.messageDao().save(MessageEntity(newId(), id, "user", content, MessageStatus.DONE, now, MessageType.TEXT, card))
                    app.db.characterDao().touch(id, "谁是卧底 - 游戏复盘", now)
                }
            }
            message = "游戏复盘已分享至 ${ids.size} 位AI玩家的单聊中！"
            screen = "hall"
        }
    }

    fun words() = "平民词：$civilianWord　卧底词：$undercoverWord"
}
