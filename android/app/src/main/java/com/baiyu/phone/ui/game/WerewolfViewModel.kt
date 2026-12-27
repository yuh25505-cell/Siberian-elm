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
import com.baiyu.phone.domain.game.WerewolfRunner
import com.baiyu.phone.domain.game.WolfRole
import com.baiyu.phone.domain.game.wolfConfigs
import com.baiyu.phone.domain.game.wolfWinner
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class WolfPlayer(
    val id: String, val name: String, val avatar: String, val persona: String, val isUser: Boolean,
    val role: WolfRole = WolfRole.VILLAGER,
)

/** speaker 为 null 表示系统提示。 */
data class WolfLine(val speaker: WolfPlayer?, val text: String)

sealed class WolfWait {
    data class Notice(val title: String, val text: String, val done: CompletableDeferred<Unit>) : WolfWait()
    data class Speak(val done: CompletableDeferred<String>) : WolfWait()
    /** 点座位选人；passText 不为空时可以放弃。 */
    data class Pick(val title: String, val targets: Set<String>, val passText: String?, val done: CompletableDeferred<String?>) : WolfWait()
    /** 结果：save、poison、none。 */
    data class Witch(val saveName: String?, val canPoison: Boolean, val done: CompletableDeferred<String>) : WolfWait()
}

