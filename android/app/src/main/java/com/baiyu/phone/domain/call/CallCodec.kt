package com.baiyu.phone.domain.call

import org.json.JSONArray
import org.json.JSONObject

/** 通话里的一个人。id 是角色编号，我自己固定是 "user"。 */
data class CallPerson(val id: String, val name: String) {
    companion object {
        const val USER = "user"
    }
}

/** 通话里的一句话。role 是 user（我）或 assistant（对方，群通话时内容前带“名字: ”）。 */
data class CallLine(val role: String, val content: String)

/** 通话记录里“参与的人”和“每一句话”存进数据库时的文字格式。 */
object CallCodec {

    fun encodePeople(list: List<CallPerson>): String = JSONArray().also { a ->
        list.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name)) }
    }.toString()

    fun decodePeople(text: String): List<CallPerson> = runCatching {
        val a = JSONArray(text)
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            CallPerson(o.optString("id"), o.optString("name"))
        }
    }.getOrDefault(emptyList())

    fun encodeLines(list: List<CallLine>): String = JSONArray().also { a ->
        list.forEach { a.put(JSONObject().put("role", it.role).put("content", it.content)) }
    }.toString()

    fun decodeLines(text: String): List<CallLine> = runCatching {
        val a = JSONArray(text)
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            CallLine(o.optString("role"), o.optString("content"))
        }
    }.getOrDefault(emptyList())

    /** 秒数显示成“X分Y秒”，和网页版一致。 */
    fun durationText(seconds: Int): String = "${seconds / 60}分${seconds % 60}秒"
}
