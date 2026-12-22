package com.baiyu.phone.domain.game

import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

/** 剧本杀的AI请求。照网页版 game-hall.js。 */
class ScriptKillRunner(private val client: ChatClient) {

    suspend fun act(
        cfg: ApiConfig, name: String, persona: String, role: SkRole, clues: List<SkClue>,
        phase: String, log: String, task: String, players: String, format: String,
    ): JSONObject? = try {
        val prompt = "# 任务: 剧本杀角色扮演\n# 你的双重身份 (必须严格遵守)\n" +
            "1.  **你的本体**: 你的真实身份是 **$name**，你的核心性格是：**$persona**。\n" +
            "2.  **你的剧本角色**: 在这场游戏中，你需要扮演角色 **【${role.name}】**。\n" +
            "    -   **剧本身份设定**: ${role.description}\n    -   **你的故事线 (时间线)**: ${role.storyline}\n    -   **剧本秘密任务**: ${role.tasks}\n\n" +
            "# 你已掌握的线索:\n${clues.joinToString("\n") { "- ${it.description}" }.ifEmpty { "(暂无线索)" }}\n\n" +
            "# 当前游戏阶段: $phase\n# 游戏日志 (最近50条):\n$log\n# 你的行动指令\n$task\n" +
            "# 存活玩家列表:\n$players\n# 输出格式: 你的回复【必须且只能】是一个严格的JSON对象，格式如下:\n$format"
        val raw = client.complete(cfg, prompt, listOf("user" to "请按规则行动。"))
        JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    suspend fun summary(cfg: ApiConfig, killer: String, log: String): String = try {
        val prompt = "# 任务\n你是一位专业的剧本杀复盘DM。请根据以下完整的游戏日志，用200字左右，客观、精炼地总结本局游戏的【关键事件】、【重要线索】和【玩家逻辑】。\n\n" +
            "# 核心要求\n- 你的总结需要有逻辑、有条理，像一个真正的游戏复盘。\n- 点出关键线索是如何被发现和利用的。\n- 分析凶手($killer)是如何隐藏自己的，以及好人阵营的推理亮点或误区。\n" +
            "- 你的输出【必须且只能】是复盘摘要的纯文本内容，不要包含任何额外的对话或标题。\n\n# 游戏日志\n$log"
        client.complete(cfg, prompt, listOf("user" to "请总结。")).trim()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        "（AI摘要生成失败，请检查网络或API设置）"
    }
}
