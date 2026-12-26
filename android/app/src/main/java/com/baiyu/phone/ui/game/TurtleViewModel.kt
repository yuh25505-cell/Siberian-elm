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
import com.baiyu.phone.domain.game.TurtleRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.chat.ShareLink
import com.baiyu.phone.ui.chat.ShareLinkCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class TurtlePlayer(val id: String, val name: String, val avatar: String, val persona: String, val isUser: Boolean)

enum class TurtleLogKind { SYSTEM, ASK, GUESS, ANSWER }

data class TurtleLog(val kind: TurtleLogKind, val who: TurtlePlayer?, val text: String)

/** 出题人是我时弹出来让我选的问题。guess 为 true 表示判断猜测对不对。 */
data class TurtleAsk(val title: String, val text: String, val guess: Boolean, val reply: CompletableDeferred<String>)

enum class TurtleProvider(val label: String) { RANDOM("随机"), ME("我出题"), AI("AI出题") }

/** 一局海龟汤的全部状态。和网页版一样不保存，退出这一局就没了。 */
class TurtleViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as BaiyuApp
    private val runner = TurtleRunner(ChatClient())
    private var job: Job? = null

    var screen by mutableStateOf("hall")
    var players by mutableStateOf<List<TurtlePlayer>>(emptyList())
        private set
    var provider by mutableStateOf<TurtlePlayer?>(null)
        private set
    var riddle by mutableStateOf("")
        private set
    var solution by mutableStateOf("")
        private set
    val log = mutableStateListOf<TurtleLog>()
    var active by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var revealed by mutableStateOf(false)
        private set
    var pendingAsk by mutableStateOf<TurtleAsk?>(null)
        private set
    var message by mutableStateOf<String?>(null)

    private fun cfg() = app.apiSettings.config.value

    fun start(chosen: List<CharacterEntity>, choice: TurtleProvider, type: String, myRiddle: String, myAnswer: String) {
        if (busy) return
        if (chosen.isEmpty()) {
            message = "请至少邀请一位AI或NPC玩家！"
            return
        }
        if (!cfg().ready) {
            message = "请先配置接口"
            return
        }
        val profile = app.weibo.value.value.profile
        val me = TurtlePlayer("user", profile.nickname.ifBlank { "我" }, profile.avatar, "一个好奇的普通人", true)
        val all = (listOf(me) + chosen.map { TurtlePlayer(it.id, it.name, it.avatarPath, it.aiPersona, false) }).shuffled()
        val host = when (choice) {
            TurtleProvider.ME -> me
            TurtleProvider.AI -> all.filter { !it.isUser }.random()
            TurtleProvider.RANDOM -> all.random()
        }
        if (host.isUser && (myRiddle.isBlank() || myAnswer.isBlank())) {
            message = "作为出题人，谜面和谜底都不能为空哦！"
            return
        }
        busy = true
        job = viewModelScope.launch {
            try {
                val (r, a) = if (host.isUser) {
                    myRiddle.trim() to myAnswer.trim()
                } else {
                    try {
                        runner.riddle(cfg(), host.name, host.persona, type.trim())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        message = "AI出题失败，请检查API或稍后重试。"
                        return@launch
                    }
                }
                players = all
                provider = host
                riddle = r
                solution = a
                revealed = false
                log.clear()
                add(TurtleLogKind.SYSTEM, null, "游戏开始！出题人是 ${host.name}。")
                screen = "play"
                aiRound()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "出错了：${e.message}"
            } finally {
                busy = false
                active = null
            }
        }
    }

    private fun add(kind: TurtleLogKind, who: TurtlePlayer?, text: String) {
        log.add(TurtleLog(kind, who, text))
    }

    private fun run(block: suspend () -> Unit) {
        if (busy || revealed) return
        busy = true
        job = viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "出错了：${e.message}"
            } finally {
                busy = false
                active = null
            }
        }
    }

    fun ask(question: String) {
        val me = players.firstOrNull { it.isUser } ?: return
        run {
            add(TurtleLogKind.ASK, me, question)
            reply(me, question)
            aiRound()
        }
    }

    fun guess(text: String) {
        val me = players.firstOrNull { it.isUser } ?: return
        run { if (!tryGuess(me, text)) aiRound() }
    }

    /** 出题人是我时，让AI们再来一轮。 */
    fun nextRound() = run { aiRound() }

    /** 提前揭晓答案并结束这一局。 */
    fun reveal() {
        if (revealed) return
        job?.cancel()
        busy = false
        active = null
        revealed = true
    }

    fun reroll() {
        if (busy || revealed) return
        val last = log.indexOfLast { it.who?.isUser == true && (it.kind == TurtleLogKind.ASK || it.kind == TurtleLogKind.GUESS) }
        val from = if (provider?.isUser == true) 0 else last
        if (from < 0) {
            message = "还没有你的发言记录，无法重roll。"
            return
        }
        if (log.size <= from + 1) {
            message = "AI还没有行动，无需重roll。"
            return
        }
        while (log.size > from + 1) log.removeAt(log.lastIndex)
        run { aiRound() }
    }

    private suspend fun reply(asker: TurtlePlayer, question: String) {
        val host = provider ?: return
        if (host.isUser) {
            val choice = askMe(TurtleAsk("回答 ${asker.name}", question, false, CompletableDeferred()))
            add(TurtleLogKind.ANSWER, host, choice)
        } else {
            active = host.id
            val (judgement, remark) = runner.answer(cfg(), host.name, host.persona, solution, asker.name, question)
            add(TurtleLogKind.ANSWER, host, judgement)
            if (remark.isNotEmpty()) {
                delay(500)
                add(TurtleLogKind.ASK, host, remark)
            }
        }
    }

    private suspend fun tryGuess(who: TurtlePlayer, text: String): Boolean {
        val host = provider ?: return false
        add(TurtleLogKind.GUESS, who, text)
        val right = if (host.isUser) {
            askMe(TurtleAsk("${who.name} 猜对了吗？", text, true, CompletableDeferred())) == "对"
        } else {
            active = host.id
            runner.judge(cfg(), host.name, host.persona, solution, text)
        }
        if (right) {
            add(TurtleLogKind.SYSTEM, null, "${who.name} 猜对了！游戏结束！")
            revealed = true
        } else {
            add(TurtleLogKind.ANSWER, host, "不对哦。")
        }
        return right
    }

    private suspend fun aiRound() {
        val host = provider ?: return
        for (p in players) {
            if (p.isUser || p.id == host.id) continue
            delay((2000L..4000L).random())
            active = p.id
            val history = log.takeLast(15).joinToString("\n") { "${it.who?.name ?: "系统"}: ${it.text}" }
            val (isGuess, content) = runner.act(cfg(), p.name, p.persona, riddle, history)
            if (isGuess) {
                if (tryGuess(p, content)) return
            } else {
                add(TurtleLogKind.ASK, p, content)
                delay(6000)
                reply(p, content)
            }
        }
    }

    private suspend fun askMe(ask: TurtleAsk): String {
        pendingAsk = ask
        return try {
            ask.reply.await()
        } finally {
            pendingAsk = null
        }
    }

    fun quit() {
        job?.cancel()
        busy = false
        screen = "hall"
    }

    /** 把复盘发到选中角色的聊天里：聊天里显示成卡片，给角色的指令只放在 AI 看的内容里。 */
    fun share(ids: List<String>) {
        val host = provider ?: return
        val text = "海龟汤 - 游戏复盘\n\n出题人：${host.name}\n\n谜面：\n$riddle\n\n谜底：\n$solution"
        val content = "[系统指令：刚刚结束了一局海龟汤，这是游戏复盘。请根据这个复盘内容，以你的角色人设，和用户聊聊刚才的游戏。]\n\n$text"
        val card = ShareLinkCodec.encode(ShareLink("海龟汤 - 游戏复盘", "点击查看详细复盘记录", "游戏中心", text))
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            app.db.withTransaction {
                ids.forEach { id ->
                    app.db.messageDao().save(MessageEntity(newId(), id, "user", content, MessageStatus.DONE, now, MessageType.TEXT, card))
                    app.db.characterDao().touch(id, "海龟汤 - 游戏复盘", now)
                }
            }
            message = "游戏复盘已分享至 ${ids.size} 位AI玩家的聊天中！"
            screen = "hall"
        }
    }
}
