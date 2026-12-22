package com.baiyu.phone.domain.game

import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

/** 狼人杀的AI请求。照网页版 game-hall.js。失败返回 null，由调用方兜底。 */
class WerewolfRunner(private val client: ChatClient) {

    suspend fun act(
        cfg: ApiConfig, name: String, role: WolfRole, persona: String,
        alive: String, log: String, extra: String, task: String, format: String,
    ): JSONObject? = try {
        val prompt = "# 游戏背景: 狼人杀\n# 你的身份和人设\n- **你的名字**: $name\n- **你的角色**: ${role.label}\n- **你的性格人设**: $persona\n\n" +
            "# 当前局势\n- **存活玩家列表**:\n$alive\n- **游戏日志 (这是完整的游戏记录，你必须通读并记住所有信息)**:\n$log\n$extra\n\n" +
            "# 你的任务: $task\n\n# 输出格式: 你的回复【必须且只能】是一个严格的JSON对象，格式如下:\n$format"
        val raw = client.complete(cfg, prompt, listOf("user" to "请按规则行动。"))
        JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    suspend fun summary(cfg: ApiConfig, log: String): String = try {
        val prompt = "# 任务\n你是一位专业的狼人杀复盘分析师。请根据以下完整的游戏日志，用100-150字，客观、精炼地总结本局游戏的【关键事件】和【转折点】。\n\n" +
            "# 核心要求\n- 你的总结需要有逻辑、有条理。\n- 指出关键玩家的行为，例如预言家的查验、女巫的操作、猎人的开枪等。\n- 分析狼人阵营和好人阵营的博弈过程。\n" +
            "- 你的输出【必须且只能】是复盘摘要的纯文本内容，不要包含任何额外的对话或标题。\n\n# 游戏日志\n$log"
        client.complete(cfg, prompt, listOf("user" to "请总结。")).trim()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        "（AI摘要生成失败，请检查网络或API设置）"
    }
}
