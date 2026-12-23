package com.baiyu.phone.data.date

import org.json.JSONArray
import org.json.JSONObject

/** 一张立绘。image 是图片转成的文字；x、y、size 是百分比，和网页版一样。 */
data class DateSprite(
    val id: String,
    val description: String = "",
    val image: String = "",
    val x: Int = 50,
    val y: Int = 100,
    val size: Int = 80,
)

data class DateSpriteGroup(val id: String, val name: String, val sprites: List<DateSprite> = emptyList())

/** 约会预设：把当前的约会设置整套存下来。 */
data class DatePreset(
    val id: String,
    val name: String,
    val prompt: String,
    val style: String,
    val background: String,
    val spriteGroupId: String,
    val bookIds: List<String>,
)

internal fun jsonObjects(a: JSONArray?): List<JSONObject> =
    if (a == null) emptyList() else List(a.length()) { a.getJSONObject(it) }

internal fun jsonStrings(a: JSONArray?): List<String> =
    if (a == null) emptyList() else List(a.length()) { a.optString(it) }

internal fun DateSpriteGroup.toJson(): JSONObject {
    val list = sprites.map {
        JSONObject().put("id", it.id).put("description", it.description).put("image", it.image)
            .put("x", it.x).put("y", it.y).put("size", it.size)
    }
    return JSONObject().put("id", id).put("name", name).put("sprites", JSONArray(list))
}

internal fun spriteGroupOf(o: JSONObject) = DateSpriteGroup(
    o.optString("id"),
    o.optString("name"),
    jsonObjects(o.optJSONArray("sprites")).map {
        DateSprite(
            it.optString("id"), it.optString("description"), it.optString("image"),
            it.optInt("x", 50), it.optInt("y", 100), it.optInt("size", 80),
        )
    },
)

internal fun DatePreset.toJson(): JSONObject =
    JSONObject().put("id", id).put("name", name).put("prompt", prompt).put("style", style)
        .put("background", background).put("spriteGroupId", spriteGroupId).put("books", JSONArray(bookIds))

internal fun presetOf(o: JSONObject) = DatePreset(
    o.optString("id"), o.optString("name"), o.optString("prompt"), o.optString("style"),
    o.optString("background"), o.optString("spriteGroupId"), jsonStrings(o.optJSONArray("books")),
)
