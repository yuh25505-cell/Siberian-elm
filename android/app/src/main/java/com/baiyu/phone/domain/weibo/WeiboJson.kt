package com.baiyu.phone.domain.weibo

import org.json.JSONArray
import org.json.JSONObject

/** 把AI返回的文字读成对象列表。去掉代码块符号；整段是数组就用数组；是对象就找指定名字或第一个数组；再不行截取 [ 到 ]。 */
internal object WeiboJson {
    fun array(raw: String, key: String): List<JSONObject> {
        val t = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val arr: JSONArray = runCatching { JSONArray(t) }.getOrNull()
            ?: runCatching {
                val o = JSONObject(t)
                o.optJSONArray(key)
                    ?: o.keys().asSequence().map { o.opt(it) }.filterIsInstance<JSONArray>().first()
            }.getOrNull()
            ?: runCatching { JSONArray(t.substring(t.indexOf('['), t.lastIndexOf(']') + 1)) }.getOrNull()
            ?: return emptyList()
        return List(arr.length()) { arr.optJSONObject(it) }.filterNotNull()
    }
}
