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
import com.baiyu.phone.common.PendingChat
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.domain.game.GuessRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.service.ReplyService
import com.baiyu.phone.ui.chat.ShareLink
import com.baiyu.phone.ui.chat.ShareLinkCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** speaker 为 null 表示系统提示。 */
data class GuessLine(val speaker: String?, val fromUser: Boolean, val text: String)

/** 一局“你说我猜”。和网页版一样不保存对局。 */
class GuessViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as BaiyuApp
    private val runner = GuessRunner(ChatClient())
    private var job: Job? = null

    var screen by mutableStateOf("hall")
    var opponent by mutableStateOf<CharacterEntity?>(null)
        private set
    var myName by mutableStateOf("我")
        private set
    var myAvatar by mutableStateOf("")
        private set
    /** true：我出题，AI 猜。 */
    var iGive by mutableStateOf(true)
        private set
    var word by mutableStateOf("")
        private set
    val lines = mutableStateListOf<GuessLine>()
    var busy by mutableStateOf(false)
        private set
    var result by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)

    private fun cfg() = app.apiSettings.config.value

    fun start(who: CharacterEntity?, giving: Boolean, myWord: String) {
        if (busy) return
        if (who == null) {
            message = "请选择一位玩伴！"
            return
        }
        if (giving && myWord.isBlank()) {
            message = "“我出题”模式下，词语不能为空！"
            return
        }
        if (!cfg().ready) {
            message = "请先配置接口"
            return
        }
        val profile = app.weibo.value.value.profile
        myName = profile.nickname.ifBlank { "我" }
        myAvatar = profile.avatar
        run {
            var secret = myWord.trim()
            var hint = ""
            if (!giving) {
                val made = runner.newWord(cfg(), who.name, who.aiPersona, myName)
                if (made == null) {
                    message = "出题失败：抱歉，AI今天好像没灵感，想不出题目来。请稍后再试或检查API设置。"
                    return@run
                }
                secret = made.first
                hint = made.second
            }
            opponent = who
            iGive = giving
            word = secret
            result = null
            lines.clear()
            if (giving) {
                system("游戏开始！你来出题，请给出你的第一个提示。")
            } else {
                system("游戏开始！${who.name} 已经想好了一个词。")
                lines.add(GuessLine(who.name, false, "【${who.name}托着下巴想了想】第一个提示是... $hint"))
            }
            screen = "play"
        }
    }

    private fun run(block: suspend () -> Unit) {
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
            }
        }
    }

    private fun system(text: String) {
        lines.add(GuessLine(null, false, text))
    }

    fun send(text: String) {
        val who = opponent ?: return
        if (busy || result != null) return
        run {
            lines.add(GuessLine(myName, true, text))
            delay(1500)
            val history = lines.takeLast(10).joinToString("\n") {
                if (it.speaker == null) "[系统提示: ${it.text}]" else "${it.speaker}: ${it.text}"
            }
            val reply = runner.reply(cfg(), who.name, who.aiPersona, myName, history, iGive, word, text)
            if (result != null) return@run
            if (reply.over) {
                result = reply.text
            } else {
                lines.add(GuessLine(who.name, false, reply.text))
                if (iGive && reply.isGuess && matches(reply.text, word)) {
                    delay(1000)
                    result = "我猜对啦！答案就是【$word】！"
                }
            }
        }
    }

    /** 中途放弃或退出：直接结束这一局，亮出谜底。 */
    fun end(reason: String) {
        if (result != null) return
        job?.cancel()
        busy = false
        result = reason
    }

    /** 让对方换个说法：撤掉这条和我触发它的那句，再发一次。 */
    fun reroll(index: Int) {
        if (busy || result != null) return
        val mine = lines.getOrNull(index - 1)
        if (mine == null || !mine.fromUser) {
            message = "无法重roll，找不到触发此回应的用户消息。"
            return
        }
        lines.removeAt(index)
        lines.removeAt(index - 1)
        send(mine.text)
    }

    private fun matches(guess: String, answer: String): Boolean {
        val g = guess.lowercase().replace(Regex("\\s+"), "")
        val a = answer.lowercase().replace(Regex("\\s+"), "")
        return g.isNotEmpty() && a.isNotEmpty() && (g.contains(a) || a.contains(g))
    }

    fun quit() {
        job?.cancel()
        busy = false
        screen = "hall"
    }

    private var sharing = false

    /** 聊天里放复盘卡片，然后跳进这个聊天让角色回复，和网页版一致。 */
    fun share() {
        val who = opponent ?: return
        val reason = result ?: return
        if (sharing) return
        sharing = true
        val record = lines.joinToString("\n") {
            if (it.speaker == null) "[系统提示: ${it.text}]" else "${it.speaker}: ${it.text}"
        }
        val body = "你说我猜 - 游戏复盘\n\n游戏结果：$reason\n谜底：$word\n\n参与玩家：我, ${who.name}\n\n游戏记录：\n$record"
        val content = "[系统指令：刚刚结束了一局“你说我猜”，这是游戏复盘。请根据这个复盘内容，以你的角色人设，和用户聊聊刚才的游戏。]\n\n$body"
        val card = ShareLinkCodec.encode(ShareLink("你说我猜 - 游戏复盘", "点击查看详细复盘记录", "游戏中心", body))
        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                app.db.withTransaction {
                    app.db.messageDao().save(MessageEntity(newId(), who.id, "user", content, MessageStatus.DONE, now, MessageType.TEXT, card))
                    app.db.characterDao().touch(who.id, "你说我猜 - 游戏复盘", now)
                }
                screen = "hall"
                PendingChat.id = who.id
                if (cfg().ready) ReplyService.start(app, who.id)
            } finally {
                sharing = false
            }
        }
    }
}
