package com.baiyu.phone.domain

import android.content.Context
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.settings.PetLine
import com.baiyu.phone.data.settings.PetStore
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.coroutines.cancellation.CancellationException

/** 宠物：给AI的提示词、我和角色的互动、和宠物说话。 */
object PetFlow {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val busy = MutableStateFlow<Set<String>>(emptySet())

    /** 正在等宠物回话的角色。 */
    val waiting: StateFlow<Set<String>> = busy

    fun prompt(ctx: Context, cid: String): String {
        val pet = PetStore.get(ctx).of(cid) ?: return ""
        if (!pet.hasKind) return ""
        return buildString {
            append("\n# 关于你们的宠物\n")
            append("- 你们共同养了一只/一株【${pet.type}】，它的名字叫“${pet.name}”。\n")
            append("- 宠物当前状态: 饱食度(${pet.hunger}/100), 心情值(${pet.happiness}/100), ")
            append("对你的亲密度(${pet.toUser}/100), 对Ta的亲密度(${pet.toChar}/100)。\n")
            append("- 你需要关心宠物对你和用户的亲密度。如果发现宠物对用户的亲密度较低，你应该主动与宠物互动来增加好感；")
            append("如果宠物对你自己的亲密度较低，你也可以多和它互动。\n")
            append("- 你可以像真人一样，在聊天中自然地提及它，关心它的状态，或者使用 'interact_with_pet' 指令与它互动，")
            append("【也可以使用 'talk_to_pet' 指令与它对话】。这是一个非常重要的情景，请务必融入你的角色扮演中。\n")
            append("- **与宠物互动**: `{\"type\": \"interact_with_pet\", \"action\": \"feed\" | \"play\" | \"touch\", \"response\": \"你互动后想说的话...\"}`\n")
            append("- **和宠物说话**: `{\"type\": \"talk_to_pet\", \"content\": \"你对它说的话\"}`\n")
        }
    }

    /** 我喂食、玩耍、抚摸。 */
    fun userAct(app: BaiyuApp, cid: String, action: String) {
        scope.launch {
            val pet = PetStore.get(app).update(cid) {
                if (it.hasKind) it.act(action, true) ?: it else it
            } ?: return@launch
            if (!pet.hasKind) return@launch
            val me = myName(app, cid)
            val text = when (action) {
                "feed" -> "$me 喂了 ${pet.name} 一些食物。"
                "play" -> "$me 陪 ${pet.name} 玩了一会儿。"
                else -> "$me 轻轻地抚摸了 ${pet.name}。"
            }
            log(app, cid, "user", "[系统：$text]", "[系统提示：用户刚刚和宠物“${pet.name}”进行了互动：$text。]")
        }
    }

    /** 我和宠物说一句话。 */
    fun talk(app: BaiyuApp, cid: String, words: String) {
        if (cid in busy.value) return
        busy.update { it + cid }
        scope.launch {
            try {
                val pet = PetStore.get(app).update(cid) {
                    it.copy(history = it.history + PetLine("user", "", words))
                } ?: return@launch
                val answer = respond(app, cid)
                log(
                    app, cid, "user",
                    "[系统：你和宠物“${pet.name}”进行了对话。你说：“$words”，它回应：“$answer”。]",
                    "[系统提示：用户刚刚和宠物“${pet.name}”进行了一次对话。用户说：“$words”，宠物回应：“$answer”。]"
                )
            } finally {
                busy.update { it - cid }
            }
        }
    }

    /** 执行角色的宠物指令，返回做了几件。 */
    fun apply(app: BaiyuApp, cid: String, name: String, items: List<JSONObject>): Int {
        val store = PetStore.get(app)
        val pet = store.of(cid) ?: return 0
        if (!pet.hasKind) return 0
        var count = 0
        items.forEach { o ->
            when (o.optString("type")) {
                "interact_with_pet" -> {
                    val action = o.optString("action")
                    val text = when (action) {
                        "feed" -> "$name 喂了 ${pet.name} 一些食物。"
                        "play" -> "$name 陪 ${pet.name} 玩了一会儿。"
                        "touch" -> "$name 轻轻地抚摸了 ${pet.name}。"
                        else -> return@forEach
                    }
                    store.update(cid) { it.act(action, false) ?: it }
                    val reply = o.optString("response").trim()
                    scope.launch {
                        log(app, cid, "assistant", "[系统：$text]", "")
                        if (reply.isNotEmpty()) log(app, cid, "assistant", reply, "", MessageType.TEXT)
                    }
                    count++
                }
                "talk_to_pet" -> {
                    val words = o.optString("content").ifBlank { o.optString("message") }.trim()
                    if (words.isEmpty()) return@forEach
                    scope.launch {
                        store.update(cid) { it.copy(history = it.history + PetLine("char", name, words)) }
                            ?: return@launch
                        val answer = respond(app, cid).ifBlank { "(没有回应)" }
                        log(app, cid, "assistant", "[系统：“$name”对宠物“${pet.name}”说：“$words”，它回应：“$answer”。]", "")
                    }
                    count++
                }
            }
        }
        return count
    }

    /** 让AI扮演宠物回一句，并记进宠物聊天记录。 */
    private suspend fun respond(app: BaiyuApp, cid: String): String {
        val store = PetStore.get(app)
        val pet = store.of(cid) ?: return ""
        val recent = pet.history.takeLast(6).joinToString("\n") {
            val who = when (it.sender) {
                "user" -> "主人"
                "char" -> it.name
                else -> pet.name
            }
            "$who: ${it.content}"
        }
        val system = "你现在正在扮演一只宠物。\n" +
            "# 你的核心设定\n" +
            "- 你的种类: ${pet.type}\n" +
            "- 你的名字: ${pet.name}\n" +
            "- 你的性格和背景故事: ${pet.persona}\n\n" +
            "# 核心规则\n" +
            "1. 你【必须】完全代入你的角色设定进行回复。\n" +
            "2. 你的回复应该是简短、可爱的，符合一只宠物的说话方式（例如，使用拟声词、简单的词汇）。\n" +
            "3. 你的回复【只能是纯文本】，不要包含任何JSON或特殊格式。\n\n" +
            "# 最近的对话\n$recent\n\n现在，请根据上面的对话，继续你的回应。"
        val answer = try {
            ChatClient().complete(
                app.apiSettings.config.value,
                system,
                listOf("user" to "请根据你在系统指令中读到的规则，立即开始你的行动。")
            ).trim()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "（呜...我好像说不出话了...）"
        }
        store.update(cid) { it.copy(history = it.history + PetLine("pet", "", answer)) }
        return answer
    }

    private suspend fun myName(app: BaiyuApp, cid: String): String =
        app.db.characterDao().get(cid)?.myName.orEmpty().ifBlank { "我" }

    private suspend fun log(
        app: BaiyuApp,
        cid: String,
        role: String,
        text: String,
        extra: String,
        type: String = MessageType.PAT
    ) {
        app.db.messageDao().save(
            MessageEntity(newId(), cid, role, text, MessageStatus.DONE, System.currentTimeMillis(), type, extra)
        )
    }
}
