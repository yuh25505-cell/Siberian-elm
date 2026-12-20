package com.ephone.app.ui

sealed interface Route {
    data object Home : Route
    data object Studio : Route
    data class StudioEdit(val id: Long?) : Route
    data object StudioHistory : Route
    data object Settings : Route
}
