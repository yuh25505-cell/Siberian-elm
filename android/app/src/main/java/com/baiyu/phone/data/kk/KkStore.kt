package com.baiyu.phone.data.kk

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/** kk查岗的全部数据：每个角色（按编号）一套房子。备份时跟设置一起进出。全应用只用一份，用 get 取。 */
class KkStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("kk_app", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<Map<String, KkHouse>> = state

    fun put(characterId: String, house: KkHouse) = save(state.value + (characterId to house))

    fun export(): JSONObject = encode(state.value)

    /** 导入备份覆盖：备份里没有就清空。 */
    fun restore(o: JSONObject?) = save(if (o == null) emptyMap() else decode(o))

    private fun save(m: Map<String, KkHouse>) {
        state.value = m
        prefs.edit().putString("data", encode(m).toString()).apply()
    }

    private fun read(): Map<String, KkHouse> {
        val raw = prefs.getString("data", null) ?: return emptyMap()
        return runCatching { decode(JSONObject(raw)) }.getOrDefault(emptyMap())
    }

    private fun encode(m: Map<String, KkHouse>): JSONObject {
        val houses = JSONObject()
        m.forEach { (id, h) -> houses.put(id, KkJson.encode(h)) }
        return JSONObject().put("houses", houses)
    }

    private fun decode(o: JSONObject): Map<String, KkHouse> {
        val houses = o.optJSONObject("houses") ?: return emptyMap()
        return houses.keys().asSequence()
            .mapNotNull { id -> houses.optJSONObject(id)?.let { id to KkJson.house(it) } }
            .toMap()
    }

    companion object {
        @Volatile
        private var instance: KkStore? = null

        fun get(ctx: Context): KkStore = instance ?: synchronized(this) {
            instance ?: KkStore(ctx.applicationContext).also { instance = it }
        }
    }
}
