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
import com.baiyu.phone.domain.game.ScriptKillRunner
import com.baiyu.phone.domain.game.SkClue
import com.baiyu.phone.domain.game.SkRole
import com.baiyu.phone.domain.game.SkScript
import com.baiyu.phone.domain.game.builtInScripts
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class SkPlayer(
    val id: String, val name: String, val avatar: String, val persona: String, val isUser: Boolean, val role: SkRole,
)

/** speaker 为 null 表示系统提示；task 记着这句发言是按什么要求生成的，重新生成时用。 */
data class SkLine(val speaker: SkPlayer?, val text: String, val task: String = "")

sealed class SkWait {
    data class ChooseRole(val done: CompletableDeferred<Int>) : SkWait()
    data class Ready(val done: CompletableDeferred<Unit>) : SkWait()
    data class Speak(val hint: String, val done: CompletableDeferred<String>) : SkWait()
    /** true 为搜证，false 为进入讨论。 */
    data class Search(val left: Int, val total: Int, val next: String, val done: CompletableDeferred<Boolean>) : SkWait()
    /** true 为公开。 */
    data class Reveal(val clue: SkClue, val done: CompletableDeferred<Boolean>) : SkWait()
    data class Found(val text: String, val done: CompletableDeferred<Unit>) : SkWait()
    data class Vote(val done: CompletableDeferred<String?>) : SkWait()
}

private const val INTRO = "现在轮到你进行自我介绍。请根据你的人设，以第一人称进行一段简短的介绍。"
private const val TIMELINE = "现在是时间线陈述环节。请根据你的角色剧本（包括身份设定和秘密任务），详细、清晰地陈述你在案发时间段内的行动轨迹。你的发言必须是第一人称，并且要听起来自然，可以适当隐藏对你不利的信息，但不能凭空捏造。"
private const val DISCUSS = "现在是自由讨论环节。请根据你掌握的线索和场上其他人的发言，发表你的看法、提出疑问或指证他人。"

