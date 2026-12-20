package com.baiyu.phone.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, DAY, NIGHT }

class ThemeSettingsStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("theme", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val mode: StateFlow<ThemeMode> = state

    fun set(m: ThemeMode) {
        prefs.edit().putString("mode", m.name).apply()
        state.value = m
    }

    private fun read(): ThemeMode =
        runCatching { ThemeMode.valueOf(prefs.getString("mode", null) ?: "SYSTEM") }
            .getOrDefault(ThemeMode.SYSTEM)
}
