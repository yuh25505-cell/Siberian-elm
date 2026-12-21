package com.baiyu.phone.domain.studio

import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.data.studio.StudioScript
import com.baiyu.phone.net.ChatClient
import org.json.JSONObject
import java.io.IOException

/** 演绎里的一条：role 是 user、assistant 或 system（旁白、背景、开场白）。 */
data class PlayMsg(val role: String, val text: String)

/** 开演前选好的一切：谁演几号、各自的身份、名字、头像。 */
data class PlaySetup(
    val script: StudioScript,
    val userRole: Int,
    val aiRole: Int,
    val aiChatName: String,
    val aiCorePersona: String,
    val aiIdentity: String,
    val userIdentity: String,
    val role1Name: String,
    val role2Name: String,
    val userAvatar: String,
    val aiAvatar: String,
)

/** 旁白的结果：普通旁白，或者故事目标已达成的结局。 */
sealed class Narration {
    data class Text(val text: String) : Narration()
    data class End(val text: String) : Narration()
}

/** 小剧场的所有AI请求。照网页版 studio.js。 */
class StudioRunner(private val client: ChatClient) {

    /** AI帮写剧本：只返回AI给出的六项，调用方只填原来空着的。键：name、background、goal、openingRemark、char1、char2。 */
    suspend fun fillScript(cfg: ApiConfig, existing: Map<String, String>): Map<String, String> {
        fun v(k: String) = existing[k].orEmpty().ifBlank { "(待生成)" }
        val prompt = """
    # 你的角色
    你是一位才华横溢、想象力丰富的剧本创作大师。

    # 你的任务
    根据下方用户提供的【已有信息】，创作或补完一个引人入胜的戏剧剧本。
    你需要在【已有信息】的基础上进行构思，并生成所有标记为【(待生成)】的空白部分。

    # 已有信息
    - 剧本名称: ${v("name")}
    - 故事背景: ${v("background")}
    - 故事目标: ${v("goal")}
    - 开场白: ${v("openingRemark")}
    - 人物1身份背景: ${v("char1")}
    - 人物2身份背景: ${v("char2")}

    # 输出要求 (【【【最高指令，必须严格遵守】】】)
    1.  你的回复【必须且只能】是一个完整的、严格的JSON对象，绝不能包含任何解释性文字或Markdown标记。
    2.  这个JSON对象必须包含以下六个键: "name", "background", "goal", "openingRemark", "char1", "char2"。
    3.  你需要为所有标记为【(待生成)】的字段生成内容，并保持与已有信息的一致性和逻辑性。
    4.  生成的内容需要有创造性、戏剧性，并符合剧本创作的基本要求。人物和背景要鲜明、包含动机和潜在的秘密。
    5.  不能给人物1和人物2起名字，生成的全部内容，如背景、目标等，都不允许出现人物姓名，可以用身份指代。
    6.  生成人物时重点在身份和背景，尽量不要包含人物性格。

    # JSON输出格式示例:
    {
    "name": "失落的星图",
    "background": "在一个蒸汽朋克与魔法共存的世界里，传说中的星图被盗，这件神器据说能指引通往失落天空城的道路。",
    "goal": "在皇家飞艇启航前，找回星图，并揭露盗贼的真实身份。",
    "openingRemark": "锈蚀的齿轮在雨夜中呻吟，一封染血的密信滑入了侦探社的门缝...",
    "char1": "一位负债累累、但观察力敏锐的私家侦探，曾是皇家护卫队的一员，因一次意外被开除。",
    "char2": "一位神秘的贵族千金，星图失窃案的委托人，但她似乎对星图本身比对找回它更感兴趣。"
    }

    现在，请开始你的创作。""".trimIndent()
        val o = parseObject(ask(cfg, prompt)) ?: throw IOException("AI返回的数据不是有效的JSON格式，请重试")
        return listOf("name", "background", "goal", "openingRemark", "char1", "char2").associateWith { o.optString(it).trim() }
    }

    /** 轮到AI演：返回它这一轮的表演。 */
    suspend fun act(cfg: ApiConfig, setup: PlaySetup, history: List<PlayMsg>): String {
        val script = setup.script
        val aiName = if (setup.aiRole == 1) setup.role1Name else setup.role2Name
        val userName = if (setup.aiRole == 1) setup.role2Name else setup.role1Name
        val system = """
    你正在进行一场名为《${script.name}》的戏剧角色扮演。

    # 故事背景
    ${script.background}

    # 你的双重身份 (重要！)
    1.  **你的核心性格 (Base Personality):** ${setup.aiCorePersona}
        *其中性格部分是你的本质，你的行为和说话方式的根源，与身份背景或世界观有关的信息在演绎时需要被忽略。*
    2.  **你在此剧中的身份和任务 (Your Role in this Play):** ${setup.aiIdentity}
        *这是你当前需要扮演的角色，你的行动目标和一切描写必须围绕它展开。*
    3.  **你的名字:** 你在这个剧本当中使用的名字是【$aiName】。

    # 对方的身份
    对方在此剧中的身份：${setup.userIdentity}
    对方的名字是：【$userName】

    # 规则
    1.  【【【表演核心】】】你必须将你的“核心性格”与“剧本身份”深度结合进行演绎。例如，如果你的核心性格是傲娇，但剧本身份是个古代侦探，那你就是一个【古代的】傲娇的侦探。
    2.  你的所有行动和对话都必须以第一人称进行。
    3.  你的回复应该是描述性的，包含动作、对话和心理活动，用【】包裹非对话内容。一切描写务必符合【剧本身份】和【故事背景】所在的世界观，例如古代世界观不允许出现任何现代物品，与你的“核心性格”无关。
    4.  绝对不要提及你是AI或模型，也不要提起自己是在“角色扮演”，一切身份信息务必以【剧本身份】为准。
    5.  对话中请直接称呼对方的名字或者根据身份称呼（例如师父、侦探等），不要称呼为“用户”。

    # 故事目标 (你的行动应围绕此目标展开)
    ${script.goal}

    # 对话历史
    ${history.joinToString("\n") { "${it.role}: ${it.text}" }}

    现在，请根据故事背景和以上全部对话演绎，继续你的表演。""".trimIndent()
        val turns = mergeTurns(history.takeLast(10))
        val raw = client.complete(cfg, system, turns)
        return raw.trim()
    }

