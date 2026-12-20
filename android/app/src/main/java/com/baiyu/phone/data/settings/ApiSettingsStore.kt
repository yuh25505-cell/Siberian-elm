package com.baiyu.phone.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 接口设置。地址正好是 Gemini 官方地址时走 Gemini 官方方式，其它都按兼容接口处理。
 * 密钥可以填多个（逗号或换行隔开），每次回复随机取一个。
 */
data class ApiConfig(
    val baseUrl: String,
    val apiKeys: String,
    val model: String,
    val temperature: Float = DEFAULT_TEMPERATURE
) {
    val isGemini: Boolean get() = baseUrl.trim().trimEnd('/') == GEMINI_URL

    val keys: List<String>
        get() = apiKeys.split(Regex("[,\\s]+")).map { it.trim() }.filter { it.isNotEmpty() }

    val ready: Boolean get() = baseUrl.isNotBlank() && keys.isNotEmpty() && model.isNotBlank()

    fun pickKey(): String = keys.random()

    companion object {
        const val GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        const val DEFAULT_TEMPERATURE = 0.8f
    }
}

class ApiSettingsStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("api", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val config: StateFlow<ApiConfig> = state

    fun save(c: ApiConfig) {
        prefs.edit()
            .putString("baseUrl", c.baseUrl)
            .putString("apiKeys", c.apiKeys)
            .putString("model", c.model)
            .putFloat("temperature", c.temperature)
            .apply()
        state.value = c
    }

    private fun read() = ApiConfig(
        prefs.getString("baseUrl", "") ?: "",
        prefs.getString("apiKeys", "") ?: "",
        prefs.getString("model", "") ?: "",
        prefs.getFloat("temperature", ApiConfig.DEFAULT_TEMPERATURE)
    )
}
