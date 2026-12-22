package com.baiyu.phone.domain.game

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SkRole(val name: String, val description: String, val storyline: String, val tasks: String, val isKiller: Boolean)

data class SkClue(val owner: String, val description: String) {
    val source get() = if (owner == "公共") "公共区域" else "角色 $owner 的私人物品"
}

data class SkScript(
    val id: String, val name: String, val background: String,
    val roles: List<SkRole>, val clues: List<SkClue>, val truth: String,
)

private fun <T> JSONArray.objects(map: (JSONObject) -> T): List<T> = (0 until length()).map { map(getJSONObject(it)) }

/** 读内置剧本（assets/scriptkill.json，内容照网页版）。 */
fun builtInScripts(context: Context): List<SkScript> {
    val text = context.assets.open("scriptkill.json").bufferedReader().use { it.readText() }
    return JSONArray(text).objects { s ->
        SkScript(
            s.getString("id"), s.getString("name"), s.getString("storyBackground"),
            s.getJSONArray("roles").objects {
                SkRole(it.getString("name"), it.getString("description"), it.optString("storyline"), it.getString("tasks"), it.getBoolean("isKiller"))
            },
            s.getJSONArray("clues").objects { SkClue(it.getString("owner"), it.getString("description")) },
            s.getString("truth"),
        )
    }
}
