package com.baiyu.phone.data.studio

import org.json.JSONObject
import java.io.IOException
import java.util.UUID

/** 剧本文件的读写。格式和网页版一致，网页版导出的剧本也能导入。 */
object StudioScriptFile {
    private const val TYPE = "EPhone_Studio_Script"

    fun fileName(s: StudioScript) = "[剧本]${s.name}.json"

    fun write(s: StudioScript): String {
        val data = JSONObject().put("name", s.name).put("storyBackground", s.background).put("storyGoal", s.goal)
            .put("openingRemark", s.opening).put("character1_identity", s.char1).put("character2_identity", s.char2)
        return JSONObject().put("type", TYPE).put("version", 1).put("data", data).toString(2)
    }

    /** 读出来是一个新剧本：换新编号，名字后面加“ (导入)”。 */
    fun read(text: String): StudioScript {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: throw IOException("文件格式不正确，缺少必要字段。")
        val data = if (root.optString("type") == TYPE && root.optJSONObject("data") != null) {
            root.getJSONObject("data")
        } else if (root.has("name") && root.has("storyBackground")) {
            root
        } else {
            throw IOException("文件格式不正确，缺少必要字段。")
        }
        return StudioScript(
            UUID.randomUUID().toString(),
            data.optString("name") + " (导入)",
            data.optString("storyBackground"),
            data.optString("storyGoal"),
            data.optString("openingRemark"),
            data.optString("character1_identity"),
            data.optString("character2_identity"),
        )
    }
}
