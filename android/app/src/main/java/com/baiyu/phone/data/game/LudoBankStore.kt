package com.baiyu.phone.data.game

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** both 为 true：双方都回答；false：一人回答、对方评价。 */
data class LudoQuestion(val text: String, val both: Boolean)

data class LudoBank(val id: String, val name: String, val questions: List<LudoQuestion>)

/** 飞行棋里自己建的题库（软件自带的默认题库不存在这里）。 */
class LudoBankStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("ludo_banks", Context.MODE_PRIVATE)

    fun load(): List<LudoBank> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching { parse(JSONObject(raw)) }.getOrDefault(emptyList())
    }

    fun save(banks: List<LudoBank>) {
        prefs.edit().putString(KEY, json(banks).toString()).apply()
    }

    fun export(): JSONObject = json(load())

    /** 覆盖导入：备份里没有题库就清空。 */
    fun restore(data: JSONObject?) {
        save(if (data == null) emptyList() else parse(data))
    }

    private fun json(banks: List<LudoBank>): JSONObject {
        val list = JSONArray()
        banks.forEach { bank ->
            val questions = JSONArray()
            bank.questions.forEach { questions.put(JSONObject().put("text", it.text).put("both", it.both)) }
            list.put(JSONObject().put("id", bank.id).put("name", bank.name).put("questions", questions))
        }
        return JSONObject().put("banks", list)
    }

    private fun parse(data: JSONObject): List<LudoBank> {
        val list = data.optJSONArray("banks") ?: return emptyList()
        return (0 until list.length()).map { i ->
            val bank = list.getJSONObject(i)
            val questions = bank.optJSONArray("questions") ?: JSONArray()
            LudoBank(
                bank.getString("id"),
                bank.optString("name"),
                (0 until questions.length()).map { j ->
                    val q = questions.getJSONObject(j)
                    LudoQuestion(q.optString("text"), q.optBoolean("both", true))
                },
            )
        }
    }

    companion object {
        private const val KEY = "data"

        @Volatile
        private var instance: LudoBankStore? = null

        fun get(ctx: Context): LudoBankStore = instance ?: synchronized(this) {
            instance ?: LudoBankStore(ctx.applicationContext).also { instance = it }
        }
    }
}