/** 一局狼人杀。和网页版一样不保存对局。 */
class WerewolfViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as BaiyuApp
    private val runner = WerewolfRunner(ChatClient())
    private var job: Job? = null

    var screen by mutableStateOf("hall")
    var players by mutableStateOf<List<WolfPlayer>>(emptyList())
        private set
    var dead by mutableStateOf<Set<String>>(emptySet())
        private set
    val lines = mutableStateListOf<WolfLine>()
    var day by mutableStateOf(0)
        private set
    var night by mutableStateOf(true)
        private set
    var speaking by mutableStateOf<String?>(null)
        private set
    var wait by mutableStateOf<WolfWait?>(null)
        private set
    var winner by mutableStateOf<String?>(null)
        private set
    var summary by mutableStateOf<String?>(null)
        private set
    var rerolling by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)

    private var lastGuarded: String? = null
    private var seerResult: String? = null
    private var savePotion = 1
    private var poisonPotion = 1

    private fun cfg() = app.apiSettings.config.value

    val me: WolfPlayer? get() = players.firstOrNull { it.isUser }

    fun start(total: Int, chosen: List<CharacterEntity>) {
        if (chosen.size != total - 1) {
            message = "请选择 ${total - 1} 位玩家！"
            return
        }
        if (!cfg().ready) {
            message = "请先配置接口"
            return
        }
        job?.cancel()
        val profile = app.weibo.value.value.profile
        val user = WolfPlayer("user", profile.nickname.ifBlank { "我" }, profile.avatar, "", true)
        val seats = (listOf(user) + chosen.map { WolfPlayer(it.id, it.name, it.avatarPath, it.aiPersona, false) }).shuffled()
        val roles = wolfConfigs.getValue(total).flatMap { (role, n) -> List(n) { role } }.shuffled()
        players = seats.mapIndexed { i, p -> p.copy(role = roles[i]) }
        dead = emptySet()
        lines.clear()
        day = 0
        night = true
        winner = null
        summary = null
        lastGuarded = null
        seerResult = null
        savePotion = 1
        poisonPotion = 1
        screen = "play"
        job = viewModelScope.launch {
            try {
                play(total)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "出错了：${e.message}"
            }
        }
    }

    private fun system(text: String) {
        lines.add(WolfLine(null, text))
    }

    private fun alive() = players.filter { it.id !in dead }

    private fun aliveOf(role: WolfRole) = alive().firstOrNull { it.role == role }

    private fun nameOf(id: String) = players.firstOrNull { it.id == id }?.name.orEmpty()

    private suspend fun <T> askUser(w: WolfWait, done: CompletableDeferred<T>): T {
        wait = w
        return try {
            done.await()
        } finally {
            wait = null
        }
    }

    private suspend fun notice(title: String, text: String) {
        val done = CompletableDeferred<Unit>()
        askUser(WolfWait.Notice(title, text, done), done)
    }

    private suspend fun pick(title: String, targets: List<WolfPlayer>, passText: String? = null): String? {
        val done = CompletableDeferred<String?>()
        return askUser(WolfWait.Pick(title, targets.map { it.id }.toSet(), passText, done), done)
    }

    private fun log() = lines.joinToString("\n") { if (it.speaker == null) it.text else "${it.speaker.name}: ${it.text}" }

    private suspend fun ai(p: WolfPlayer, task: String, format: String, extra: String = "") = runner.act(
        cfg(), p.name, p.role, p.persona,
        alive().joinToString("\n") { "- ${it.name} (id: ${it.id})" }, log(), extra, task, format,
    )

    /** AI选一个人；回答不在可选范围里就随机挑一个。 */
    private suspend fun aiPick(p: WolfPlayer, task: String, targets: List<WolfPlayer>, extra: String = ""): String? {
        val id = ai(p, task, "{\"action\": \"vote\", \"targetId\": \"你选择的玩家ID\"}", extra)?.optString("targetId")
        return targets.firstOrNull { it.id == id }?.id ?: targets.randomOrNull()?.id
    }

    private suspend fun play(total: Int) {
        notice("你的身份", "你在本局游戏中的身份是：【${me?.role?.label}】")
        system("游戏开始，正在分配身份...")
        system("本局配置: " + wolfConfigs.getValue(total).entries.joinToString(", ") { "${it.key.label}x${it.value}" })
        delay(3000)
        while (true) {
            if (nightAndDawn()) break
            discussion()
            if (vote()) break
            delay(3000)
        }
    }

    /** 一整晚加天亮结算。游戏结束返回 true。 */
    private suspend fun nightAndDawn(): Boolean {
        night = true
        day++
        system("第 $day 天，天黑请闭眼。")
        delay(2000)

        var guarded: String? = null
        aliveOf(WolfRole.GUARD)?.let { g ->
            system("守卫请睁眼，请选择你要守护的玩家。")
            guarded = if (g.isUser) {
                pick("请选择你要守护的玩家", alive())
            } else {
                val hint = lastGuarded?.let { "\n- 提示: 你昨晚守护了 ${nameOf(it)}。" }.orEmpty()
                aiPick(g, "你是守卫，请选择一名玩家进行守护。你不能连续两晚守护同一个人。", alive(), hint)
            }
            lastGuarded = guarded
            system("守卫请闭眼。")
            delay(2000)
        }

        val victims = mutableListOf<String>()
        wolfAction()?.let { victims.add(it) }
        delay(2000)

        aliveOf(WolfRole.SEER)?.let { s ->
            system("预言家请睁眼，请选择你要查验的玩家。")
            val id = if (s.isUser) pick("请选择你要查验的玩家", alive())
            else aiPick(s, "你是预言家，请选择一名玩家查验其身份（好人或狼人）。", alive().filter { it.id != s.id })
            players.firstOrNull { it.id == id }?.let { t ->
                val camp = if (t.role == WolfRole.WOLF) "狼人" else "好人"
                seerResult = "\n# 预言家专属情报 (此信息仅你可见)\n- **重要信息**: 昨晚你查验了 **${t.name}**，Ta的身份是【$camp】。\n" +
                    "- **你的任务**: 你可以选择在发言中公布这个信息（可以说真话，也可以为了迷惑狼人而说谎），或者暂时隐藏它。请根据你的人设和当前局势做出最有利的决策。\n"
                system("预言家请闭眼。")
                if (s.isUser) notice("查验结果", "${t.name} 的身份是：$camp")
            }
            delay(2000)
        }

        aliveOf(WolfRole.WITCH)?.let { witchAction(it, victims) }

        night = false
        system("天亮了。")
        val deaths = victims.distinct().filter { id ->
            (id != guarded).also { if (!it) system("昨晚 ${nameOf(id)} 被袭击但同时也被守护了。") }
        }
        if (deaths.isEmpty()) system("昨晚是一个平安夜。")
        deaths.forEach {
            dead = dead + it
            system("${nameOf(it)} 昨晚被淘汰了。")
        }
        if (checkOver()) return true
        players.firstOrNull { it.id in deaths && it.role == WolfRole.HUNTER }?.let {
            if (hunterShoot(it)) return true
        }
        delay(2000)
        return false
    }

    private suspend fun wolfAction(): String? {
        system("狼人请睁眼，请选择一个目标。")
        val wolves = alive().filter { it.role == WolfRole.WOLF }
        val targets = alive().filter { it.role != WolfRole.WOLF }
        val userWolf = wolves.any { it.isUser }
        val tactics = "\n# 狼人战术指令 (至关重要)\n- **团队合作**: 你的首要目标是和你的狼队友们【集火】同一个目标，以确保击杀成功。\n" +
            "- **攻击优先级**: 请优先攻击你认为是【预言家】、【女巫】等神职的玩家，或者发言逻辑清晰、对狼人阵营威胁大的好人。"
        val aiWolves = wolves.filter { !it.isUser }
        val votes = coroutineScope {
            aiWolves.map { w ->
                async {
                    val mates = wolves.filter { it.id != w.id && !it.isUser }.joinToString("、") { it.name }
                    val task = if (userWolf) "你是狼人，你的队友是【$mates】和【用户】。请给你的用户队友一个击杀建议。"
                    else "你是狼人，你的队友是【${mates.ifEmpty { "无" }}】。请选择一个非狼人角色进行攻击。"
                    aiPick(w, task, targets, tactics)
                }
            }.awaitAll()
        }
        val all = votes.filterNotNull().toMutableList()
        if (userWolf) {
            if (aiWolves.isEmpty()) {
                notice("你是唯一的狼", "请独自决定今晚的目标。")
            } else {
                val advice = aiWolves.zip(votes).joinToString("\n") { (w, id) -> "- ${w.name} 提议击杀: ${nameOf(id.orEmpty())}" }
                notice("狼人请沟通", "🐺 狼人频道 (秘密):\n$advice\n\n请参考队友意见后进行投票。")
            }
            pick("请选择最终攻击目标", targets)?.let { all.add(it) }
        }
        val counts = all.groupingBy { it }.eachCount()
        val max = counts.values.maxOrNull()
        if (max == null) {
            system("狼人放弃了行动，今晚无人被袭击。")
            return null
        }
        val top = counts.filterValues { it == max }.keys.toList()
        val target = top.random()
        if (top.size > 1) system("(狼人内部经过一番激烈讨论，最终决定目标为 ${nameOf(target)})")
        system("狼人请闭眼。")
        return target
    }

    private suspend fun witchAction(w: WolfPlayer, victims: MutableList<String>) {
        system("女巫请睁眼。")
        val killed = victims.firstOrNull()
        killed?.let { system("今晚 ${nameOf(it)} 被袭击了。") }
        var action = "none"
        var poisonId: String? = null
        if (w.isUser) {
            val done = CompletableDeferred<String>()
            action = askUser(
                WolfWait.Witch(killed?.takeIf { savePotion > 0 }?.let { nameOf(it) }, poisonPotion > 0, done),
                done,
            )
            if (action == "poison") poisonId = pick("选择要毒杀的玩家", alive())
        } else {
            val news = if (killed != null) "今晚 ${nameOf(killed)} 被袭击了。" else "今晚是平安夜。"
            val o = ai(
                w, "你是女巫。$news 你有 $savePotion 瓶解药和 $poisonPotion 瓶毒药。请决定你的行动。",
                "{\"action\": \"save\" | \"poison\" | \"none\", \"targetId\": \"(如果用毒药，填写目标ID)\"}",
            )
            action = o?.optString("action") ?: "none"
            poisonId = o?.optString("targetId")?.takeIf { id -> alive().any { it.id == id } }
        }
        if (action == "save" && killed != null && savePotion > 0) {
            victims.clear()
            savePotion = 0
        } else if (action == "poison" && poisonId != null && poisonPotion > 0) {
            victims.add(poisonId)
            poisonPotion = 0
        }
        system("女巫请闭眼。")
        delay(2000)
    }

    private suspend fun hunterShoot(h: WolfPlayer): Boolean {
        system("${h.name} 是猎人，可以选择一名玩家带走。")
        val id = if (h.isUser) pick("请选择你要带走的玩家", alive())
        else aiPick(h, "你是猎人，你出局了，请选择一名玩家与你一同出局。", alive())
        if (id == null) return false
        dead = dead + id
        system("猎人开枪带走了 ${nameOf(id)}。")
        return checkOver()
    }

    private suspend fun speech(p: WolfPlayer): String {
        val o = ai(
            p, "现在轮到你发言。请根据你的角色身份、人设和当前局势，发表你的看法，可以撒谎或引导。你的发言应该围绕游戏本身，而不是只和用户聊天。",
            "{\"action\": \"speak\", \"speech\": \"你的发言内容...\"}",
            if (p.role == WolfRole.SEER) seerResult.orEmpty() else "",
        )
        return o?.optString("speech")?.takeIf { it.isNotBlank() } ?: "我...我不知道该说什么了。"
    }

    private suspend fun discussion() {
        system("现在开始依次发言。")
        for (p in alive()) {
            speaking = p.id
            val text = if (p.isUser) {
                val done = CompletableDeferred<String>()
                askUser(WolfWait.Speak(done), done)
            } else {
                speech(p)
            }
            lines.add(WolfLine(p, text))
            delay(1000)
        }
        speaking = null
    }

    private suspend fun vote(): Boolean {
        system("请投票选出你认为是狼人的玩家。")
        val voters = alive()
        if (me?.id in dead) delay(3000)
        val results = coroutineScope {
            voters.map { v ->
                async {
                    if (v.isUser) pick("请投票", voters, "弃票")
                    else aiPick(v, "现在是白天投票环节，请根据大家的发言和你自己的判断，投票选出你认为是狼人的玩家。", voters.filter { it.id != v.id })
                }
            }.awaitAll()
        }
        val counts = results.filterNotNull().groupingBy { it }.eachCount()
        val max = counts.values.maxOrNull()
        val top = counts.filterValues { it == max }.keys.toList()
        if (top.size != 1) {
            system("投票平票，无人出局。")
            return false
        }
        val out = players.first { it.id == top[0] }
        dead = dead + out.id
        system("投票结果：${out.name} 被淘汰。")
        if (checkOver()) return true
        return out.role == WolfRole.HUNTER && hunterShoot(out)
    }

    private suspend fun checkOver(): Boolean {
        val result = wolfWinner(alive().map { it.role }) ?: return false
        winner = result
        system("游戏结束！${result}胜利！")
        system("身份公布:\n" + players.joinToString("\n") { "${it.name}: ${it.role.label}" })
        summary = runner.summary(cfg(), log())
        return true
    }

    fun reroll(index: Int) {
        val line = lines.getOrNull(index) ?: return
        val p = line.speaker ?: return
        if (rerolling || p.isUser || p.id in dead || winner != null) return
        rerolling = true
        viewModelScope.launch {
            try {
                val text = speech(p)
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
        val review = players.joinToString("\n") {
            "- ${it.name} (${it.role.label}) - ${if (it.id in dead) "淘汰" else "存活"}"
        }
        val content = "[系统指令：刚刚结束了一局狼人杀，这是游戏复盘。请根据这个复盘内容，以你的角色人设，和用户聊聊刚才的游戏。]\n\n" +
            "狼人杀 - 游戏复盘\n\n胜利方：$result\n游戏天数：$day 天\n\n本局摘要：\n${summary.orEmpty()}\n\n玩家复盘：\n$review"
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            app.db.withTransaction {
                ids.forEach { id ->
                    app.db.messageDao().save(MessageEntity(newId(), id, "user", content, MessageStatus.DONE, now, MessageType.TEXT, ""))
                    app.db.characterDao().touch(id, "狼人杀 - 游戏复盘", now)
                }
            }
            message = "游戏复盘已发送至 ${ids.size} 位AI角色的聊天中"
            screen = "hall"
        }
    }
}
