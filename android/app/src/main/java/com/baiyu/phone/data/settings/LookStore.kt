package com.baiyu.phone.data.settings

import android.content.Context
import com.baiyu.phone.data.backup.FileRefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * picks：谁用了哪个头像框、我在每个聊天里的头像、每个聊天佩戴的亲密徽章（键是“badge:聊天号”）；
 * frames：自己上传的头像框；personas：我的人设库；sparks：每个聊天的火花设置；
 * unlocks：每个聊天解锁过的亲密徽章，存成“门槛分:解锁时间”，多个用逗号隔开。
 */
data class Looks(
    val picks: Map<String, String> = emptyMap(),
    val frames: List<String> = emptyList(),
    val personas: List<Persona> = emptyList(),
    val sparks: Map<String, String> = emptyMap(),
    val unlocks: Map<String, String> = emptyMap()
)

/** 人设库里的一条：人设文字加头像（图片路径，可以为空）。 */
data class Persona(val text: String, val avatar: String = "")

/** 头像与头像框。头像框的值是网址（内置）或图片路径（自己上传），空字符串表示“无”。 */
class LookStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("looks", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<Looks> = state

    fun pick(key: String, v: String) {
        val old = state.value.picks[key].orEmpty()
        save(state.value.copy(picks = state.value.picks + (key to v)))
        deleteIfUnused(old)
    }

    fun addFrames(paths: List<String>) = save(state.value.copy(frames = state.value.frames + paths))

    fun removeFrame(path: String) {
        save(state.value.copy(frames = state.value.frames - path))
        deleteIfUnused(path)
    }

    fun setPersonas(list: List<Persona>) {
        val old = state.value.personas.map { it.avatar }
        save(state.value.copy(personas = list))
        old.forEach { deleteIfUnused(it) }
    }

    /** 选了图但没保存时，把图删掉（还有别处在用就保留）。 */
    fun dropImage(path: String) = deleteIfUnused(path)

    fun setSpark(cid: String, v: String) = save(state.value.copy(sparks = state.value.sparks + (cid to v)))

    fun setUnlocks(cid: String, v: String) = save(state.value.copy(unlocks = state.value.unlocks + (cid to v)))

    /** 备份导出：图片换成备份里的编号，已经删掉的角色不带。 */
    fun export(refs: FileRefs, ids: Set<String>): JSONObject {
        val picks = JSONObject()
        state.value.picks.forEach { (k, v) ->
            if (k == "weibo:user" || k == TAROT_HISTORY || k == DESKTOP_FRAME || k == NAI || k == IMAGE_QUALITY || k == OFFLINE_PRESETS || k == API_PRESETS || k.startsWith(TEMPLATE_IMAGE) || k.startsWith(PAGE_TEMPLATE) || k.split(":").getOrNull(1) in ids) picks.put(k, if (v.startsWith("/")) refs.ref(v) else v)
        }
        val frames = JSONArray()
        state.value.frames.forEach { frames.put(refs.ref(it)) }
        val personas = JSONArray()
        state.value.personas.forEach {
            personas.put(
                JSONObject().put("text", it.text)
                    .put("avatar", if (it.avatar.isBlank()) "" else refs.ref(it.avatar))
            )
        }
        val sparks = JSONObject()
        state.value.sparks.forEach { (k, v) -> if (k in ids) sparks.put(k, v) }
        val unlocks = JSONObject()
        state.value.unlocks.forEach { (k, v) -> if (k in ids) unlocks.put(k, v) }
        return JSONObject().put("picks", picks).put("frames", frames)
            .put("personas", personas).put("sparks", sparks).put("unlocks", unlocks)
    }

    /** 导入备份覆盖：备份里没有就清空。 */
    fun restore(o: JSONObject?, file: (String) -> String) = save(parse(o, file))

    private fun parse(o: JSONObject?, file: (String) -> String): Looks {
        val picks = HashMap<String, String>()
        o?.optJSONObject("picks")?.let { p -> p.keys().forEach { picks[it] = file(p.optString(it)) } }
        val frames = ArrayList<String>()
        o?.optJSONArray("frames")?.let { a ->
            for (i in 0 until a.length()) file(a.optString(i)).takeIf { it.isNotBlank() }?.let { frames.add(it) }
        }
        val personas = ArrayList<Persona>()
        o?.optJSONArray("personas")?.let { a ->
            for (i in 0 until a.length()) {
                val p = a.optJSONObject(i) ?: continue
                val avatar = p.optString("avatar")
                personas.add(Persona(p.optString("text"), if (avatar.isBlank()) "" else file(avatar)))
            }
        }
        val sparks = HashMap<String, String>()
        o?.optJSONObject("sparks")?.let { s -> s.keys().forEach { sparks[it] = s.optString(it) } }
        val unlocks = HashMap<String, String>()
        o?.optJSONObject("unlocks")?.let { s -> s.keys().forEach { unlocks[it] = s.optString(it) } }
        return Looks(picks, frames, personas, sparks, unlocks)
    }

    private fun deleteIfUnused(path: String) {
        if (path.isBlank() || path.startsWith("http")) return
        val s = state.value
        if (path !in s.frames && path !in s.picks.values && s.personas.none { it.avatar == path }) File(path).delete()
    }

    private fun save(v: Looks) {
        state.value = v
        val picks = JSONObject()
        v.picks.forEach { (k, p) -> picks.put(k, p) }
        val personas = JSONArray()
        v.personas.forEach { personas.put(JSONObject().put("text", it.text).put("avatar", it.avatar)) }
        val sparks = JSONObject()
        v.sparks.forEach { (k, s) -> sparks.put(k, s) }
        val unlocks = JSONObject()
        v.unlocks.forEach { (k, s) -> unlocks.put(k, s) }
        val json = JSONObject().put("picks", picks).put("frames", JSONArray(v.frames))
            .put("personas", personas).put("sparks", sparks).put("unlocks", unlocks)
        prefs.edit().putString("data", json.toString()).apply()
    }

    private fun read(): Looks {
        val raw = prefs.getString("data", null) ?: return Looks()
        return runCatching { parse(JSONObject(raw)) { it } }.getOrDefault(Looks())
    }

    companion object {
        @Volatile
        private var instance: LookStore? = null

        fun get(ctx: Context): LookStore = instance ?: synchronized(this) {
            instance ?: LookStore(ctx.applicationContext).also { instance = it }
        }

        /** 心声弹窗背景图，按角色分开。 */
        fun voiceBg(cid: String) = "voicebg:$cid"

        const val DESKTOP_FRAME = "desktop:profile"
        const val NAI = "nai"
        const val IMAGE_QUALITY = "imageQuality"
        const val OFFLINE_PRESETS = "offlinePresets"
        const val API_PRESETS = "apiPresets"

        /** 塔罗占卜历史。 */
        const val TAROT_HISTORY = "tarot:history"

        /** 页面模板的图片素材：键是这个前缀加图片名字。 */
        const val TEMPLATE_IMAGE = "tplimg:"

        /** 聊天页以外的页面模板，键是“pagetpl:页面”。 */
        const val PAGE_TEMPLATE = "pagetpl:"

        /** 上传图片时的压缩清晰度，100 是不压缩。默认和网页版一样是 70。 */
        fun uploadQuality(ctx: Context): Int = get(ctx).value.value.picks[IMAGE_QUALITY]?.toIntOrNull() ?: 70

        fun aiFrame(cid: String) = "ai:$cid"
        fun myFrame(cid: String) = "my:$cid"
        fun memberFrame(gid: String, mid: String) = "member:$gid:$mid"
        fun myAvatar(cid: String) = "myAvatar:$cid"
        fun badgeKey(cid: String) = "badge:$cid"
    }
}
