package com.baiyu.phone.domain

import org.json.JSONArray
import org.json.JSONObject

/** 角色的专属 NPC 朋友。 */
data class Npc(val id: String, val name: String, val persona: String)

/** NPC 存在单聊角色的 groupMeta 里（单聊用不到群管理信息），跟着角色一起进备份。 */
object NpcCodec {
    fun decode(raw: String): List<Npc> = runCatching {
        val a = JSONObject(raw).getJSONArray("npcs")
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Npc(o.getString("id"), o.optString("name"), o.optString("persona"))
        }
    }.getOrDefault(emptyList())

    fun encode(raw: String, list: List<Npc>): String {
        val root = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("persona", it.persona)) }
        return root.put("npcs", a).toString()
    }
}
