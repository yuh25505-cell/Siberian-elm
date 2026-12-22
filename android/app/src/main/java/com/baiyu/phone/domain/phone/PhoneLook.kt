package com.baiyu.phone.domain.phone

import org.json.JSONArray
import org.json.JSONObject

/** 角色手机的外观和外观预设。预设所有角色通用，跟手机内容存在一起，会进备份。 */
object PhoneLook {
    const val PRESETS = "phone_presets"
    private val fields = listOf("wallpaper", "appWallpaper", "icons", "widgets")

    /** 只摘出外观部分。 */
    fun pick(data: JSONObject): JSONObject {
        val src = JSONObject(data.toString())
        val out = JSONObject()
        fields.forEach { out.put(it, src.opt(it)) }
        return out
    }

    /** 用预设整套换掉当前外观，手机里的内容不动。 */
    fun apply(data: JSONObject, preset: JSONObject): JSONObject {
        val out = JSONObject(data.toString())
        val look = pick(preset)
        fields.forEach {
            out.remove(it)
            out.put(it, look.opt(it))
        }
        return out
    }

    fun wrap(list: List<JSONObject>): JSONObject = JSONObject().put("list", JSONArray(list))

    fun preset(name: String, data: JSONObject): JSONObject = JSONObject().put("name", name).put("data", pick(data))

    /** 读导入的预设文件，格式不对返回 null。 */
    fun parse(text: String): JSONObject? = runCatching {
        val o = JSONObject(text)
        val name = o.optString("name")
        val data = o.optJSONObject("data")
        if (name.isEmpty() || data == null) null else preset("$name (导入)", data)
    }.getOrNull()
}
