package com.baiyu.phone.data.date

import android.content.Context
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.music.MusicStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** 一个约会场景。cost 是这次约会要花的钱（从我的钱包扣）。imagePrompt 是AI给的场景图描述，暂时只存着。 */
data class DateScene(val id: String, val name: String, val cost: Int, val imagePrompt: String)

/**
 * 一场约会的结算记录。ratingType：perfect、romantic、passionate、anticipation。
 * story 是整场约会的文字，一段一段放在列表里（最后一段是结尾旁白）。
 */
data class DateRecord(
    val id: String,
    val characterId: String,
    val charName: String,
    val sceneName: String,
    val rating: String,
    val ratingType: String,
    val story: List<String>,
    val timestamp: Long,
)

/** background 是自定义约会背景图（图片转成的文字），空表示用默认渐变色。 */
data class DateState(
    val scenes: List<DateScene> = emptyList(),
    val records: List<DateRecord> = emptyList(),
    val prompt: String = "",
    val bookIds: List<String> = emptyList(),
    val background: String = "",
    val style: String = "",
    val spriteGroupId: String = "",
    val spriteGroups: List<DateSpriteGroup> = emptyList(),
    val presets: List<DatePreset> = emptyList(),
)

/** 约会大作战的全部数据（场景、约会记录、设置、立绘、预设）。备份时跟设置一起进出。全应用只用一份，用 get 取。 */
class DateStore private constructor(private val context: Context) {
    private val prefs = context.getSharedPreferences("date_app", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<DateState> = state

    fun addScenes(list: List<DateScene>) = save(state.value.copy(scenes = state.value.scenes + list))

    fun deleteScene(id: String) = save(state.value.copy(scenes = state.value.scenes.filter { it.id != id }))

    fun addRecord(r: DateRecord) = save(state.value.copy(records = listOf(r) + state.value.records))

    fun deleteRecord(id: String) = save(state.value.copy(records = state.value.records.filter { it.id != id }))

    fun setSettings(prompt: String, style: String, bookIds: List<String>, background: String, spriteGroupId: String) =
        save(
            state.value.copy(
                prompt = prompt, style = style, bookIds = bookIds,
                background = background, spriteGroupId = spriteGroupId,
            )
        )

    fun saveSpriteGroup(group: DateSpriteGroup) {
        val list = state.value.spriteGroups
        val next = if (list.any { it.id == group.id }) list.map { if (it.id == group.id) group else it } else list + group
        save(state.value.copy(spriteGroups = next))
    }

    fun deleteSpriteGroup(id: String) {
        val s = state.value
        save(
            s.copy(
                spriteGroups = s.spriteGroups.filter { it.id != id },
                spriteGroupId = if (s.spriteGroupId == id) "" else s.spriteGroupId,
                presets = s.presets.map { if (it.spriteGroupId == id) it.copy(spriteGroupId = "") else it },
            )
        )
    }

    fun savePreset(preset: DatePreset) {
        val list = state.value.presets
        val next = if (list.any { it.id == preset.id }) list.map { if (it.id == preset.id) preset else it } else list + preset
        save(state.value.copy(presets = next))
    }

    fun deletePreset(id: String) = save(state.value.copy(presets = state.value.presets.filter { it.id != id }))

    /** 备份里顺带装上音乐曲库。 */
    fun export(): JSONObject = encode(state.value).put("music", MusicStore.get(context).export())

    /** 导入备份覆盖：备份里没有就清空。 */
    fun restore(o: JSONObject?) {
        MusicStore.get(context).restore(o?.optJSONObject("music"))
        save(if (o == null) DateState() else decode(o))
    }

    private fun save(s: DateState) {
        state.value = s
        prefs.edit().putString("data", encode(s).toString()).apply()
    }

    private fun read(): DateState {
        val raw = prefs.getString("data", null) ?: return DateState()
        return runCatching { decode(JSONObject(raw)) }.getOrDefault(DateState())
    }

    private fun encode(s: DateState): JSONObject {
        val scenes = s.scenes.map {
            JSONObject().put("id", it.id).put("name", it.name).put("cost", it.cost).put("imagePrompt", it.imagePrompt)
        }
        val records = s.records.map {
            JSONObject().put("id", it.id).put("characterId", it.characterId).put("charName", it.charName)
                .put("sceneName", it.sceneName).put("rating", it.rating).put("ratingType", it.ratingType)
                .put("story", JSONArray(it.story)).put("timestamp", it.timestamp)
        }
        return JSONObject().put("scenes", JSONArray(scenes)).put("records", JSONArray(records))
            .put("prompt", s.prompt).put("books", JSONArray(s.bookIds)).put("background", s.background)
            .put("style", s.style).put("spriteGroupId", s.spriteGroupId)
            .put("spriteGroups", JSONArray(s.spriteGroups.map { it.toJson() }))
            .put("presets", JSONArray(s.presets.map { it.toJson() }))
    }

    private fun decode(o: JSONObject) = DateState(
        scenes = jsonObjects(o.optJSONArray("scenes")).map {
            DateScene(it.optString("id"), it.optString("name"), it.optInt("cost"), it.optString("imagePrompt"))
        },
        records = jsonObjects(o.optJSONArray("records")).map {
            DateRecord(
                it.optString("id"), it.optString("characterId"), it.optString("charName"),
                it.optString("sceneName"), it.optString("rating"), it.optString("ratingType"),
                jsonStrings(it.optJSONArray("story")),
                it.optLong("timestamp"),
            )
        },
        prompt = o.optString("prompt"),
        bookIds = jsonStrings(o.optJSONArray("books")),
        background = o.optString("background"),
        style = o.optString("style"),
        spriteGroupId = o.optString("spriteGroupId"),
        spriteGroups = jsonObjects(o.optJSONArray("spriteGroups")).map { spriteGroupOf(it) },
        presets = jsonObjects(o.optJSONArray("presets")).map { presetOf(it) },
    )

    private suspend fun extraPrompt(): String {
        val s = state.value
        if (s.bookIds.isEmpty()) return s.prompt
        val books = (context as BaiyuApp).db.worldBookDao().getByIds(s.bookIds)
            .joinToString("\n") { "[${it.name}]: ${it.content}" }
        if (books.isBlank()) return s.prompt
        return s.prompt + "\n# 核心世界观设定 (你必须严格遵守)\n" + books
    }

    companion object {
        @Volatile
        private var instance: DateStore? = null

        fun get(ctx: Context): DateStore = instance ?: synchronized(this) {
            instance ?: DateStore(ctx.applicationContext).also { instance = it }
        }

        /** 专属提示词加额外世界书。约会页面打开后一定已经建好。 */
        suspend fun customPrompt(): String = instance?.extraPrompt().orEmpty()

        fun customStyle(): String = instance?.state?.value?.style.orEmpty()

        /** 当前选中的立绘组里的立绘，没选就是空的。 */
        fun activeSprites(): List<DateSprite> {
            val s = instance?.state?.value ?: return emptyList()
            return s.spriteGroups.firstOrNull { it.id == s.spriteGroupId }?.sprites.orEmpty()
        }
    }
}
