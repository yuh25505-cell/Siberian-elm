package com.baiyu.phone.domain

import android.content.Context
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.files.AvatarStore
import com.baiyu.phone.data.settings.Nai
import com.baiyu.phone.data.settings.NaiRole
import com.baiyu.phone.domain.reply.Bubble
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** 聊天里的 NovelAI 出图：给 AI 的指令、按提示词画图、失败时换成文字。 */
class NaiDraw(private val ctx: Context) {

    /** 生图开关开着时拼到提示词后面。 */
    fun prompt(group: Boolean): String {
        if (!Nai.load(ctx).enabled) return ""
        val name = if (group) "\"name\": \"你的角色名\", " else ""
        return """

- **【NovelAI图片分享】**: `{"type": "naiimag", $name"prompt": "详细的英文描述词..."}`
    - 【禁止暴露这是novelai生成的图片！】
    - **关于prompt的撰写**：根据当前对话、你的人设或想表达的情感和氛围来写，专注于描述画面内容本身。
    - 使用场景：当你想要基于当前情景分享一张图片时使用。
    - 不要频繁使用，只在真正想分享图片的时候使用。
"""
    }

    /** 画一张图存下来，返回路径。prompt 是 AI 写的那段，后面接上角色或系统的提示词。 */
    suspend fun image(cid: String, prompt: String): String = withContext(Dispatchers.IO) {
        val settings = Nai.load(ctx)
        if (settings.key.isBlank()) error("请先配置 NovelAI API Key")
        val (positive, negative) = NaiRole.prompts(ctx, cid)
        AvatarStore(ctx).saveBytes(Nai.generate(settings, "$prompt, $positive", negative))
    }

    /** 把出图气泡补上图片；失败就变成一条说明文字。 */
    suspend fun fill(b: Bubble, cid: String): Bubble {
        if (b.type != MessageType.NAI_IMAGE) return b
        return try {
            b.copy(extra = image(cid, b.content))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            b.copy(type = MessageType.TEXT, content = "[图片生成失败: ${e.message ?: "网络出错"}]")
        }
    }
}
