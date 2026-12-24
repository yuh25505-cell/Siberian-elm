package com.baiyu.phone.domain

import org.json.JSONArray
import org.json.JSONObject

/** 角色的专属 NPC 朋友。avatar 是本地头像图片路径，空着就显示名字首字。 */
data class Npc(val id: String, val name: String, val persona: String, val avatar: String = "")

/** NPC 存在单聊角色的 groupMeta 里（单聊用不到群管理信息），跟着角色一起进备份。 */
object NpcCodec {
    fun decode(raw: String): List<Npc> = runCatching {
        val a = JSONObject(raw).getJSONArray("npcs")
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Npc(o.getString("id"), o.optString("name"), o.optString("persona"), o.optString("avatar"))
        }
    }.getOrDefault(emptyList())

    fun encode(raw: String, list: List<Npc>): String {
        val root = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        val a = JSONArray()
        list.forEach {
            a.put(JSONObject().put("id", it.id).put("name", it.name).put("persona", it.persona).put("avatar", it.avatar))
        }
        return root.put("npcs", a).toString()
    }

    /** 导出/导入备份时换掉 NPC 头像的路径；没有头像就原样返回。 */
    fun mapAvatars(raw: String, change: (String) -> String): String {
        val list = decode(raw)
        if (list.none { it.avatar.isNotEmpty() }) return raw
        return encode(raw, list.map { if (it.avatar.isEmpty()) it else it.copy(avatar = change(it.avatar)) })
    }
}