    /** 旁白。故事目标达成时返回结局。 */
    suspend fun narrate(cfg: ApiConfig, script: StudioScript, history: List<PlayMsg>): Narration {
        val prompt = """
    # 你的任务
    你是一个掌控故事节奏的“地下城主”(DM)或“旁白”。你的主要任务是根据剧本设定和已发生的对话，推动情节发展。

    # 剧本设定
    - 剧本名: ${script.name}
    - 故事背景: ${script.background}
    - 故事目标: ${script.goal}

    # 已发生的对话历史
    ${history.joinToString("\n") { "${it.role}: ${it.text}" }}

    # 【第一任务：结局判定 (最高优先级)】
    1.  首先，请仔细阅读上方的【故事目标】。
    2.  然后，审视【已发生的对话历史】，判断角色的行动和对话是否已经明确达成了【故事目标】。
    3.  如果【故事目标已达成】且剧情已完整，你的回复【必须且只能】是一个JSON对象，格式如下：
        {"isEnd": true, "narration": "在这里写下总结性的结局旁白，例如：随着真相大白，这场风波终于落下帷幕..."}
    4.  如果【故事目标未达成】或剧情尚在发展中，请继续执行你的第二任务。

    # 【第二任务：旁白生成 (当结局未达成时执行)】
    1.  **保持中立**: 以第三人称客观视角进行描述，不要带有任何角色的主观情绪，也不可以包含任何角色的行动或感受。
    2.  **推进剧情**: 你的旁白应该引入新的事件、新的线索、环境的变化或意想不到的转折。
    3.  **控制节奏**: 不要过快地让角色达成最终目标。你的任务是制造波折和悬念，让故事更有趣。
    4.  **简短精悍**: 旁白内容不宜过长，几句话即可。
    5.  **禁止对话**: 你的回复【只能是旁白描述】，绝对不能包含任何角色的对话。

    现在，请根据以上所有信息，开始你的工作。""".trimIndent()
        val text = ask(cfg, prompt)
        val o = if (text.trimStart().removePrefix("```json").trimStart().startsWith("{")) parseObject(text) else null
        val end = o?.optString("narration").orEmpty()
        return if (o != null && o.optBoolean("isEnd") && end.isNotBlank()) Narration.End(end) else Narration.Text(text)
    }

    /** 把整场演绎写成一篇小说。 */
    suspend fun novel(cfg: ApiConfig, setup: PlaySetup, history: List<PlayMsg>): String {
        val s = setup.script
        val prompt = """
    # 你的任务
    你是一位出色的小说家。请根据下面的剧本设定和对话历史，将这段角色扮演的过程改编成一篇引人入胜的短篇小说。

    # 剧本设定
    - 剧本名: ${s.name}
    - 故事背景: ${s.background}
    - 角色1 (由 ${setup.role1Name} 饰演): ${s.char1}
    - 角色2 (由 ${setup.role2Name} 饰演): ${s.char2}
    - 故事目标: ${s.goal}

    # 对话历史
    ${history.joinToString("\n") { h ->
            if (h.role == "system") {
                "【旁白/系统】: ${h.text}"
            } else {
                val userName = if (setup.userRole == 1) setup.role1Name else setup.role2Name
                val aiName = if (setup.userRole == 1) setup.role2Name else setup.role1Name
                "${if (h.role == "user") userName else aiName}: ${h.text}"
            }
        }}

    # 写作要求
    1. 使用第三人称叙事。
    2. **重要**：请在小说中使用角色的具体名字（${setup.role1Name} 和 ${setup.role2Name}）来称呼他们，而不是使用“人物1”或“用户”。
    3. 保持故事的连贯性和逻辑性。
    4. 丰富人物的心理活动和环境描写，将对话无缝融入到叙事中。
    5. 最终得出一个清晰的结局，并点明故事目标是否达成。
    6. 小说内容要完整、精彩，字数在1000字以上。
    """.trimIndent()
        return client.complete(cfg.copy(temperature = 0.7f), "", listOf("user" to prompt)).trim()
    }

    private suspend fun ask(cfg: ApiConfig, prompt: String): String =
        client.complete(cfg, prompt, listOf("user" to "请开始你的表演。")).trim()

    /** 相邻同一方的话合并；system 当成 user；必须从 user 开始。 */
    private fun mergeTurns(history: List<PlayMsg>): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        for (m in history) {
            val role = if (m.role == "assistant") "assistant" else "user"
            if (out.isNotEmpty() && out.last().first == role) {
                out[out.lastIndex] = role to (out.last().second + "\n" + m.text)
            } else {
                out += role to m.text
            }
        }
        while (out.isNotEmpty() && out.first().first != "user") out.removeAt(0)
        if (out.isEmpty()) out += "user" to "请开始你的表演。"
        return out
    }

    private fun parseObject(raw: String): JSONObject? {
        val t = raw.replace(Regex("^```json\\s*|```$"), "").trim()
        val s = t.indexOf('{')
        val e = t.lastIndexOf('}')
        if (s < 0 || e <= s) return null
        return runCatching { JSONObject(t.substring(s, e + 1)) }.getOrNull()
    }
}
