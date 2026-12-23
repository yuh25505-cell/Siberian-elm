package com.baiyu.phone.domain.tukey

import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.data.tukey.TukeyRecord
import com.baiyu.phone.data.tukey.TukeyState
import com.baiyu.phone.data.tukey.TukeyStore
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 记账群聊里成员对记账的评论。照网页版 checkAndTriggerAiReply / triggerAccountingAiResponse。 */
class TukeyReplyRunner(private val store: TukeyStore, private val client: ChatClient) {

    /** 还没被回复的记账，数量够了回复设置里的“每几笔回一次”才回；不够返回空。 */
    fun dueRecords(ts: TukeyState): List<TukeyRecord> {
        val group = ts.group ?: return emptyList()
        val unreplied = ts.records.filter { !it.isRepliedTo }
        return if (unreplied.size >= group.reply.threshold) unreplied else emptyList()
    }

    /** 给这些记账生成成员的评论并存下来。没有人需要回复时什么也不做；出错抛 IOException，由界面提示。 */
    suspend fun reply(records: List<TukeyRecord>, cfg: ApiConfig) {
        if (records.isEmpty()) return
        val ts = store.value.value
        val group = ts.group ?: return
        if (!cfg.ready) throw IOException("请先在API设置中配置好才能触发AI回复哦！")

        val rs = group.reply
        val members = when (rs.mode) {
            "random" -> group.members.shuffled().take(rs.randomCount.coerceAtLeast(1))
            "specific" -> group.members.filter { it.id in rs.specificMemberIds }
            else -> group.members
        }
        if (members.isEmpty()) return

        val fmt = SimpleDateFormat("yyyy/M/d HH:mm:ss", Locale.CHINA)
        val recordsText = records.joinToString("\n") { r ->
            val kind = if (r.type == "expense") "支出" else "收入"
            "- [${fmt.format(Date(r.timestamp))}] $kind ${String.format(Locale.US, "%.2f", r.amount)}元, 分类: ${r.category}, 备注: ${r.remarks.ifBlank { "无" }}"
        }
        val membersText = members.joinToString("\n") { "- ${it.name} (人设: ${it.persona})" }
        val settings = ts.settings
        val prompt = """
# 角色
你是一个多角色扮演AI，在一个记账群聊中。

# 用户信息 (这是账单的记录者)
- 用户名: ${settings.username}
- 职业: ${settings.profession.ifBlank { "未设定" }}

# 任务
群里的用户刚刚记录了以下几笔账单。请你根据下方指定的角色列表及其人设，以及用户的职业信息，为他们每个人生成对这些账单的评论。

# 待评论的账单
$recordsText

# 你需要扮演的角色 (及人设)
$membersText

# 回复规则
1.  你的回复【必须严格符合】每个角色的人设。
2.  你的回复可以结合用户的【职业】进行评论，让对话更真实。例如，如果用户是学生，可以说“学生党花钱真大方呀”；如果是白领，可以说“看来这个月工资不错嘛”。
3.  你的回复【必须】是一个JSON数组，每个对象代表一个角色的评论。
4.  【格式铁律】: `[{"charName": "角色A的名字", "comment": "角色A的评论内容"}, {"charName": "角色B的名字", "comment": "角色B的评论内容"}]`
5.  评论内容要简短、口语化，像真实的群聊一样。

现在，请开始生成评论。
""".trim()

        val raw = client.complete(cfg, "", listOf("user" to prompt))
        val s = raw.indexOf('[')
        val e = raw.lastIndexOf(']')
        val arr = (if (s >= 0 && e > s) runCatching { JSONArray(raw.substring(s, e + 1)) }.getOrNull() else null)
            ?: throw IOException("AI返回了无效的格式，请重试")

        val picked = ArrayList<Pair<String, String>>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val member = group.members.firstOrNull { it.name == o.optString("charName") } ?: continue
            val comment = o.optString("comment")
            if (comment.isNotBlank()) picked.add(member.id to comment)
        }
        store.addReplies(records.map { it.id }, picked)
    }
}
