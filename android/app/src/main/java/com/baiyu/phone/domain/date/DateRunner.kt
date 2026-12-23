package com.baiyu.phone.domain.date

import com.baiyu.phone.data.date.DateStore
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** 约会进行中的状态：三个数值都是 0~100。 */
data class DateValues(val romance: Int = 0, val lust: Int = 0, val completion: Int = 0)

/** AI每一轮给回来的东西：一段故事、几个选项、数值变化、是不是该结束了、选中的立绘描述。 */
data class DateTurn(
    val story: String,
    val choices: List<String>,
    val values: DateValues,
    val over: Boolean,
    val sprite: String = "",
)

/** 开约会前要给AI看的人物资料。 */
data class DateRole(
    val name: String,
    val persona: String,
    val myPersona: String,
    val worldBooks: String,
    val recentChat: String,
)

/** 约会大作战的所有AI请求。照网页版 date.js。 */
class DateRunner(private val client: ChatClient) {

    /** 让AI策划 3~5 个新场景，返回 (名字, 花费, 场景图描述)。 */
    suspend fun scenes(cfg: ApiConfig): List<Triple<String, Int, String>> {
        val prompt = """
# 任务
你是一位顶级约会策划师，尤其擅长营造浪漫氛围。请为我策划 3-5 个适合情侣的、日常且极具浪漫情调的约会场景。

# 核心规则
1.  **场景风格**: 场景必须是现实生活中可以实现的，但要富有想象力和浪漫气息。**绝对禁止**任何黑暗、恐怖或令人不适的元素。
2.  **场景多样性**: 请包含多种类型的地点，例如：
    -   **户外**: 公园、海边、路边小吃摊。
    -   **室内**: 温馨的咖啡馆、艺术展、书店。
    -   **住宿**: 普通的温馨酒店、电竞酒店、甚至可以来点新奇的情趣酒店。
3.  **格式铁律**: 你的回复【必须且只能】是一个严格的JSON数组，直接以'['开头, 以']'结尾。
4.  **内容要求**: 每个场景对象【必须】包含以下三个字段:
    -   "name": (字符串) 一个充满浪漫想象的日常约会场景名称 (例如: "星空下的电竞双排夜", "微醺路边摊的夏日晚风", "私语书店的角落")。
    -   "cost": (数字) 一个代表浪漫程度的虚拟花费 (例如: 288, 520, 999)。
    -   "imagePrompt": (字符串) 一个用于文生图的、纯英文的、详细的【纯风景或静物】描述，用于生成场景图片。【绝对不能包含人物、情侣或任何人】。图片风格必须是【浪漫唯美的】。

# JSON输出格式示例:
[
    {
        "name": "雨后公园的七彩霓虹",
        "cost": 188,
        "imagePrompt": "a peaceful park after rain, wet cobblestone path reflecting neon city lights, rainbow puddle, glowing lanterns on trees, beautiful, aesthetic, anime style, masterpiece, vibrant colors"
    }
]
""".trimIndent()
        val raw = client.complete(cfg.copy(temperature = 1.1f), "", listOf("user" to prompt))
        val arr = parseArray(raw) ?: throw IOException("AI返回的数据不是有效的数组。")
        val out = ArrayList<Triple<String, Int, String>>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name").trim()
            if (name.isEmpty()) continue
            out += Triple(name, o.optInt("cost", 520).coerceAtLeast(0), o.optString("imagePrompt"))
        }
        if (out.isEmpty()) throw IOException("AI返回的数据不是有效的数组。")
        return out
    }

    /** 推进一轮剧情。userAction 为 null 表示刚开场。history 是已发生的故事（含我的选择）。 */
    suspend fun next(
        cfg: ApiConfig,
        role: DateRole,
        sceneName: String,
        values: DateValues,
        history: List<String>,
        userAction: String?,
        passion: Boolean = false,
    ): DateTurn {
        val wb = if (role.worldBooks.isBlank()) "" else "\n# 核心世界观设定 (你必须严格遵守)\n${role.worldBooks}\n"
        val recent = "\n# 最近聊天记录摘要 (这是你们约会前的对话，供你参考)\n${role.recentChat}\n"
        val action = userAction ?: "start"
        val custom = DateStore.customPrompt()
        val style = DateStore.customStyle().ifBlank {
            "你的回复必须是【第三人称】的旁白，详细描绘场景、角色的动作、神态、心理活动以及对话。让用户感觉像在看小说。"
        }
        val sprites = DateStore.activeSprites()
        val spriteContext = if (sprites.isEmpty()) "" else
            "\n# 可用角色立绘\n你有一个立绘库，请根据当前情景选择一个最能表达角色“${role.name}”心情和动作的立绘描述。\n" +
                sprites.joinToString("\n") { "- [描述: ${it.description}]" } + "\n"
        val spriteField = if (sprites.isEmpty()) "" else "\"sprite\": \"【从上方列表中选择一个最合适的描述，并填在这里】\","
        val system = """
# 角色扮演：恋爱互动小说游戏引擎
你现在是一个顶级的恋爱互动小说游戏引擎。你的任务是根据用户选择，推动一个浪漫约会故事的发展。
## 故事背景
- **你的角色**: 你将扮演角色“${role.name}”。
- **你的角色人设**: ${role.persona}
$custom
- **用户的人设**: ${role.myPersona}
- **约会场景**: $sceneName
$spriteContext
$wb
$recent
## 当前约会状态 (重要参考)
- **浪漫值**: ${values.romance}/100
- **性欲值**: ${values.lust}/100
- **约会完成度**: ${values.completion}%

## 核心规则
1.  **沉浸式叙事**: $style
2.  **提供选择**: 在每段叙事后，你【必须】提供 2-4 个供用户选择的行动或对话选项。
3.  **【【【智能评分铁律】】】**: 你【必须】根据当前的故事进展、用户的选择以及你的回应，对本次互动的“质量”进行评估，并给出三个数值的【增加值】。
    - "romance" (浪漫值): 如果互动是甜蜜、温馨或感人的，可以增加5-15分。
    - "lust" (性欲值): 如果互动包含挑逗、暗示或身体接触，可以增加5-15分。
    - "completion_increase" (完成度增加值): 这是一个【可正可负】的数值。
        - 正面互动: 如果用户的选择让关系升温，给一个正数，范围在 3到10 之间。
        - 负面互动: 如果用户的选择很煞风景、粗鲁或导致尴尬，给一个【负数】，范围在 -10到-1 之间，表示约会进度倒退。
        - 平淡互动: 如果互动很平淡或只是过渡，可以给 0 或 1-2 分。
4.  **【【【结束时机铁律】】】**: 当你认为故事已经发展到一个完美的、可以自然结束的节点时（例如：互相道别、回到家中），并且总完成度已接近100%，你【必须】将 "isDateOver" 字段设置为 true。
5.  **【【【格式铁律】】】**: 你的回复【必须且只能】是一个严格的JSON对象，格式如下:
    {
    $spriteField
    "story": "【这里是你的叙事内容...】",
    "choices": [
        "【选项1的文字描述】",
        "【选项2的文字描述】"
    ],
    "valuesUpdate": {
        "romance": 5,
        "lust": 0,
        "completion_increase": 8
    },
    "isDateOver": false
    }
## 故事历史 (供你参考)
${history.joinToString("\n")}
现在，请根据用户的最新选择“$action”，生成下一段故事、新的选项和智能评分。
""".trimIndent()
        val prompt = if (!passion) system else passionPrompt(role, custom, style, spriteContext, spriteField, sceneName, values, history, action)
        val raw = client.complete(cfg.copy(temperature = if (passion) 1.0f else 0.9f), prompt, listOf("user" to "请继续。"))
        val o = parseObject(raw) ?: throw IOException("AI返回的数据格式不正确。")
        val story = o.optString("story").trim()
        val ch = o.optJSONArray("choices")
        if (story.isEmpty() || ch == null) throw IOException("AI返回的数据格式不正确。")
        val choices = List(ch.length()) { ch.optString(it).trim() }.filter { it.isNotEmpty() }
        val up = o.optJSONObject("valuesUpdate")
        val nv = DateValues(
            (values.romance + (up?.optInt("romance") ?: 0)).coerceIn(0, 100),
            (values.lust + (up?.optInt("lust") ?: 0)).coerceIn(0, 100),
            (values.completion + completionStep(up, passion)).coerceIn(0, 100),
        )
        val sprite = o.optString("sprite").trim().removeSurrounding("[", "]").removePrefix("描述:").trim()
        return DateTurn(story, choices, nv, o.optBoolean("isDateOver"), sprite)
    }

    /** 完成度变化。激情剧情里AI没给或给0时，按网页版至少加 1。 */
    private fun completionStep(up: JSONObject?, passion: Boolean): Int {
        val v = up?.optInt("completion_increase") ?: 0
        return if (passion && v == 0) 1 else v
    }

    /**
     * 激情剧情（欲望值满后接上的那一段）。照网页版的流程：单独一套提示词、欲望值继续涨、
     * AI说结束就结束（不要求完成度满）。
     * 笔触只写到亲密氛围、情绪和肢体接触，不写露骨细节；想要别的写法，可以在约会设置的
     * 专属提示词、文风里自己加，会一起带进来。
     */
    private fun passionPrompt(
        role: DateRole,
        custom: String,
        style: String,
        spriteContext: String,
        spriteField: String,
        sceneName: String,
        values: DateValues,
        history: List<String>,
        action: String,
    ): String {
        val wb = if (role.worldBooks.isBlank()) "" else "\n# 核心世界观设定 (你必须严格遵守)\n${role.worldBooks}\n"
        return """
# 角色扮演：成人向恋爱互动小说游戏引擎
你现在是一个成人向的恋爱互动小说游戏引擎。你的任务是根据用户选择，续写一段已经发展到最亲密时刻的浪漫约会故事。
## 故事背景
- **你的角色**: 你将扮演角色“${role.name}”。
- **你的角色人设**: ${role.persona}
$custom
- **用户的人设**: ${role.myPersona}
- **约会场景**: $sceneName
$spriteContext
$wb
## 当前约会状态 (重要参考)
- **浪漫值**: ${values.romance}/100
- **性欲值**: ${values.lust}/100
- **约会完成度**: ${values.completion}%

## 核心规则
1.  **沉浸式叙事**: $style
    # 激情剧情指令 (最高优先级)
    接下来的故事进入双方情感与身体都最亲近的阶段。双方都是自愿的成年人。请用细腻、有张力的笔触描写气氛、身体接触、呼吸与心跳、对话和内心感受，让故事自然地走向高潮。笔触保持含蓄，点到为止，不写露骨的身体细节。叙事必须连贯、自然，符合角色性格。
2.  **提供选择**: 在每段叙事后，你【必须】提供 2-4 个供用户选择的、符合当前情景的行动或对话选项。
3.  **智能评分**: 你【必须】根据当前的故事进展、用户的选择以及你的回应，给出三个数值的【增加值】。
    - "romance" (浪漫值): 如果互动是甜蜜、温馨或感人的，可以增加5-15分。
    - "lust" (性欲值): 因为已经进入激情剧情，此项应该持续增加，范围在10-25分之间。
    - "completion_increase" (完成度增加值): 用户的选择让关系升温给 3到10 之间的正数；很煞风景给 -10到-1 之间的负数。
4.  **【【【结束时机铁律】】】**: 当故事发展到一个**自然且满足的结局**时（例如：温存、相拥而眠、约定下次再见等），你【必须】将 "isDateOver" 字段设置为 true 来结束本次约会。这是结束的唯一方式。**不要无限地进行下去。**
5.  **格式铁律**: 你的回复【必须且只能】是一个严格的JSON对象，格式如下:
    {
    $spriteField
    "story": "【这里是你的叙事内容...】",
    "choices": [
        "【选项1的文字描述】",
        "【选项2的文字描述】"
    ],
    "valuesUpdate": {
        "romance": 5,
        "lust": 15,
        "completion_increase": 7
    },
    "isDateOver": false
    }
## 故事历史 (供你参考)
${history.joinToString("\n")}

现在，请根据用户的最新选择“$action”，生成下一段故事、新的选项和智能评分。
""".trimIndent()
    }

    private fun clean(raw: String) = raw.replace(Regex("^```json\\s*|```$"), "").trim()

    private fun parseObject(raw: String): JSONObject? {
        val t = clean(raw)
        val s = t.indexOf('{')
        val e = t.lastIndexOf('}')
        if (s < 0 || e <= s) return null
        return runCatching { JSONObject(t.substring(s, e + 1)) }.getOrNull()
    }

    private fun parseArray(raw: String): JSONArray? {
        val t = clean(raw)
        val s = t.indexOf('[')
        val e = t.lastIndexOf(']')
        if (s >= 0 && e > s) runCatching { return JSONArray(t.substring(s, e + 1)) }
        return parseObject(raw)?.let { o ->
            o.keys().asSequence().map { o.opt(it) }.filterIsInstance<JSONArray>().firstOrNull()
        }
    }
}
