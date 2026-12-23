package com.baiyu.phone.data.settings

import android.content.Context
import com.baiyu.phone.data.backup.FileRefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 一对情头：我的头像、对方的头像（都是本地图片路径，归这对情头自己所有）和描述。 */
data class CouplePair(
    val id: String,
    val userAvatar: String,
    val charAvatar: String,
    val description: String
)

/** 某个角色的情侣头像设置：是否开启、当前描述、情头库。 */
data class Couple(
    val enabled: Boolean = false,
    val description: String = "",
    val pairs: List<CouplePair> = emptyList()
)

/** 每个角色单独的情侣头像模式和情头库。随备份走。 */
class CoupleStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("couple", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<Map<String, Couple>> = state

    fun of(cid: String): Couple = state.value[cid] ?: Couple()

    fun setMode(cid: String, enabled: Boolean, description: String) =
        update(cid) { it.copy(enabled = enabled, description = description) }

    fun addPair(cid: String, pair: CouplePair) = update(cid) { it.copy(pairs = it.pairs + pair) }

    fun removePair(cid: String, id: String) {
        val gone = of(cid).pairs.firstOrNull { it.id == id } ?: return
        update(cid) { c -> c.copy(pairs = c.pairs.filter { it.id != id }) }
        listOf(gone.userAvatar, gone.charAvatar).forEach {
            if (it.isNotBlank() && !it.startsWith("http")) File(it).delete()
        }
    }

    /** 备份导出：图片换成备份里的编号，已经删掉的角色不带。 */
    fun export(refs: FileRefs, ids: Set<String>): JSONObject {
        val o = JSONObject()
        state.value.forEach { (cid, c) -> if (cid in ids) o.put(cid, toJson(c) { refs.ref(it) }) }
        return o
    }

    /** 导入备份覆盖：备份里没有就清空。 */
    fun restore(o: JSONObject?, file: (String) -> String) {
        val map = HashMap<String, Couple>()
        o?.keys()?.forEach { cid -> o.optJSONObject(cid)?.let { map[cid] = parse(it, file) } }
        save(map)
    }

    private fun update(cid: String, f: (Couple) -> Couple) = save(state.value + (cid to f(of(cid))))

    private fun save(m: Map<String, Couple>) {
        state.value = m
        val o = JSONObject()
        m.forEach { (cid, c) -> o.put(cid, toJson(c) { it }) }
        prefs.edit().putString("data", o.toString()).apply()
    }

    private fun read(): Map<String, Couple> {
        val raw = prefs.getString("data", null) ?: return emptyMap()
        return runCatching {
            val o = JSONObject(raw)
            val map = HashMap<String, Couple>()
            o.keys().forEach { cid -> o.optJSONObject(cid)?.let { map[cid] = parse(it) { p -> p } } }
            map
        }.getOrDefault(emptyMap())
    }

    private fun toJson(c: Couple, path: (String) -> String): JSONObject {
        val pairs = JSONArray()
        c.pairs.forEach {
            pairs.put(
                JSONObject().put("id", it.id).put("userAvatar", path(it.userAvatar))
                    .put("charAvatar", path(it.charAvatar)).put("description", it.description)
            )
        }
        return JSONObject().put("enabled", c.enabled).put("description", c.description).put("pairs", pairs)
    }

    private fun parse(o: JSONObject, file: (String) -> String): Couple {
        val list = ArrayList<CouplePair>()
        o.optJSONArray("pairs")?.let { a ->
            for (i in 0 until a.length()) {
                val p = a.optJSONObject(i) ?: continue
                list.add(
                    CouplePair(
                        p.optString("id"),
                        file(p.optString("userAvatar")),
                        file(p.optString("charAvatar")),
                        p.optString("description")
                    )
                )
            }
        }
        return Couple(o.optBoolean("enabled", false), o.optString("description"), list)
    }

    companion object {
        @Volatile
        private var instance: CoupleStore? = null

        fun get(ctx: Context): CoupleStore = instance ?: synchronized(this) {
            instance ?: CoupleStore(ctx.applicationContext).also { instance = it }
        }
    }
}
