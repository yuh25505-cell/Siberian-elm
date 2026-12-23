package com.baiyu.phone.domain.game

import com.baiyu.phone.common.newId
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import org.json.JSONObject

/** 自定义剧本。借用查岗的存放处，会一起进备份。字段名和网页版的导出文件一样。 */
object ScriptKillLibrary {
    private const val KEY = "skScripts"

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    fun list(monitors: Map<String, JSONObject>): List<JSONObject> = monitors[KEY]?.optJSONArray("list").objects()

    private fun write(store: KkStore, list: List<JSONObject>) {
        store.putMonitor(KEY, JSONObject().put("list", JSONArray(list)))
    }

    /** 编号相同就替换，否则加在最后。 */
    fun save(store: KkStore, script: JSONObject) {
        val all = list(store.monitors.value)
        val id = script.getString("id")
        val next = if (all.any { it.optString("id") == id }) {
            all.map { if (it.optString("id") == id) script else it }
        } else {
            all + script
        }
        write(store, next)
    }

    fun delete(store: KkStore, id: String) {
        write(store, list(store.monitors.value).filter { it.optString("id") != id })
    }

    fun build(
        id: String, name: String, background: String,
        roles: List<JSONObject>, clues: List<JSONObject>, truth: String,
    ): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("storyBackground", background)
        .put("roles", JSONArray(roles)).put("clues", JSONArray(clues)).put("truth", truth)

    fun roles(o: JSONObject) = o.optJSONArray("roles").objects()

    fun clues(o: JSONObject) = o.optJSONArray("clues").objects()

    fun toScript(o: JSONObject) = SkScript(
        o.optString("id"), o.optString("name"), o.optString("storyBackground"),
        roles(o).map {
            SkRole(
                it.optString("name"), it.optString("description"), it.optString("storyline"),
                it.optString("tasks"), it.optBoolean("isKiller"),
            )
        },
        clues(o).map { SkClue(it.optString("owner"), it.optString("description")) },
        o.optString("truth"),
    )

    /** 把导入的文件或AI写的剧本变成一份新剧本；缺关键内容就报错。重名时名字后加“(导入)”。 */
    fun parse(text: String, existing: List<JSONObject>): JSONObject {
        val raw = text.removePrefix("\uFEFF")
        val data = JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1))
        var name = data.optString("name")
        val roles = roles(data)
        require(name.isNotBlank() && roles.isNotEmpty() && data.has("clues") && data.optString("truth").isNotBlank()) {
            "缺少剧本名称、角色、线索或真相"
        }
        if (existing.any { it.optString("name") == name }) name = "$name (导入)"
        return build(
            newId(), name, data.optString("storyBackground").ifBlank { "（无背景介绍）" },
            roles, clues(data), data.optString("truth"),
        )
    }

    fun export(o: JSONObject): String {
        val out = JSONObject(o.toString())
        out.remove("id")
        return out.put("type", "EPhoneScriptKill").put("version", 1).toString(2)
    }

    suspend fun generate(cfg: ApiConfig, players: Int, elements: String, summary: String): String {
        val prompt = "# 任务\n你是一个专业的剧本杀剧本创作AI。请根据用户提供的核心要素和剧情梗概，创作一个【${players}人】的、完整、可玩的剧本杀剧本。\n\n" +
            "# 用户提供的核心要素:\n- 玩家人数: ${players}人\n- 核心元素: $elements\n" +
            "- 剧情梗概: ${summary.ifBlank { "（用户未提供详细梗概，请根据核心元素自由发挥）" }}\n\n" +
            "# 时间线铁律（最高指令）\n每个角色的 \"storyline\" 字段里，每一段关键行动前都必须有具体时间(HH:mm)，写清什么时间、什么地点、做了什么，禁止“后来”“过了一会儿”这类模糊说法。\n\n" +
            "# 剧本要求\n1. 必须包含 name、storyBackground、roles、clues、truth。\n" +
            "2. roles 是包含【${players}个】角色的数组，每个角色有 name、description、storyline、tasks、isKiller(布尔值)，必须有且只有一个凶手。\n" +
            "3. clues 是线索数组，每条有 owner(角色名或\"公共\")、description、isKey(布尔值)，至少一条关键线索。\n" +
            "4. truth 要清晰、有逻辑地揭示全部真相、凶手的动机和作案手法。\n\n" +
            "# 格式铁律\n你的回复必须且只能是一个严格的JSON对象，直接以 '{' 开头，以 '}' 结尾，禁止包含任何解释性文字。"
        return ChatClient().complete(cfg, prompt, listOf("user" to "请开始创作。"))
    }
}
