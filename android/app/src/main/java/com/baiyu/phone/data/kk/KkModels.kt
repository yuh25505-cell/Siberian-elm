package com.baiyu.phone.data.kk

import org.json.JSONArray
import org.json.JSONObject

data class KkItem(val name: String, val content: String)

data class KkArea(val name: String, val description: String, val imagePrompt: String, val items: List<KkItem>)

data class KkFile(val fileName: String, val content: String)

data class KkGame(val name: String, val playtime: String)

data class KkComputer(
    val browser: List<String> = emptyList(),
    val movies: List<String> = emptyList(),
    val files: List<KkFile> = emptyList(),
    val secret: KkFile? = null,
    val games: List<KkGame> = emptyList(),
)

/** 一个角色的家。computer 为 null 表示生成时没要电脑。 */
data class KkHouse(
    val location: String,
    val description: String,
    val imagePrompt: String,
    val areas: List<KkArea>,
    val computer: KkComputer?,
)

/** 房屋数据和 JSON 互相转换。格式和网页版一样。 */
object KkJson {
    fun house(o: JSONObject): KkHouse {
        val areas = o.optJSONObject("areas")
        return KkHouse(
            o.optString("location"),
            o.optString("description"),
            o.optString("locationImagePrompt"),
            areas?.keys()?.asSequence()?.mapNotNull { name ->
                areas.optJSONObject(name)?.let { a ->
                    KkArea(name, a.optString("description"), a.optString("imagePrompt"), items(a.optJSONArray("items")))
                }
            }?.toList().orEmpty(),
            o.optJSONObject("computer")?.let { computer(it) },
        )
    }

    fun items(a: JSONArray?): List<KkItem> = objects(a)
        .map { KkItem(it.optString("name"), it.optString("content")) }
        .filter { it.name.isNotBlank() }

    fun computer(c: JSONObject) = KkComputer(
        strings(c.optJSONArray("browser_history")),
        strings(c.optJSONArray("movies")),
        objects(c.optJSONArray("local_files")).map { file(it) }.filter { it.fileName.isNotBlank() },
        c.optJSONObject("secret_folder")?.let { file(it) },
        games(c.optJSONArray("steam_games")),
    )

    fun games(a: JSONArray?): List<KkGame> = objects(a)
        .map { KkGame(it.optString("name"), it.optString("playtime")) }
        .filter { it.name.isNotBlank() }

    fun encode(h: KkHouse): JSONObject {
        val areas = JSONObject()
        h.areas.forEach { a ->
            areas.put(
                a.name,
                JSONObject().put("description", a.description).put("imagePrompt", a.imagePrompt)
                    .put("items", JSONArray(a.items.map { JSONObject().put("name", it.name).put("content", it.content) })),
            )
        }
        val o = JSONObject().put("location", h.location).put("description", h.description)
            .put("locationImagePrompt", h.imagePrompt).put("areas", areas)
        h.computer?.let { c ->
            val pc = JSONObject()
                .put("browser_history", JSONArray(c.browser))
                .put("movies", JSONArray(c.movies))
                .put("local_files", JSONArray(c.files.map { encodeFile(it) }))
                .put("steam_games", JSONArray(c.games.map { JSONObject().put("name", it.name).put("playtime", it.playtime) }))
            c.secret?.let { pc.put("secret_folder", encodeFile(it)) }
            o.put("computer", pc)
        }
        return o
    }

    private fun encodeFile(f: KkFile) = JSONObject().put("fileName", f.fileName).put("content", f.content)

    private fun file(o: JSONObject) = KkFile(o.optString("fileName"), o.optString("content"))

    private fun objects(a: JSONArray?) = if (a == null) emptyList() else List(a.length()) { a.optJSONObject(it) }.filterNotNull()

    private fun strings(a: JSONArray?) =
        if (a == null) emptyList() else List(a.length()) { a.optString(it) }.filter { it.isNotBlank() }
}
