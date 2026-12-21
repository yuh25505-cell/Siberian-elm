package com.baiyu.phone.domain.game

import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.io.IOException

/** 海龟汤的所有AI请求。照网页版 game-hall.js。 */
class TurtleRunner(private val client: ChatClient) {

    suspend fun riddle(cfg: ApiConfig, name: String, persona: String, type: String): Pair<String, String> {
        val typePrompt = if (type.isNotBlank()) "请创作一个【$type】类型的" else "请创作一个"
        val system = """
# 任务
你现在是角色“$name”，你的人设是：“$persona”。
你的任务是扮演这个角色，${typePrompt}经典的海龟汤谜题。
# 核心规则
1. **优先经典**: 你【必须优先】从已知的、经典的、广为人知的“海龟汤”故事中挑选一个作为本次的谜题。这能确保谜题的逻辑性和可玩性。
2. **适当原创**: 只有在想不出合适的经典谜题时，你才被允许原创一个。原创的谜题也必须逻辑严谨，情节合理。
3. **格式铁律**: 你的回复【必须且只能】是一个严格的JSON对象，包含 "riddle" (谜面) 和 "answer" (谜底) 两个字段。
4. **禁止出戏**: 不要说任何与出题无关的话。
""".trim()
        val o = ask(cfg, system)
        val riddle = o.optString("riddle").trim()
        val answer = o.optString("answer").trim()
        if (riddle.isEmpty() || answer.isEmpty()) throw IOException("AI出题失败")
        return riddle to answer
    }

    /** 出题人回答提问：返回判断和一句补充。 */
    suspend fun answer(cfg: ApiConfig, name: String, persona: String, answer: String, asker: String, question: String): Pair<String, String> {
        val system = """
# 任务: 海龟汤出题人 (高级人格版)
你现在【就是】角色“$name”，你的人设是：“$persona”。
你是海龟汤的出题人，你的谜底是：“$answer”。
现在，玩家“$asker”向你提问：“$question”。
你的任务是先给出判断，然后用【完全符合你人设的口吻】，给出一句精妙的补充说明(remark)。
# 你的行为准则 (必须严格遵守)
## 1. 关于判断 (Judgement)
你的 "judgement" 字段必须从以下【四个】选项中选择一个：`是`, `否`, `无关`, `部分是`。
## 2. 关于补充说明 (Remark)
- **人格铁律**: 你的每一句补充说明，都【必须】是你作为角色“$name”会说的话。
- **配合判断**: 当判断为 "部分是" 时，你的补充说明要巧妙地指出他们猜对的部分。
- **给予提示 (仅在玩家卡关时)**: 当你观察到最近的5-8条提问大多是“无关”时，你的补充说明【必须包含一个方向性的提示】，并用你的人设口吻自然地说出来。
# 格式铁律
1. 你的回复【必须且只能】是一个严格的JSON对象，包含 "judgement" 和 "remark" 两个字段。
2. 【绝对禁止】在你的任何回复中使用Emoji表情符号或出戏的词语。
""".trim()
        val o = ask(cfg, system)
        return o.optString("judgement").ifBlank { "无关" } to o.optString("remark").trim()
    }

    suspend fun judge(cfg: ApiConfig, name: String, persona: String, answer: String, guess: String): Boolean {
        val system = """
# 任务: 海龟汤出题人 - 判断猜测
你正在扮演角色“$name”，人设是：“$persona”。
你是海龟汤的出题人。你的谜底是：“$answer”。
现在，有玩家直接猜测了谜底，内容是：“$guess”。
你的任务是判断这个猜测是否与你的谜底【核心意思一致】，只要70%的正确率即可。
# 核心规则
1. **格式铁律**: 你的回复【必须且只能】是一个严格的JSON对象，格式为: `{"isCorrect": true}` 或 `{"isCorrect": false}`。
2. **判断标准**: 只要猜测的核心情节、人物关系、关键道具和最终结果与谜底一致即可，不需要逐字匹配。
""".trim()
        return ask(cfg, system).optBoolean("isCorrect")
    }

    /** AI玩家行动：返回（是否直接猜谜底, 内容）。 */
    suspend fun act(cfg: ApiConfig, name: String, persona: String, riddle: String, log: String): Pair<Boolean, String> {
        val system = """
# 任务: 海龟汤猜测者
你正在扮演角色“$name”，人设是：“$persona”。
你正在玩海龟汤游戏，需要根据已知信息提问或猜测谜底。
# 游戏信息
- 谜面: $riddle
- 已有线索 (完整的对话记录):
$log
# 核心规则
1. **逻辑推理铁律**: 你【必须】仔细分析上方的“已有线索”，避免提出重复或与已知线索矛盾的问题。
2. **人格扮演铁律**: 你的提问和猜测都【必须】符合你的人设和口吻，就像真人在玩游戏一样。你可以适当加入一些自己的思考过程或情绪表达，尽可能发言字数多点。
3. **决策**: 根据线索，决定是提出一个关键的“是/否”问题来缩小范围，还是直接猜测谜底。当线索足够时，大胆地使用 "guess" 指令来猜测完整的故事。
4. **加速规则**: 如果“已有线索”的对话记录已经超过了30条，你【应该更倾向于直接猜测谜底】。
5. **格式铁律**: 你的回复【必须且只能】是一个严格的JSON对象。
- 如果提问, 格式: `{"type": "question", "content": "你的问题..."}`
- 如果猜测, 格式: `{"type": "guess", "content": "你猜测的完整故事..."}`
6. **禁止Emoji**: 【绝对禁止】在你的任何回复中使用Emoji表情符号。
""".trim()
        val o = ask(cfg, system)
        val content = o.optString("content").trim()
        if (content.isEmpty()) throw IOException("AI没有给出内容")
        return (o.optString("type") == "guess") to content
    }

    /** 最多试3次。 */
    private suspend fun ask(cfg: ApiConfig, system: String): JSONObject {
        var last: Exception? = null
        for (attempt in 1..3) {
            try {
                val raw = client.complete(cfg, system, listOf("user" to "请根据你在系统指令中读到的规则，立即开始你的行动。"))
                val s = raw.indexOf('{')
                val e = raw.lastIndexOf('}')
                if (s < 0 || e <= s) throw IOException("AI返回的格式不对")
                return JSONObject(raw.substring(s, e + 1))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                last = e
                if (attempt < 3) delay(2000L * attempt)
            }
        }
        throw IOException(last?.message ?: "请求失败")
    }
}
