package com.baiyu.phone.data.settings

import android.content.Context
import com.baiyu.phone.data.backup.FileRefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 宠物聊天的一句话：sender 是 user / pet / char。 */
data class PetLine(val sender: String, val name: String, val content: String)

/** 某个角色和我一起养的宠物。image 是表情、网址或本地图片路径。 */
data class Pet(
    val type: String = NONE,
    val name: String = "",
    val image: String = EGG,
    val persona: String = "一只可爱的小宠物，对世界充满好奇。",
    val history: List<PetLine> = emptyList(),
    val show: Boolean = false,
    val size: Int = 100,
    val posX: Float = 0.5f,
    val posY: Float = 0.8f,
    val hunger: Int = 100,
    val happiness: Int = 100,
    val toUser: Int = 50,
    val toChar: Int = 50,
    val updated: Long = System.currentTimeMillis()
) {
    val hasKind: Boolean get() = type.isNotBlank() && type != NONE
    val isPicture: Boolean get() = image.startsWith("/") || image.startsWith("http") || image.startsWith("data:image")

    /** 每过一小时饱食度减 5、心情减 3，不满一小时的零头留到下次算。 */
    fun decayed(now: Long): Pet {
        val n = ((now - updated) / HOUR).toInt()
        if (n <= 0) return this
        return copy(
            hunger = (hunger - 5 * n).coerceAtLeast(0),
            happiness = (happiness - 3 * n).coerceAtLeast(0),
            updated = updated + n * HOUR
        )
    }

    /** 喂食、玩耍、抚摸。byUser 为真时加对我的亲密度，否则加对角色的。不认识的动作返回 null。 */
    fun act(action: String, byUser: Boolean): Pet? {
        val (food, mood, close) = when (action) {
            "feed" -> Triple(20, 5, 10)
            "play" -> Triple(-10, 15, 15)
            "touch" -> Triple(0, 10, 5)
            else -> return null
        }
        return copy(
            hunger = (hunger + food).coerceIn(0, 100),
            happiness = (happiness + mood).coerceIn(0, 100),
            toUser = if (byUser) (toUser + close).coerceAtMost(100) else toUser,
            toChar = if (byUser) toChar else (toChar + close).coerceAtMost(100)
        )
    }

    companion object {
        const val NONE = "无"
        const val EGG = "🥚"
        const val HOUR = 3_600_000L
    }
}

/** 每个角色单独的宠物。表里有这个角色就是已领养。随备份走。 */
class PetStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("pet", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<Map<String, Pet>> = state

    fun of(cid: String): Pet? = state.value[cid]?.decayed(System.currentTimeMillis())

    @Synchronized
    fun adopt(cid: String) {
        if (cid !in state.value) save(state.value + (cid to Pet()))
    }

    /** 改已经领养的宠物；没领养就什么都不做，返回 null。 */
    @Synchronized
    fun update(cid: String, f: (Pet) -> Pet): Pet? {
        val next = f(of(cid) ?: return null)
        save(state.value + (cid to next))
        return next
    }

    @Synchronized
    fun abandon(cid: String) {
        val gone = state.value[cid] ?: return
        if (gone.image.startsWith("/")) File(gone.image).delete()
        save(state.value - cid)
    }

    /** 备份导出：本地图片换成备份里的编号，已经删掉的角色不带。 */
    fun export(refs: FileRefs, ids: Set<String>): JSONObject {
        val o = JSONObject()
        state.value.forEach { (cid, p) ->
            if (cid in ids) o.put(cid, toJson(p) { if (it.startsWith("/")) refs.ref(it) else it })
        }
        return o
    }

    /** 导入备份覆盖：备份里没有就清空。 */
    @Synchronized
    fun restore(o: JSONObject?, file: (String) -> String) {
        val map = HashMap<String, Pet>()
        o?.keys()?.forEach { cid -> o.optJSONObject(cid)?.let { map[cid] = parse(it, file) } }
        save(map)
    }

    private fun save(m: Map<String, Pet>) {
        state.value = m
        val o = JSONObject()
        m.forEach { (cid, p) -> o.put(cid, toJson(p) { it }) }
        prefs.edit().putString("data", o.toString()).apply()
    }

    private fun read(): Map<String, Pet> {
        val raw = prefs.getString("data", null) ?: return emptyMap()
        return runCatching {
            val o = JSONObject(raw)
            val map = HashMap<String, Pet>()
            o.keys().forEach { cid -> o.optJSONObject(cid)?.let { map[cid] = parse(it) { p -> p } } }
            map
        }.getOrDefault(emptyMap<String, Pet>())
    }

    private fun toJson(p: Pet, path: (String) -> String): JSONObject {
        val lines = JSONArray()
        p.history.forEach {
            lines.put(JSONObject().put("sender", it.sender).put("name", it.name).put("content", it.content))
        }
        return JSONObject()
            .put("type", p.type).put("name", p.name).put("image", path(p.image)).put("persona", p.persona)
            .put("history", lines).put("show", p.show).put("size", p.size)
            .put("posX", p.posX.toDouble()).put("posY", p.posY.toDouble())
            .put("hunger", p.hunger).put("happiness", p.happiness)
            .put("toUser", p.toUser).put("toChar", p.toChar).put("updated", p.updated)
    }

    private fun parse(o: JSONObject, file: (String) -> String): Pet {
        val lines = ArrayList<PetLine>()
        o.optJSONArray("history")?.let { a ->
            for (i in 0 until a.length()) {
                val l = a.optJSONObject(i) ?: continue
                lines.add(PetLine(l.optString("sender"), l.optString("name"), l.optString("content")))
            }
        }
        return Pet(
            type = o.optString("type", Pet.NONE),
            name = o.optString("name"),
            image = file(o.optString("image", Pet.EGG)).ifBlank { Pet.EGG },
            persona = o.optString("persona"),
            history = lines,
            show = o.optBoolean("show"),
            size = o.optInt("size", 100),
            posX = o.optDouble("posX", 0.5).toFloat(),
            posY = o.optDouble("posY", 0.8).toFloat(),
            hunger = o.optInt("hunger", 100),
            happiness = o.optInt("happiness", 100),
            toUser = o.optInt("toUser", 50),
            toChar = o.optInt("toChar", 50),
            updated = o.optLong("updated", System.currentTimeMillis())
        )
    }

    companion object {
        @Volatile
        private var instance: PetStore? = null

        fun get(ctx: Context): PetStore = instance ?: synchronized(this) {
            instance ?: PetStore(ctx.applicationContext).also { instance = it }
        }
    }
}
