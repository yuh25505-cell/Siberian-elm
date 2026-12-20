package com.ephone.app.data

import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject

object Backup {
    fun scriptToJson(s: StudioScript): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("name", s.name)
        put("storyBackground", s.storyBackground)
        put("storyGoal", s.storyGoal)
        put("openingRemark", s.openingRemark)
        put("character1_identity", s.character1Identity)
        put("character2_identity", s.character2Identity)
    }

    fun scriptFromJson(o: JSONObject, keepId: Boolean): StudioScript = StudioScript(
        id = if (keepId) o.optLong("id", 0) else 0,
        name = o.optString("name", ""),
        storyBackground = o.optString("storyBackground", ""),
        storyGoal = o.optString("storyGoal", ""),
        openingRemark = o.optString("openingRemark", ""),
        character1Identity = o.optString("character1_identity", ""),
        character2Identity = o.optString("character2_identity", ""),
    )

    private fun historyToJson(h: StudioHistory): JSONObject = JSONObject().apply {
        put("id", h.id)
        put("scriptName", h.scriptName)
        put("storyGoal", h.storyGoal)
        put("novelContent", h.novelContent)
        put("timestamp", h.timestamp)
        put("role1", h.role1)
        put("role2", h.role2)
    }

    private fun historyFromJson(o: JSONObject): StudioHistory = StudioHistory(
        id = o.optLong("id", 0),
        scriptName = o.optString("scriptName", ""),
        storyGoal = o.optString("storyGoal", ""),
        novelContent = o.optString("novelContent", ""),
        timestamp = o.optLong("timestamp", 0),
        role1 = o.optString("role1", ""),
        role2 = o.optString("role2", ""),
    )

    suspend fun export(db: AppDb, prefs: AppPrefs): String {
        val dao = db.studio()
        val root = JSONObject()
        root.put("type", "EPhone_Backup")
        root.put("version", 1)
        root.put("prefs", prefs.toJson())
        root.put("studioScripts", JSONArray().apply { dao.allScripts().forEach { put(scriptToJson(it)) } })
        root.put("studioHistory", JSONArray().apply { dao.allHistories().forEach { put(historyToJson(it)) } })
        return root.toString(2)
    }

    suspend fun restore(db: AppDb, prefs: AppPrefs, text: String) {
        val root = JSONObject(text)
        require(root.optString("type") == "EPhone_Backup") { "这不是 EPhone 的备份文件" }
        val dao = db.studio()
        db.withTransaction {
            dao.clearScripts()
            dao.clearHistories()
            val scripts = root.optJSONArray("studioScripts") ?: JSONArray()
            for (i in 0 until scripts.length()) {
                dao.saveScript(scriptFromJson(scripts.getJSONObject(i), true))
            }
            val histories = root.optJSONArray("studioHistory") ?: JSONArray()
            for (i in 0 until histories.length()) {
                dao.saveHistory(historyFromJson(histories.getJSONObject(i)))
            }
        }
        prefs.fromJson(root.optJSONObject("prefs"))
    }
}
