package com.baiyu.phone.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/** 后台活动设置。levels：角色编号 → low / medium / high，没有就是关。 */
data class BackgroundConfig(
    val enabled: Boolean = false,
    val seconds: Int = 60,
    val levels: Map<String, String> = emptyMap()
)

class BackgroundStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("background", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(
        decode(runCatching { JSONObject(prefs.getString("data", "{}").orEmpty()) }.getOrNull())
    )
    val config = state.asStateFlow()

    fun save(c: BackgroundConfig) {
        state.value = c
        prefs.edit().putString("data", encode(c).toString()).apply()
    }

    fun export(): JSONObject = encode(state.value)

    /** 导入备份：整份覆盖，备份里没有就回到默认。 */
    fun restore(o: JSONObject?) = save(decode(o))

    private fun encode(c: BackgroundConfig): JSONObject {
        val levels = JSONObject()
        c.levels.forEach { (id, level) -> levels.put(id, level) }
        return JSONObject().put("enabled", c.enabled).put("seconds", c.seconds).put("levels", levels)
    }

    private fun decode(o: JSONObject?): BackgroundConfig {
        if (o == null) return BackgroundConfig()
        val levels = o.optJSONObject("levels")
        return BackgroundConfig(
            o.optBoolean("enabled"),
            o.optInt("seconds", 60).coerceAtLeast(30),
            levels?.keys()?.asSequence()?.associateWith { levels.optString(it) }.orEmpty()
        )
    }

    companion object {
        @Volatile private var instance: BackgroundStore? = null
        fun get(ctx: Context): BackgroundStore = instance ?: synchronized(this) {
            instance ?: BackgroundStore(ctx.applicationContext).also { instance = it }
        }
    }
}
