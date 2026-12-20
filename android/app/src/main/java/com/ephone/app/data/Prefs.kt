package com.ephone.app.data

import android.content.Context
import org.json.JSONObject

class AppPrefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("ephone", Context.MODE_PRIVATE)

    var proxyUrl: String
        get() = sp.getString("proxyUrl", "") ?: ""
        set(v) { sp.edit().putString("proxyUrl", v).apply() }

    var apiKey: String
        get() = sp.getString("apiKey", "") ?: ""
        set(v) { sp.edit().putString("apiKey", v).apply() }

    var model: String
        get() = sp.getString("model", "") ?: ""
        set(v) { sp.edit().putString("model", v).apply() }

    var temperature: String
        get() = sp.getString("temperature", "0.8") ?: "0.8"
        set(v) { sp.edit().putString("temperature", v).apply() }

    // 0 跟随系统, 1 日间, 2 夜间
    var themeMode: Int
        get() = sp.getInt("themeMode", 0)
        set(v) { sp.edit().putInt("themeMode", v).apply() }

    fun toJson(): JSONObject = JSONObject().apply {
        put("proxyUrl", proxyUrl)
        put("apiKey", apiKey)
        put("model", model)
        put("temperature", temperature)
        put("themeMode", themeMode)
    }

    fun fromJson(o: JSONObject?) {
        val j = o ?: JSONObject()
        proxyUrl = j.optString("proxyUrl", "")
        apiKey = j.optString("apiKey", "")
        model = j.optString("model", "")
        temperature = j.optString("temperature", "0.8")
        themeMode = j.optInt("themeMode", 0)
    }
}
