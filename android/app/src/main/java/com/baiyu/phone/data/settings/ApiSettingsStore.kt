package com.baiyu.phone.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class ApiConfig(val baseUrl: String, val apiKey: String, val model: String) {
    val ready: Boolean get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()
}

class ApiSettingsStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("api", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val config: StateFlow<ApiConfig> = state

    fun save(c: ApiConfig) {
        prefs.edit()
            .putString("baseUrl", c.baseUrl)
            .putString("apiKey", c.apiKey)
            .putString("model", c.model)
            .apply()
        state.value = c
    }

    private fun read() = ApiConfig(
        prefs.getString("baseUrl", "") ?: "",
        prefs.getString("apiKey", "") ?: "",
        prefs.getString("model", "") ?: ""
    )
}
