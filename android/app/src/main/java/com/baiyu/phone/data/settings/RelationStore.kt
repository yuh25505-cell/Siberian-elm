package com.baiyu.phone.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/** since：进入这个状态的时间；reason：好友申请理由。 */
data class Relation(val status: String = FRIEND, val since: Long = 0L, val reason: String = "") {
    companion object {
        const val FRIEND = "friend"
        const val BLOCKED_BY_USER = "blocked_by_user"
        const val BLOCKED_BY_AI = "blocked_by_ai"
        const val PENDING_USER = "pending_user_approval"
        const val PENDING_AI = "pending_ai_approval"
        /** 冷静期过了，角色正在想怎么写好友申请。 */
        const val REFLECTING = "pending_system_reflection"
    }
}

data class Relations(val items: Map<String, Relation> = emptyMap(), val cooldownHours: Double = 1.0) {
    fun of(cid: String): Relation = items[cid] ?: Relation()
}

/** 我和每个角色的关系（好友、拉黑、好友申请）和拉黑冷静期。没记录的就是好友。 */
class RelationStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("relations", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(recover(read()))
    val value: StateFlow<Relations> = state

    fun of(cid: String): Relation = state.value.of(cid)

    fun isFriend(cid: String): Boolean = of(cid).status == Relation.FRIEND

    @Synchronized
    fun set(cid: String, status: String, reason: String = "") {
        val items = if (status == Relation.FRIEND) {
            state.value.items - cid
        } else {
            state.value.items + (cid to Relation(status, System.currentTimeMillis(), reason))
        }
        save(state.value.copy(items = items))
    }

    @Synchronized
    fun setCooldown(hours: Double) = save(state.value.copy(cooldownHours = hours))

    /** 备份导出：已经删掉的角色不带。 */
    fun export(ids: Set<String>): JSONObject = encode(state.value.copy(items = state.value.items.filterKeys { it in ids }))

    /** 导入备份覆盖：备份里没有就清空。备份里等对方回应的申请退回“被拒绝”，可以重新发。 */
    @Synchronized
    fun restore(o: JSONObject?) {
        val r = recover(if (o == null) Relations() else parse(o))
        save(
            r.copy(
                items = r.items.mapValues { (_, v) ->
                    if (v.status == Relation.PENDING_AI) v.copy(status = Relation.BLOCKED_BY_AI, reason = "") else v
                }
            )
        )
    }

    /** 角色正在写申请时被关掉的，退回能重新操作的状态。等对方回应的保留，打开软件后接着处理。 */
    private fun recover(r: Relations): Relations = r.copy(
        items = r.items.mapValues { (_, v) ->
            if (v.status == Relation.REFLECTING) v.copy(status = Relation.BLOCKED_BY_USER) else v
        }
    )

    private fun encode(r: Relations): JSONObject {
        val items = JSONObject()
        r.items.forEach { (k, v) ->
            items.put(k, JSONObject().put("status", v.status).put("since", v.since).put("reason", v.reason))
        }
        return JSONObject().put("items", items).put("cooldownHours", r.cooldownHours)
    }

    private fun parse(o: JSONObject): Relations {
        val items = HashMap<String, Relation>()
        o.optJSONObject("items")?.let { j ->
            j.keys().forEach { k ->
                j.optJSONObject(k)?.let {
                    items[k] = Relation(it.optString("status", Relation.FRIEND), it.optLong("since"), it.optString("reason"))
                }
            }
        }
        return Relations(items, o.optDouble("cooldownHours", 1.0))
    }

    private fun save(r: Relations) {
        state.value = r
        prefs.edit().putString("data", encode(r).toString()).apply()
    }

    private fun read(): Relations {
        val raw = prefs.getString("data", null) ?: return Relations()
        return runCatching { parse(JSONObject(raw)) }.getOrDefault(Relations())
    }

    companion object {
        @Volatile
        private var instance: RelationStore? = null

        fun get(ctx: Context): RelationStore = instance ?: synchronized(this) {
            instance ?: RelationStore(ctx.applicationContext).also { instance = it }
        }
    }
}
