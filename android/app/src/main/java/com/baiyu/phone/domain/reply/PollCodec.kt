package com.baiyu.phone.domain.reply

import org.json.JSONArray
import org.json.JSONObject

/**
 * 一个群投票。votes 是 选项 对 投了这个选项的人的名字（按投票先后排）。
 * closed 为真表示已结束，不能再投。sender 是发起人在群里的名字。
 */
data class Poll(
    val question: String,
    val options: List<String>,
    val votes: Map<String, List<String>> = emptyMap(),
    val closed: Boolean = false,
    val sender: String = ""
) {
    val total: Int get() = votes.values.sumOf { it.size }

    fun countOf(option: String): Int = votes[option]?.size ?: 0

    /** 这个人投的是哪个选项，没投过返回 null。 */
    fun choiceOf(name: String): String? = votes.entries.firstOrNull { name in it.value }?.key
}

object PollCodec {

    fun encode(p: Poll): String {
        val opts = JSONArray()
        p.options.forEach { opts.put(it) }
        val votes = JSONObject()
        p.votes.forEach { (option, names) ->
            val arr = JSONArray()
            names.forEach { arr.put(it) }
            votes.put(option, arr)
        }
        return JSONObject()
            .put("question", p.question)
            .put("options", opts)
            .put("votes", votes)
            .put("closed", p.closed)
            .put("sender", p.sender)
            .toString()
    }

    fun decode(extra: String): Poll? = try {
        val o = JSONObject(extra)
        val opts = o.getJSONArray("options")
        val options = (0 until opts.length()).map { opts.getString(it) }
        val v = o.optJSONObject("votes") ?: JSONObject()
        val votes = LinkedHashMap<String, List<String>>()
        v.keys().forEach { key ->
            val arr = v.getJSONArray(key)
            votes[key] = (0 until arr.length()).map { arr.getString(it) }
        }
        Poll(
            question = o.optString("question"),
            options = options,
            votes = votes,
            closed = o.optBoolean("closed", false),
            sender = o.optString("sender")
        )
    } catch (_: Exception) {
        null
    }

    /** 把AI写的选项文字对到真正的选项上（忽略前后空格和大小写），对不上返回 null。 */
    fun resolveOption(p: Poll, raw: String): String? {
        val t = raw.trim()
        return p.options.firstOrNull { it == t } ?: p.options.firstOrNull { it.equals(t, ignoreCase = true) }
    }

    /**
     * 某人投票（改选也行）：先把他之前投的拿掉，再放进新选项。
     * 投票已结束、选项不存在、投的还是原来那个选项，都返回 null（什么都不用改）。
     */
    fun vote(p: Poll, name: String, choice: String): Poll? {
        if (p.closed || choice !in p.options) return null
        if (p.choiceOf(name) == choice) return null
        val next = LinkedHashMap<String, List<String>>()
        p.votes.forEach { (option, names) ->
            val rest = names.filter { it != name }
            if (rest.isNotEmpty()) next[option] = rest
        }
        next[choice] = (next[choice] ?: emptyList()) + name
        return p.copy(votes = next)
    }

    /** 发给AI的最终结果，照网页版：“选项”(几票)，用逗号隔开。 */
    fun summary(p: Poll): String = p.options.joinToString("，") { "“$it”(${p.countOf(it)}票)" }

    /** 选项列表的写法，照网页版：“A", "B”。 */
    fun optionsText(p: Poll): String = "“" + p.options.joinToString("\", \"") + "”"
}
