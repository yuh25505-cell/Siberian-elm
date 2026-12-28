package com.baiyu.phone.domain.group

import org.json.JSONArray
import org.json.JSONObject

/**
 * 群里的管理信息，存成一段文字放在群的 groupMeta 里。
 * 谁是群主、谁是管理员、谁被禁言、每个人的头衔、成员的群昵称和群里单独的人设；用 id 区分人，我自己的 id 固定是 "user"。
 * 没存过就是默认：我是群主，其他都是空的。
 */
data class GroupMeta(
    val owner: String = USER,
    val admins: Set<String> = emptySet(),
    val muted: Set<String> = emptySet(),
    val titles: Map<String, String> = emptyMap(),
    val nicks: Map<String, String> = emptyMap(),
    val personas: Map<String, String> = emptyMap()
) {
    fun isOwner(id: String): Boolean = id == owner

    /** 是管理员（群主不算，群主单独显示“群主”）。 */
    fun isAdmin(id: String): Boolean = id != owner && id in admins

    fun isMuted(id: String): Boolean = id in muted

    fun title(id: String): String = titles[id].orEmpty()

    /** 成员在群里显示的名字：设过群昵称用群昵称，否则用本名。 */
    fun nick(id: String, fallback: String): String = nicks[id]?.takeIf { it.isNotBlank() } ?: fallback

    /** 成员在这个群里单独的人设；没改过是 null。 */
    fun persona(id: String): String? = personas[id]?.takeIf { it.isNotBlank() }

    fun withAdmin(id: String, on: Boolean) = copy(admins = if (on) admins + id else admins - id)

    fun withMuted(id: String, on: Boolean) = copy(muted = if (on) muted + id else muted - id)

    fun withTitle(id: String, text: String): GroupMeta {
        val t = text.trim()
        return copy(titles = if (t.isEmpty()) titles - id else titles + (id to t))
    }

    fun withNick(id: String, text: String): GroupMeta {
        val t = text.trim()
        return copy(nicks = if (t.isEmpty()) nicks - id else nicks + (id to t))
    }

    fun withPersona(id: String, text: String): GroupMeta {
        val t = text.trim()
        return copy(personas = if (t.isEmpty()) personas - id else personas + (id to t))
    }

    /** 转让群主：新群主同时成为管理员，和网页版一致。 */
    fun withOwner(id: String) = copy(owner = id, admins = admins + id)

    /** 成员被移出群后，把他的管理信息一起清掉。 */
    fun without(id: String) = copy(
        admins = admins - id,
        muted = muted - id,
        titles = titles - id,
        nicks = nicks - id,
        personas = personas - id
    )

    fun encode(): String = JSONObject()
        .put("owner", owner)
        .put("admins", JSONArray(admins.toList()))
        .put("muted", JSONArray(muted.toList()))
        .put("titles", JSONObject(titles))
        .put("nicks", JSONObject(nicks))
        .put("personas", JSONObject(personas))
        .toString()

    companion object {
        const val USER = "user"

        fun decode(s: String): GroupMeta {
            if (s.isBlank()) return GroupMeta()
            return try {
                val o = JSONObject(s)
                GroupMeta(
                    owner = o.optString("owner").ifBlank { USER },
                    admins = strings(o.optJSONArray("admins")),
                    muted = strings(o.optJSONArray("muted")),
                    titles = strMap(o.optJSONObject("titles")),
                    nicks = strMap(o.optJSONObject("nicks")),
                    personas = strMap(o.optJSONObject("personas"))
                )
            } catch (_: Exception) {
                GroupMeta()
            }
        }

        private fun strings(a: JSONArray?): Set<String> {
            if (a == null) return emptySet()
            return (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }.toSet()
        }

        private fun strMap(o: JSONObject?): Map<String, String> {
            if (o == null) return emptyMap()
            val out = LinkedHashMap<String, String>()
            for (k in o.keys()) {
                val v = o.optString(k)
                if (v.isNotBlank()) out[k] = v
            }
            return out
        }
    }
}
