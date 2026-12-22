package com.baiyu.phone.data.kk

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/** kk查岗的全部数据：每个角色（按编号）一套房子和监控画面。备份时跟设置一起进出。全应用只用一份，用 get 取。 */
class KkStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("kk_app", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<Map<String, KkHouse>> = state
    private val monitorState = MutableStateFlow(readMonitors())
    val monitors: StateFlow<Map<String, JSONObject>> = monitorState

    fun put(characterId: String, house: KkHouse) = save(state.value + (characterId to house))

    fun putMonitor(characterId: String, data: JSONObject) {
        monitorState.value = monitorState.value + (characterId to data)
        save(state.value)
    }

    fun export(): JSONObject = encode(state.value)

    /** 导入备份覆盖：备份里没有就清空。 */
    fun restore(o: JSONObject?) {
        monitorState.value = monitorsFrom(o)
        save(if (o == null) emptyMap() else decode(o))
    }

    private fun save(m: Map<String, KkHouse>) {
        state.value = m
        prefs.edit().putString("data", encode(m).toString()).apply()
    }

    private fun stored(): JSONObject? =
        prefs.getString("data", null)?.let { runCatching { JSONObject(it) }.getOrNull() }

    private fun read(): Map<String, KkHouse> =
        stored()?.let { runCatching { decode(it) }.getOrNull() } ?: emptyMap()

    private fun readMonitors() = monitorsFrom(stored())

    private fun monitorsFrom(o: JSONObject?): Map<String, JSONObject> {
        val m = o?.optJSONObject("monitors") ?: return emptyMap()
        return m.keys().asSequence().mapNotNull { id -> m.optJSONObject(id)?.let { id to it } }.toMap()
    }

    private fun encode(m: Map<String, KkHouse>): JSONObject {
        val houses = JSONObject()
        m.forEach { (id, h) -> houses.put(id, KkJson.encode(h)) }
        val screens = JSONObject()
        monitorState.value.forEach { (id, d) -> screens.put(id, d) }
        return JSONObject().put("houses", houses).put("monitors", screens)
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
