package com.baiyu.phone.data.lovers

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class Letter(val id: String, val mine: Boolean, val text: String, val time: Long, val replyTo: String = "")

data class Question(val id: String, val text: String, val answer: String, val time: Long)

/** 一个角色的恋人空间。start 是在一起的第一天（yyyy-MM-dd），空表示还没记。 */
data class LoveSpace(
    val start: String = "",
    val letters: List<Letter> = emptyList(),
    val questions: List<Question> = emptyList()
)

/** 按角色编号存；有这个编号就算已开通。 */
class LoversStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("lovers", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(
        parse(runCatching { JSONObject(prefs.getString("data", "{}").orEmpty()) }.getOrDefault(JSONObject()))
    )
    val spaces = state.asStateFlow()

    fun open(cid: String) {
        if (cid !in state.value) save(state.value + (cid to LoveSpace()))
    }

    /** 改某个角色的空间；没开通的不处理。 */
    fun update(cid: String, change: (LoveSpace) -> LoveSpace) {
        val old = state.value[cid] ?: return
        save(state.value + (cid to change(old)))
    }

    fun export(ids: Set<String>): JSONObject = toJson(state.value.filterKeys { it in ids })

    /** 导入备份：整份覆盖，备份里没有就清空。 */
    fun restore(data: JSONObject?) = save(parse(data ?: JSONObject()))

    private fun save(v: Map<String, LoveSpace>) {
        state.value = v
        prefs.edit().putString("data", toJson(v).toString()).apply()
    }

    private fun toJson(v: Map<String, LoveSpace>): JSONObject {
        val root = JSONObject()
        v.forEach { (cid, s) ->
            val letters = JSONArray()
            s.letters.forEach {
                letters.put(
                    JSONObject().put("id", it.id).put("mine", it.mine).put("text", it.text)
                        .put("time", it.time).put("replyTo", it.replyTo)
                )
            }
            val questions = JSONArray()
            s.questions.forEach {
                questions.put(
                    JSONObject().put("id", it.id).put("text", it.text).put("answer", it.answer).put("time", it.time)
                )
            }
            root.put(cid, JSONObject().put("start", s.start).put("letters", letters).put("questions", questions))
        }
        return root
    }

    private fun parse(root: JSONObject): Map<String, LoveSpace> {
        val out = LinkedHashMap<String, LoveSpace>()
        root.keys().forEach { cid ->
            val o = root.optJSONObject(cid) ?: return@forEach
            val l = o.optJSONArray("letters") ?: JSONArray()
            val q = o.optJSONArray("questions") ?: JSONArray()
            out[cid] = LoveSpace(
                o.optString("start"),
                (0 until l.length()).map { i ->
                    val x = l.getJSONObject(i)
                    Letter(x.optString("id"), x.optBoolean("mine"), x.optString("text"), x.optLong("time"), x.optString("replyTo"))
                },
                (0 until q.length()).map { i ->
                    val x = q.getJSONObject(i)
                    Question(x.optString("id"), x.optString("text"), x.optString("answer"), x.optLong("time"))
                }
            )
        }
        return out
    }

    companion object {
        @Volatile private var instance: LoversStore? = null
        fun get(ctx: Context): LoversStore = instance ?: synchronized(this) {
            instance ?: LoversStore(ctx.applicationContext).also { instance = it }
        }
    }
}
