package com.baiyu.phone.data.weibo

import org.json.JSONArray
import org.json.JSONObject

data class DmMsg(val mine: Boolean, val text: String)

/** 和一位粉丝的私信。 */
data class FanChat(val id: String, val name: String, val persona: String, val messages: List<DmMsg>) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("persona", persona)
        .put("messages", JSONArray(messages.map { JSONObject().put("mine", it.mine).put("text", it.text) }))

    companion object {
        fun fromJson(o: JSONObject): FanChat {
            val a = o.optJSONArray("messages") ?: JSONArray()
            return FanChat(
                o.optString("id"), o.optString("name"), o.optString("persona"),
                List(a.length()) { a.getJSONObject(it).let { m -> DmMsg(m.optBoolean("mine"), m.optString("text")) } },
            )
        }
    }
}
