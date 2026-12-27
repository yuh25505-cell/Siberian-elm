package com.baiyu.phone.domain.call

import com.baiyu.phone.common.ImageMark
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.CallRecordEntity
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import org.json.JSONObject

/** 通话要联网和写数据库的部分：决定接不接、通话中的一句回复、挂断后保存记录。界面状态不在这里。 */
class CallRunner(private val db: AppDatabase, private val client: ChatClient) {

    /** 通话前最近 20 条聊天的摘要（每条取前 50 个字），和网页版一样。 */
    suspend fun preContext(c: CharacterEntity, members: List<CharacterEntity>): String {
        val me = c.myName.ifBlank { "我" }
        val names = members.associate { it.id to it.name }
        return db.messageDao().recentDone(c.id, 60).reversed()
            .filter { it.type !in HIDDEN }
            .takeLast(20)
            .joinToString("\n") {
                val who = if (it.role == "user") me else if (c.isGroup) names[it.sender] ?: c.name else c.name
                "$who: ${it.content.take(50)}..."
            }
    }

    /** 单聊：对方接不接。解析不出明确的“接受”就算没接。 */
    suspend fun decideSingle(c: CharacterEntity, cfg: ApiConfig, pre: String): Boolean {
        val me = c.myName.ifBlank { "我" }
        val raw = client.complete(cfg, CallPrompt.decideSingle(c, me, pre), listOf("user" to ASK))
        val arr = jsonArray(raw) ?: throw IllegalStateException("对方没有回应，请再试一次")
        val first = arr.optJSONObject(0)
        return first?.optString("type") == "video_call_response" && first.optString("decision") == "accept"
    }