/** 一局剧本杀。和网页版一样不保存对局。 */
class ScriptKillViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as BaiyuApp
    private val runner = ScriptKillRunner(ChatClient())
    private var job: Job? = null

    val scripts: List<SkScript> by lazy { builtInScripts(app) }

    var screen by mutableStateOf("hall")
    var script by mutableStateOf<SkScript?>(null)
        private set
    var players by mutableStateOf<List<SkPlayer>>(emptyList())
        private set
    val lines = mutableStateListOf<SkLine>()
    var myClues by mutableStateOf<List<SkClue>>(emptyList())
        private set
    var phase by mutableStateOf("准备")
        private set
    var speaking by mutableStateOf<String?>(null)
        private set
    var wait by mutableStateOf<SkWait?>(null)
        private set
    var winner by mutableStateOf<String?>(null)
        private set
    var summary by mutableStateOf<String?>(null)
        private set
    var votes by mutableStateOf<List<Pair<String, String>>>(emptyList())
        private set
    var rerolling by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)

    private val aiClues = mutableMapOf<String, List<SkClue>>()
    private val found = mutableSetOf<String>()

    private fun cfg() = app.apiSettings.config.value

    val me: SkPlayer? get() = players.firstOrNull { it.isUser }

    fun start(chosenScript: SkScript, chosen: List<CharacterEntity>, freeChoice: Boolean) {
        if (chosen.size != chosenScript.roles.size - 1) {
            message = "此剧本需要您邀请 ${chosenScript.roles.size - 1} 位AI玩家！"
            return
        }
        if (!cfg().ready) {
            message = "请先配置接口"
            return
        }
        job?.cancel()
        script = chosenScript
        players = emptyList()
        lines.clear()
        myClues = emptyList()
        aiClues.clear()
        found.clear()
        votes = emptyList()
        winner = null
        summary = null
        phase = "准备"
        screen = "play"
        job = viewModelScope.launch {
            try {
                play(chosenScript, chosen, freeChoice)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "出错了：${e.message}"
            }
        }
    }

    private suspend fun <T> askUser(w: SkWait, done: CompletableDeferred<T>): T {
        wait = w
        return try {
            done.await()
        } finally {
            wait = null
        }
    }

    private fun system(text: String) {
        lines.add(SkLine(null, text))
    }

    private fun log(list: List<SkLine>) =
        list.joinToString("\n") { if (it.speaker == null) it.text else "${it.speaker.role.name}: ${it.text}" }

    private suspend fun ai(p: SkPlayer, task: String, format: String) = runner.act(
        cfg(), p.name, p.persona, p.role, aiClues[p.id].orEmpty(), phase, log(lines.takeLast(50)), task,
        players.joinToString("\n") { "- ${it.role.name} (id: ${it.id})" }, format,
    )

    private suspend fun aiSpeech(p: SkPlayer, task: String): String =
        ai(p, task, "{\"action\": \"speak\", \"speech\": \"你的发言...\"}")
            ?.optString("speech")?.takeIf { it.isNotBlank() } ?: "我...我需要再想想。"

    private suspend fun speak(p: SkPlayer, task: String, hint: String) {
        speaking = p.id
        val text = if (p.isUser) {
            val done = CompletableDeferred<String>()
            askUser(SkWait.Speak(hint, done), done)
        } else {
            aiSpeech(p, task)
        }
        lines.add(SkLine(p, text, task))
        speaking = null
        delay(1000)
    }

    private suspend fun play(s: SkScript, chosen: List<CharacterEntity>, freeChoice: Boolean) {
        val profile = app.weibo.value.value.profile
        val remaining = s.roles.shuffled().toMutableList()
        val myRole = if (freeChoice) {
            val done = CompletableDeferred<Int>()
            s.roles[askUser(SkWait.ChooseRole(done), done)]
        } else {
            remaining.first()
        }
        remaining.remove(myRole)
        val user = SkPlayer("user", profile.nickname.ifBlank { "我" }, profile.avatar, "一个喜欢探案的普通人", true, myRole)
        players = listOf(user) + chosen.mapIndexed { i, c -> SkPlayer(c.id, c.name, c.avatarPath, c.aiPersona, false, remaining[i]) }
        val ready = CompletableDeferred<Unit>()
        askUser(SkWait.Ready(ready), ready)

        system("游戏开始！剧本：【${s.name}】")
        delay(1000)
        system("【故事背景】\n${s.background}")
        delay(3000)
        system("请各位玩家查看自己的角色信息，准备进行自我介绍。")
        delay(2000)

        phase = "自我介绍"
        system("现在开始轮流进行自我介绍。")
        for (p in players) speak(p, INTRO, "简单介绍一下你自己和你所扮演的角色")

        phase = "时间线"
        system("自我介绍结束，现在请各位玩家轮流发言，梳理并公开自己的时间线。")
        for (p in players) speak(p, TIMELINE, "详细说明你的行动轨迹")

        phase = "第一轮搜证"
        system("时间线陈述结束，现在进入【第一轮搜证环节】，每位玩家有【2次】搜证机会。")
        delay(2000)
        repeat(2) { round -> players.filter { !it.isUser }.forEach { aiSearch(it, "第${round + 1}次搜证") } }
        system("所有AI搜证完毕，玩家可以继续搜证或结束本环节进入讨论。")
        userSearch(2, "进入第一轮讨论")

        phase = "第一轮讨论"
        system("第一轮搜证结束，现在进入【第一轮讨论环节】。")
        discussion()

        phase = "第二轮搜证"
        system("第一轮讨论结束，现在进入【第二轮搜证环节】，各位玩家还有【1次】搜证机会。")
        delay(2000)
        players.filter { !it.isUser }.forEach { aiSearch(it, "补充搜证") }
        system("所有AI补充搜证完毕，玩家可以继续搜证或结束本环节进入讨论。")
        userSearch(1, "进入第二轮讨论")

        phase = "第二轮讨论"
        system("第二轮搜证结束，现在进入【第二轮讨论环节】。")
        discussion()

        phase = "最终讨论"
        system("第二轮讨论结束，现在进入【最终讨论环节】。")
        discussion()

        phase = "投票"
        system("最终讨论结束，现在进入投票环节。请投票指认凶手！")
        finish(s, vote())
    }

    private suspend fun discussion() {
        for (p in players) {
            if (!p.isUser) delay(1000)
            speak(p, DISCUSS, "请输入你的发言")
        }
    }

    private fun newClue(): SkClue? = script?.clues?.filter { it.description !in found }?.randomOrNull()?.also { found.add(it.description) }

    private suspend fun aiSearch(p: SkPlayer, label: String) {
        system("轮到 ${p.role.name} (${p.name}) 进行$label...")
        delay(2000)
        val miss = Math.random() < 0.3
        val clue = if (miss) null else newClue()
        val result = if (clue == null) {
            if (miss) "什么都没发现。" else "没有发现更多新线索了。"
        } else {
            aiClues[p.id] = aiClues[p.id].orEmpty() + clue
            val hide = clue.owner == p.role.name && ai(
                p,
                "你刚刚搜到了一个关于你自己的线索：“${clue.description}”。\n公开这条线索可能会让你暴露，但也可能洗清嫌疑；隐藏它可能会让你在后期被动。\n请根据你的人设和任务，决定是公开还是隐藏。",
                "{\"action\": \"reveal\" or \"hide\", \"reasoning\": \"你的决策理由...\"}",
            )?.optString("action") == "hide"
            if (hide) "在【${clue.source}】发现了一条关于自己的线索，并选择将其隐藏。"
            else "在【${clue.source}】发现并公开了线索：“${clue.description}”"
        }
        system("${p.name} 完成了一次搜证: $result")
        delay(1500)
    }

    private suspend fun showFound(text: String) {
        val done = CompletableDeferred<Unit>()
        askUser(SkWait.Found(text, done), done)
    }

    private suspend fun userSearch(total: Int, next: String) {
        var left = total
        val user = me ?: return
        while (true) {
            val done = CompletableDeferred<Boolean>()
            if (!askUser(SkWait.Search(left, total, next, done), done)) return
            if (left <= 0) continue
            left--
            val clue = newClue()
            if (clue == null) {
                system("${user.name} 完成了一次搜证: 没有发现更多新线索了。")
                showFound("没有发现更多新线索了。")
                continue
            }
            myClues = myClues + clue
            val public = if (clue.owner == user.role.name) {
                val choice = CompletableDeferred<Boolean>()
                askUser(SkWait.Reveal(clue, choice), choice)
            } else {
                true
            }
            if (public) {
                system("${user.name} 完成了一次搜证: 在【${clue.source}】发现线索：“${clue.description}”")
                showFound("在【${clue.source}】发现线索：“${clue.description}”")
            } else {
                system("${user.name} 完成了一次搜证。")
                showFound("你已将线索“${clue.description}”收入囊中。")
            }
        }
    }

    /** 返回 投票人id -> 被投id（null 为弃票）。 */
    private suspend fun vote(): Map<String, String?> {
        val result = LinkedHashMap<String, String?>()
        for (v in players) {
            speaking = v.id
            val id = if (v.isUser) {
                val done = CompletableDeferred<String?>()
                askUser(SkWait.Vote(done), done)
            } else {
                val raw = ai(v, "现在是最终投票环节。请综合所有信息，投出你认为的凶手。", "{\"action\": \"vote\", \"targetId\": \"你投票的玩家ID\"}")
                    ?.optString("targetId")
                players.firstOrNull { it.id == raw }?.id ?: players.filter { it.id != v.id }.random().id
            }
            result[v.id] = id
            val target = players.firstOrNull { it.id == id }
            system(if (target == null) "${v.name} 弃票了。" else "${v.name} 投票给了 ${target.name}。")
        }
        speaking = null
        return result
    }

    private suspend fun finish(s: SkScript, result: Map<String, String?>) {
        phase = "结束"
        delay(2000)
        system("投票结束，正在公布真相...")
        delay(2000)
        val counts = result.values.filterNotNull().groupingBy { it }.eachCount()
        val max = counts.values.maxOrNull()
        val top = counts.filterValues { it == max }.keys.toList()
        val killer = players.first { it.role.isKiller }
        val caught = top.size == 1 && top[0] == killer.id
        system(
            if (caught) "恭喜！你们成功指认出凶手【${killer.role.name} (${killer.name})】！好人阵营胜利！"
            else "很遗憾，真正的凶手是【${killer.role.name} (${killer.name})】！凶手阵营胜利！",
        )
        delay(3000)
        system("【真相】\n${s.truth}")
        votes = result.map { (from, to) -> nameOf(from) to (to?.let { nameOf(it) } ?: "弃票") }
        winner = if (caught) "好人阵营" else "凶手阵营"
        summary = runner.summary(cfg(), killer.role.name, log(lines))
    }

    private fun nameOf(id: String) = players.firstOrNull { it.id == id }?.name.orEmpty()

    fun reroll(index: Int) {
        val line = lines.getOrNull(index) ?: return
        val p = line.speaker ?: return
        if (rerolling || p.isUser || winner != null) return
        rerolling = true
        viewModelScope.launch {
            try {
                val text = aiSpeech(p, line.task)
                if (lines.getOrNull(index) == line) lines[index] = line.copy(text = text)
            } finally {
                rerolling = false
            }
        }
    }

    fun quit() {
        job?.cancel()
        wait = null
        speaking = null
        screen = "hall"
    }

    fun share(ids: List<String>) {
        val result = winner ?: return
        val who = players.joinToString("\n") { "- ${it.name}: 扮演 ${it.role.name}${if (it.role.isKiller) " (🔪凶手)" else ""}" }
        val detail = votes.joinToString("\n") { "- ${it.first}  →  ${it.second}" }
        val content = "[系统指令：刚刚结束了一局剧本杀，这是游戏复盘。请根据这个复盘内容，以你的角色人设，和用户聊聊刚才的游戏。]\n\n" +
            "剧本杀 - 游戏复盘\n\n剧本：${script?.name}\n胜利方：$result\n\n本局摘要：\n${summary.orEmpty()}\n\n玩家身份：\n$who\n\n投票详情：\n$detail"
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            app.db.withTransaction {
                ids.forEach { id ->
                    app.db.messageDao().save(MessageEntity(newId(), id, "user", content, MessageStatus.DONE, now, MessageType.TEXT, ""))
                    app.db.characterDao().touch(id, "剧本杀 - 游戏复盘", now)
                }
            }
            message = "游戏复盘已发送至 ${ids.size} 位AI角色的聊天中"
            screen = "hall"
        }
    }
}
