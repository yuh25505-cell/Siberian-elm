package com.baiyu.phone.domain.game

import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

/** “谁是卧底”的AI请求。照网页版 game-hall.js。失败返回 null，由调用方兜底。 */
class UndercoverRunner(private val client: ChatClient) {

    /** 返回（平民词, 卧底词）。 */
    suspend fun words(cfg: ApiConfig): Pair<String, String>? {
        val o = ask(
            cfg,
            "# 任务\n你是一个“谁是卧底”游戏出题人。请生成一组有趣且有迷惑性的词语。\n\n# 规则\n" +
                "1. 你必须生成两个词语：一个“平民词(civilianWord)”和一个“卧底词(undercoverWord)”。\n" +
                "2. 这两个词语必须属于同一大类，但具体指向不同。例如：牛奶 vs 豆浆，唇膏 vs 口红。\n" +
                "3. 词语必须是常见的2-4个字的中文名词。\n" +
                "4. 你的回复【必须且只能】是一个严格的JSON对象，格式如下:\n{\"civilianWord\": \"...\", \"undercoverWord\": \"...\"}\n" +
                "5. 【绝对禁止】返回任何JSON以外的文本、解释或分析。\n\n现在，请出题。"
        ) ?: return null
        val a = o.optString("civilianWord").trim()
        val b = o.optString("undercoverWord").trim()
        return if (a.isEmpty() || b.isEmpty()) null else a to b
    }

    /** role：civilian、undercover、whiteboard。 */
    private fun head(name: String, persona: String, role: String, word: String, extra: String, targets: String, history: String): String {
        val identity = when (role) {
            "civilian" -> "你是【平民】，你的词是【$word】。你的目标是找出卧底和白板并投票淘汰他们。"
            "undercover" -> "你是【卧底】，你的词是【$word】。你的词和平民的词意思相近但不同。你的任务是【伪装】！仔细听别人的发言，找出他们的共同点，让自己听起来像个好人。"
            else -> "你是【白板】，你没有词语。你的任务是【伪装和猜测】！在轮到你发言之前，【仔细听】前面所有人的描述，【猜出】他们的词语大概是什么，然后给出一个【非常模糊】的描述，让自己听起来和他们是一伙的。"
        }
        return "# 游戏背景: 谁是卧底\n你正在扮演玩家“$name”，你的人设是：“$persona”。\n# 你的身份和任务\n$identity\n你的所有行为都必须符合你的人设和游戏目标。\n" +
            "$extra\n# 当前场上局势\n- 可投票的玩家列表:\n$targets\n- 本轮所有人的发言记录:\n${history.ifBlank { "(暂无发言)" }}\n"
    }

    private fun tail(action: String, format: String) =
        "# 你的行动指令\n$action\n# 输出格式\n你的回复【必须且只能】是一个严格的JSON对象，格式如下:\n$format"

    suspend fun speak(
        cfg: ApiConfig, name: String, persona: String, role: String, word: String,
        targets: String, history: String, round: Int, tie: Boolean,
    ): String? {
        val action = when {
            tie -> "你因为平票正在进行补充发言。请为自己辩解，说服其他人不要投票给你。你的发言要简短有力，符合你的人设和身份。"
            round > 1 -> "游戏进入了第 $round 轮。现在轮到你发言。请根据你的身份和词语，用一句【全新的、和之前轮次不同】的话来描述。你的描述必须是真实的，但要足够模糊。禁止重复他人的描述。"
            else -> "现在是第一轮，轮到你发言。请根据你的身份和词语，用一句话描述。你的描述必须是真实的，但要足够模糊。禁止重复他人的描述。"
        }
        val format = if (tie) "{\"description\": \"你的补充发言...\"}" else "{\"description\": \"你的描述...\"}"
        val o = ask(cfg, head(name, persona, role, word, "", targets, history) + tail(action, format)) ?: return null
        return o.optString("description").ifBlank { "我过。" }
    }

    /** 返回（投给谁的id，null为弃票, 理由）。 */
    suspend fun vote(
        cfg: ApiConfig, name: String, persona: String, role: String, word: String,
        targets: String, history: String,
    ): Pair<String?, String>? {
        val rule = "\n# 【投票铁律：这是最高指令，必须严格遵守】\n在你的 \"reason\" 投票理由中，【绝对禁止】直接或间接提及你自己的词语，或猜测别人的词语是什么。你的理由只能基于对他人【发言描述】的分析。\n"
        val action = "现在是投票环节。请仔细分析【所有玩家的发言】，找出描述最可疑、最偏离主题、或者听起来最心虚的那个人，然后投票给他/她，并给出【简洁且符合逻辑】的理由。或者，如果你觉得信息不足无法判断，也可以选择弃票，并说明你弃票的原因。"
        val o = ask(cfg, head(name, persona, role, word, rule, targets, history) + tail(action, "{\"voteForId\": \"你投票的玩家ID或null\", \"reason\": \"你的投票或弃票理由...\"}")) ?: return null
        val id = if (o.isNull("voteForId")) null else o.optString("voteForId").takeIf { it.isNotBlank() && it != "null" }
        return id to o.optString("reason")
    }

    private suspend fun ask(cfg: ApiConfig, prompt: String): JSONObject? = try {
        val raw = client.complete(cfg, prompt, listOf("user" to "请按规则开始。"))
        JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}