    /** 群聊：哪些成员加入。名字对不上的忽略。 */
    suspend fun decideGroup(
        g: CharacterEntity,
        members: List<CharacterEntity>,
        cfg: ApiConfig,
        pre: String
    ): List<CharacterEntity> {
        val me = g.myName.ifBlank { "我" }
        val raw = client.complete(cfg, CallPrompt.decideGroup(members, me, pre), listOf("user" to ASK))
        val arr = jsonArray(raw) ?: throw IllegalStateException("对方没有回应，请再试一次")
        val joined = LinkedHashSet<String>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("type") == "group_call_response" && o.optString("decision") == "join") {
                members.firstOrNull { it.name == o.optString("name").trim() }?.let { joined.add(it.id) }
            }
        }
        return members.filter { it.id in joined }
    }

    /** 单聊通话里对方说的一句话（去掉链接和图片标记）。开着真实摄像头时把当前画面一起发过去。 */
    suspend fun speakSingle(c: CharacterEntity, cfg: ApiConfig, s: CallState): String {
        val system = CallPrompt.inCallSingle(c, c.myName.ifBlank { "我" }, s.byUser, s.pre, books(c))
        val shot = if (s.lines.isEmpty()) null else CameraShot.take?.invoke()
        val seen = if (shot == null) s else {
            val said = s.lines.lastOrNull()?.takeIf { it.role == "user" }?.content
                ?: "（用户正在看着你，这是他当前的摄像头画面）"
            s.copy(lines = s.lines + CallLine("user", said + ImageMark.wrap(shot)))
        }
        return clean(client.complete(cfg, system, turns(seen)))
    }

    /** 群通话里这一轮各成员说的话：(成员本名, 内容)。 */
    suspend fun speakGroup(
        g: CharacterEntity,
        members: List<CharacterEntity>,
        cfg: ApiConfig,
        s: CallState
    ): List<Pair<String, String>> {
        val me = g.myName.ifBlank { "我" }
        val names = members.map { it.name }.let { if (s.userIn) listOf(me) + it else it }
        val system = CallPrompt.inCallGroup(names, me, s.pre, books(g))
        val raw = client.complete(cfg, system, turns(s))
        val out = ArrayList<Pair<String, String>>()
        val arr = jsonArray(raw)
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val speech = clean(o.optString("speech").ifBlank { o.optString("content") })
                if (speech.isEmpty()) continue
                val name = o.optString("name").trim()
                if (name == me) continue
                val who = (if (name.isEmpty()) members.firstOrNull() else members.firstOrNull { it.name == name }
                    ?: members.firstOrNull { it.name.equals(name, ignoreCase = true) }) ?: continue
                out.add(who.name to speech)
            }
        } else {
            val text = clean(raw)
            if (text.isNotEmpty() && members.isNotEmpty()) out.add(members.first().name to text)
        }
        if (out.isEmpty()) throw IllegalStateException("对方没有说话，请再试一次")
        return out
    }

    /**
     * 挂断：保存通话记录；聊天里多一句“通话结束，时长 X分Y秒”（我发起的算我说的，对方发起的算对方说的）；
     * 再放一条只给AI看的隐藏指令，带上完整通话文字，让对方挂断后主动发几条消息总结。
     */
    suspend fun finish(s: CallState, now: Long) {
        val c = db.characterDao().get(s.cid)
        val me = c?.myName?.ifBlank { "我" } ?: "我"
        val seconds = ((now - s.startedAt) / 1000).toInt().coerceAtLeast(0)
        val userName = if (s.group) me else "我"
        val people = if (s.userIn) listOf(CallPerson(CallPerson.USER, userName)) + s.people else s.people
        db.callRecordDao().save(
            CallRecordEntity(
                newId(), s.cid, now, seconds,
                CallCodec.encodePeople(people), CallCodec.encodeLines(s.lines)
            )
        )
        val role = if (s.byUser) "user" else "assistant"
        val sender = if (role == "assistant" && s.group) {
            s.people.firstOrNull { it.name == s.requester }?.id ?: s.people.firstOrNull()?.id.orEmpty()
        } else {
            ""
        }
        val endText = "通话结束，时长 ${CallCodec.durationText(seconds)}"
        val transcript = s.lines.joinToString("\n") {
            when {
                it.role == "user" -> "$me: ${it.content}"
                s.group -> it.content
                else -> "${c?.name ?: "对方"}: ${it.content}"
            }
        }
        db.messageDao().save(
            MessageEntity(newId(), s.cid, role, endText, MessageStatus.DONE, now, MessageType.TEXT, "", sender)
        )
        db.messageDao().save(
            MessageEntity(
                newId(), s.cid, "user", CallPrompt.endReport(transcript), MessageStatus.DONE,
                now + 1, MessageType.HINT, "", ""
            )
        )
        db.characterDao().touch(s.cid, endText, now)
    }

    /** 把通话记录整理成发给AI的对话；一句话都没有时放一句“按下接听键”当开场。 */
    private fun turns(s: CallState): List<Pair<String, String>> {
        val list = s.lines.map { it.role to it.content }
        if (list.isNotEmpty()) return list
        return listOf("user" to if (s.byUser) "*你按下了接听键...*" else "*对方按下了接听键...*")
    }

    private suspend fun books(c: CharacterEntity): String {
        val ids = c.linkedWorldBookIds.split(',').filter { it.isNotBlank() }
        if (ids.isEmpty()) return ""
        return CallPrompt.worldBook(db.worldBookDao().getByIds(ids))
    }

    private fun clean(text: String): String =
        text.replace(Regex("!\\[.*?\\]\\(.*?\\)|https?://\\S+", RegexOption.IGNORE_CASE), "").trim()

    /** 从AI回的文字里取出 JSON 数组（容忍代码块标记和前后多余的字）。 */
    private fun jsonArray(raw: String): JSONArray? {
        val s = raw.trim().replace(Regex("^```(json)?\\s*"), "").replace(Regex("```$"), "").trim()
        val a = s.indexOf('[')
        val b = s.lastIndexOf(']')
        if (a != -1 && b > a) {
            runCatching { return JSONArray(s.substring(a, b + 1)) }
        }
        val o = s.indexOf('{')
        val p = s.lastIndexOf('}')
        if (o != -1 && p > o) {
            runCatching { return JSONArray().put(JSONObject(s.substring(o, p + 1))) }
        }
        return null
    }

    private companion object {
        const val ASK = "请根据你在系统指令中读到的规则，立即做出你的决策。"
        val HIDDEN = setOf(MessageType.INNER_VOICE, MessageType.SUMMARY, MessageType.HINT)
    }
}
