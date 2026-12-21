package com.baiyu.phone.domain.game

import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.json.JSONObject

data class GuessReply(val text: String, val over: Boolean = false, val isGuess: Boolean = false)

/** “你说我猜”的AI请求。照网页版 game-hall.js。 */
class GuessRunner(private val client: ChatClient) {

    private fun head(name: String, persona: String, user: String, history: String) =
        "# 你的任务\n你正在扮演角色“$name”，人设是：“$persona”。\n你正在和“$user”玩“你说我猜”游戏。\n" +
            "你的所有发言都【必须】严格符合你的人设和口吻，让整个过程像一次真实的聊天互动。\n\n# 游戏历史 (最近的对话)\n$history\n"

    /** 返回（谜底, 第一条提示），失败返回 null。 */
    suspend fun newWord(cfg: ApiConfig, name: String, persona: String, user: String): Pair<String, String>? {
        val prompt = head(name, persona, user, "") +
            "# 你的行动指令\n1. 根据你的人设，想一个常见的、2-5个字的中文词语作为谜底。\n2. 为这个词语，给出你的【第一条】符合人设的、有趣的提示。\n" +
            "3. 你的回复【必须且只能】是一个严格的JSON对象，包含 \"secretWord\" 和 \"firstHint\" 两个字段。\n\n" +
            "# JSON输出格式示例:\n{\"secretWord\": \"月亮\", \"firstHint\": \"【指了指天上】晚上才能看到的东西哦，圆圆的，亮亮的~\"}"
        val o = ask(cfg, prompt) ?: return null
        val word = o.optString("secretWord").trim()
        return if (word.isEmpty()) null else word to o.optString("firstHint")
    }

    suspend fun reply(
        cfg: ApiConfig, name: String, persona: String, user: String, history: String,
        userGives: Boolean, word: String, input: String,
    ): GuessReply {
        val rules = if (userGives) {
            "# 游戏规则\n你是猜题人，用户正在描述一个词语，你需要根据提示猜出这个词。\n用户刚刚给你的新提示是：“$input”。\n" +
                "# 你的行动指令\n1. 综合分析【游戏历史】中用户给出的【所有提示】。\n2. 根据所有线索，进行【一次】猜测。\n" +
                "3. 【人设扮演铁律】你的猜测【必须】符合你的人设和口吻。你可以加入你的思考过程、情绪，甚至可以【对用户的提示进行吐槽】。\n" +
                "4. 【趣味性指令】为了逗弄用户，你可以【故意给出一些有趣的、沾点边但明显错误的答案】，然后再给出你认为最可能的答案。但这只是偶尔的调剂，你的最终目的还是要猜对。\n" +
                "5. 【绝对禁止】你【不能】再向用户提问，你的任务是直接猜测。\n6. 你的回复【必须且只能】是一个严格的JSON对象。\n" +
                "# JSON输出格式 (注意：你无法判断自己是否猜对，所以永远使用这个格式)\n" +
                "{\"type\": \"guess\", \"text\": \"【假装恍然大悟】哦~我知道了，是“电饭煲”对不对？...好吧好吧不逗你了，我猜是...[你的真实猜测]\"}"
        } else {
            "# 游戏规则\n你是出题人，你的谜底是【$word】。\n用户刚刚的猜测是：“$input”。\n" +
                "# 你的行动指令\n1. 首先判断用户的猜测是否正确。\n2. 如果用户猜对了，游戏结束。\n" +
                "3. 如果用户猜错了，你【必须】根据用户的错误猜测，给出【下一条】新的、更具针对性的提示，引导他们。\n" +
                "4. 【人设扮演铁律】你的所有提示都【必须】符合你的人设和口吻，可以加入动作、表情、语气词，甚至可以对用户【笨笨的猜测进行一些俏皮的吐槽】，让游戏更有趣。\n" +
                "5. 你的回复【必须且只能】是一个严格的JSON对象。\n# JSON输出格式\n" +
                "- 如果猜对了: {\"type\": \"game_over\", \"winner\": \"user\", \"reason\": \"恭喜你猜对啦！就是【$word】！\"}\n" +
                "- 如果猜错了: {\"type\": \"hint\", \"text\": \"【叹气】不对哦，再想想。提示是：[在这里写你的新提示]\"}"
        }
        val o = ask(cfg, head(name, persona, user, history) + rules)
            ?: return GuessReply("【叹了口气】抱歉，我的网络好像出问题了，试了好几次都没连上...")
        return when (o.optString("type")) {
            "game_over" -> GuessReply(o.optString("reason").ifBlank { "恭喜你猜对啦！就是【$word】！" }, over = true)
            "guess" -> GuessReply(o.optString("text"), isGuess = true)
            "hint" -> GuessReply(o.optString("text"))
            else -> GuessReply("我好像有点跑神了，我们说到哪了？")
        }
    }

    /** 最多试3次，都失败返回 null。 */
    private suspend fun ask(cfg: ApiConfig, system: String): JSONObject? {
        for (attempt in 1..3) {
            try {
                val raw = client.complete(cfg, system, listOf("user" to "请根据你在系统指令中读到的规则，立即开始你的行动。"))
                return JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (attempt < 3) delay(1500L * attempt)
            }
        }
        return null
    }
}
