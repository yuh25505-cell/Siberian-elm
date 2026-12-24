package com.baiyu.phone.data.settings

import android.content.Context
import org.json.JSONObject

/** 来电铃声和消息提示音的网址，没填就用网页版的默认声音。 */
class SoundStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("sounds", Context.MODE_PRIVATE)

    var ringtone: String
        get() = prefs.getString("ringtone", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_RINGTONE
        set(v) = prefs.edit().putString("ringtone", v.trim()).apply()

    var message: String
        get() = prefs.getString("message", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_MESSAGE
        set(v) = prefs.edit().putString("message", v.trim()).apply()

    fun export(): JSONObject = JSONObject().put("ringtone", ringtone).put("message", message)

    /** 导入备份：整份覆盖，备份里没有就回到默认。 */
    fun restore(o: JSONObject?) {
        ringtone = o?.optString("ringtone").orEmpty()
        message = o?.optString("message").orEmpty()
    }

    companion object {
        private const val DEFAULT_RINGTONE = "https://files.catbox.moe/3w7gla.mp3"
        private const val DEFAULT_MESSAGE = "https://files.catbox.moe/k369mf.mp3"

        @Volatile private var instance: SoundStore? = null
        fun get(ctx: Context): SoundStore = instance ?: synchronized(this) {
            instance ?: SoundStore(ctx.applicationContext).also { instance = it }
        }
    }
}
