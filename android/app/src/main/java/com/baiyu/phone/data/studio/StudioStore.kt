package com.baiyu.phone.data.studio

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** 一个剧本：两个人物的身份背景，加故事背景、目标和可选的开场白。 */
data class StudioScript(
    val id: String,
    val name: String,
    val background: String,
    val goal: String,
    val opening: String,
    val char1: String,
    val char2: String,
)

/** 演完一场后生成的小说记录。role1、role2 是两个人物由谁饰演的名字。 */
data class StudioRecord(
    val id: String,
    val scriptName: String,
    val goal: String,
    val novel: String,
    val timestamp: Long,
    val role1: String,
    val role2: String,
)

data class StudioState(
    val scripts: List<StudioScript> = emptyList(),
    val records: List<StudioRecord> = emptyList(),
)

/** 小剧场的全部数据（剧本、故事记录）。备份时跟设置一起进出。全应用只用一份，用 get 取。 */
class StudioStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("studio", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<StudioState> = state

    /** 有同编号的剧本就替换，没有就加在最后。 */
    fun saveScript(s: StudioScript) {
        val cur = state.value
        val list = if (cur.scripts.any { it.id == s.id }) cur.scripts.map { if (it.id == s.id) s else it } else cur.scripts + s
        save(cur.copy(scripts = list))
    }

    fun deleteScript(id: String) = save(state.value.copy(scripts = state.value.scripts.filter { it.id != id }))

    fun addRecord(r: StudioRecord) = save(state.value.copy(records = listOf(r) + state.value.records))

    fun deleteRecord(id: String) = save(state.value.copy(records = state.value.records.filter { it.id != id }))

    fun export(): JSONObject = encode(state.value)

    /** 导入备份覆盖：备份里没有就清空。 */
    fun restore(o: JSONObject?) = save(if (o == null) StudioState() else decode(o))

    private fun save(s: StudioState) {
        state.value = s
        prefs.edit().putString("data", encode(s).toString()).apply()
    }

    private fun read(): StudioState {
        val raw = prefs.getString("data", null) ?: return StudioState()
        return runCatching { decode(JSONObject(raw)) }.getOrDefault(StudioState())
    }

    private fun encode(s: StudioState): JSONObject {
        val scripts = s.scripts.map {
            JSONObject().put("id", it.id).put("name", it.name).put("background", it.background)
                .put("goal", it.goal).put("opening", it.opening).put("char1", it.char1).put("char2", it.char2)
        }
        val records = s.records.map {
            JSONObject().put("id", it.id).put("scriptName", it.scriptName).put("goal", it.goal)
                .put("novel", it.novel).put("timestamp", it.timestamp).put("role1", it.role1).put("role2", it.role2)
        }
        return JSONObject().put("scripts", JSONArray(scripts)).put("records", JSONArray(records))
    }

    private fun decode(o: JSONObject) = StudioState(
        objects(o.optJSONArray("scripts")).map {
            StudioScript(
                it.optString("id"), it.optString("name"), it.optString("background"), it.optString("goal"),
                it.optString("opening"), it.optString("char1"), it.optString("char2"),
            )
        },
        objects(o.optJSONArray("records")).map {
            StudioRecord(
                it.optString("id"), it.optString("scriptName"), it.optString("goal"), it.optString("novel"),
                it.optLong("timestamp"), it.optString("role1"), it.optString("role2"),
            )
        },
    )

    private fun objects(a: JSONArray?) = if (a == null) emptyList() else List(a.length()) { a.getJSONObject(it) }

    companion object {
        @Volatile
        private var instance: StudioStore? = null

        fun get(ctx: Context): StudioStore = instance ?: synchronized(this) {
            instance ?: StudioStore(ctx.applicationContext).also { instance = it }
        }
    }
}
