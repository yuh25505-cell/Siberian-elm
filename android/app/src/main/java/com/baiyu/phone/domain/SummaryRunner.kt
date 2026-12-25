package com.baiyu.phone.domain

import androidx.room.withTransaction
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.DEFAULT_SUMMARY_PROMPT
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.domain.reply.BubblePreview
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

/** 记忆总结：什么时候该总结、怎么让AI总结、总结存成什么、编辑和删除。照网页版的流程做。 */
class SummaryRunner(private val db: AppDatabase, private val client: ChatClient) {

    private val messages get() = db.messageDao()
    private val characters get() = db.characterDao()

    fun observe(cid: String): Flow<List<MessageEntity>> = messages.summaries(cid)

    /** 每次AI回复结束后调用：够条数了，自动模式直接总结，手动模式只记下“该提醒了”。 */
    suspend fun checkAfterReply(cid: String, cfg: ApiConfig) {
        val c = characters.get(cid) ?: return
        if (!c.summaryEnabled || c.summaryDue) return
        val need = maxOf(1, c.summaryCount)
        if (messages.countSince(cid, c.summaryLastAt) < need) return
        if (c.summaryAuto) {
            try {
                generate(cid, cfg, need)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        } else {
            characters.setSummaryDue(cid, true)
        }
    }

    /** 能总结的聊天条数（指定范围时用来提示 1～多少）。 */
    suspend fun total(cid: String): Int = messages.sinceDone(cid, -1L).size

    /**
     * 生成一条总结。range 不为空时总结第几条到第几条（从 1 数起）。last 不为空时只总结最后 last 条（自动模式），为空时总结自上次以来的全部（手动）。
     * 没有新内容返回 false；接口出错会抛出异常。
     */
    suspend fun generate(cid: String, cfg: ApiConfig, last: Int? = null, range: IntRange? = null): Boolean {
        val c = characters.get(cid) ?: return false
        var rows = messages.sinceDone(cid, if (range == null && last == null) c.summaryLastAt else -1L)
        if (range != null) rows = rows.filterIndexed { i, _ -> i + 1 in range }
        if (last != null) rows = rows.takeLast(last)
        if (rows.isEmpty()) return false

        // 群聊里按发言人写各自的名字
        val names = HashMap<String, String>()
        if (c.isGroup) {
            c.members.split(',').filter { it.isNotBlank() }.forEach { mid ->
                characters.get(mid)?.let { names[mid] = it.name }
            }
        }
        val fmt = SimpleDateFormat("yyyy/M/d HH:mm:ss", Locale.CHINA)
        val body = rows.joinToString("\n") { m ->
            val who = when {
                m.role == "user" -> if (c.isGroup) c.myName.ifBlank { "我" } else "我"
                c.isGroup -> names[m.sender] ?: "成员"
                else -> c.name
            }
            "[${fmt.format(Date(m.createdAt))}] $who: ${BubblePreview.of(m.type, m.content)}"
        }
        val prompt = c.summaryPrompt.ifBlank { DEFAULT_SUMMARY_PROMPT } +
            "\n\n重要提示：每条消息开头都有一个 [时间] 标记。你在总结时，【必须】参考这些时间，" +
            "在总结关键事件时附上对应的时间范围或具体时间点，让总结包含时间线索。" +
            "\n\n--- 对话开始 ---\n$body\n--- 对话结束 ---"

        val text = client.complete(cfg, "", listOf("user" to prompt)).trim()
        if (text.isEmpty()) return false

        // 总结的是旧范围时，“上次总结位置”不往回退
        val end = maxOf(rows.last().createdAt, if (range != null) messages.latestDoneAt(cid) ?: 0L else 0L)
        db.withTransaction {
            messages.save(
                MessageEntity(
                    newId(), cid, "system", text, MessageStatus.DONE,
                    System.currentTimeMillis(), MessageType.SUMMARY, end.toString()
                )
            )
            characters.setSummaryState(cid, end, false)
        }
        return true
    }

    /** 用户看到“总结提醒”点了好：从现在重新开始数条数（和网页版一样）。 */
    suspend fun acknowledge(cid: String) {
        characters.setSummaryState(cid, messages.latestDoneAt(cid) ?: 0L, false)
    }

    suspend fun edit(id: String, text: String) = messages.setContent(id, text)

    /** 把一条总结压成一句话并直接覆盖原文。接口出错会抛出异常。 */
    suspend fun condense(m: MessageEntity, cfg: ApiConfig) {
        val prompt = "请你将以下内容精简为一句话的核心摘要，保留最关键的人物、事件和结论，字数控制在20字以内：" +
            "\n\n--- 内容开始 ---\n${m.content}\n--- 内容结束 ---"
        val text = client.complete(cfg, "", listOf("user" to prompt)).trim()
        if (text.isNotEmpty()) messages.setContent(m.id, text)
    }

    /** 删除一条总结；删的是最新的一条，就把“上次总结位置”退回到前一条的位置。 */
    suspend fun remove(cid: String, m: MessageEntity) {
        val list = messages.summaryList(cid)
        val wasNewest = list.lastOrNull()?.id == m.id
        messages.delete(m.id)
        if (wasNewest) {
            val prev = list.getOrNull(list.size - 2)
            characters.setSummaryState(cid, prev?.extra?.toLongOrNull() ?: 0L, false)
        }
    }
}
