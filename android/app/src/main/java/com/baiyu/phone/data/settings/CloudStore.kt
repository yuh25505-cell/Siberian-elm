package com.baiyu.phone.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/** GitHub 云备份的设置。lastAt 是上次上传的时间，只记在本机。 */
data class CloudConfig(
    val token: String = "",
    val user: String = "",
    val repo: String = "",
    val path: String = "",
    val auto: Boolean = false,
    val interval: String = "30",
    val lastAt: Long = 0L
)

class CloudStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("cloud", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val config: StateFlow<CloudConfig> = state

    fun save(c: CloudConfig) {
        state.value = c
        prefs.edit().putString("data", encode(c).toString()).putLong("lastAt", c.lastAt).apply()
    }

    fun export(): JSONObject = encode(state.value)

    /** 导入备份覆盖：备份里没有就清空。 */
    fun restore(o: JSONObject?) = save(parse(o ?: JSONObject()))

    private fun encode(c: CloudConfig) = JSONObject()
        .put("token", c.token).put("user", c.user).put("repo", c.repo)
        .put("path", c.path).put("auto", c.auto).put("interval", c.interval)

    private fun parse(o: JSONObject) = CloudConfig(
        o.optString("token"), o.optString("user"), o.optString("repo"), o.optString("path"),
        o.optBoolean("auto"), o.optString("interval", "30")
    )

    private fun read(): CloudConfig {
        val raw = prefs.getString("data", null) ?: return CloudConfig()
        val c = runCatching { parse(JSONObject(raw)) }.getOrDefault(CloudConfig())
        return c.copy(lastAt = prefs.getLong("lastAt", 0L))
    }

    companion object {
        @Volatile
        private var instance: CloudStore? = null

        fun get(ctx: Context): CloudStore = instance ?: synchronized(this) {
            instance ?: CloudStore(ctx.applicationContext).also { instance = it }
        }
    }
}
