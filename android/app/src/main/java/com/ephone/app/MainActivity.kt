package com.ephone.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.ephone.app.data.AppDb
import com.ephone.app.data.AppPrefs
import com.ephone.app.ui.EPhoneTheme
import com.ephone.app.ui.HomeScreen
import com.ephone.app.ui.Ios
import com.ephone.app.ui.Route
import com.ephone.app.ui.SettingsScreen
import com.ephone.app.ui.StudioEditorScreen
import com.ephone.app.ui.StudioHistoryScreen
import com.ephone.app.ui.StudioListScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = AppPrefs(this)
        val db = AppDb.get(this)
        setContent {
            var mode by remember { mutableIntStateOf(prefs.themeMode) }
            EPhoneTheme(mode) {
                AppRoot(db, prefs, mode) { mode = it }
            }
        }
    }
}

private data class NavState(val route: Route, val depth: Int)

@Composable
fun AppRoot(db: AppDb, prefs: AppPrefs, themeMode: Int, onThemeChange: (Int) -> Unit) {
    val stack = remember { mutableStateListOf<Route>(Route.Home) }
    val pop: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    BackHandler(enabled = stack.size > 1) { pop() }

    Box(Modifier.fillMaxSize().background(Ios.c.bg)) {
        AnimatedContent(
            targetState = NavState(stack.last(), stack.size),
            transitionSpec = {
                if (targetState.depth >= initialState.depth) {
                    (slideInHorizontally { it } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it } + fadeOut())
                }
            },
            label = "nav",
        ) { st ->
            when (val r = st.route) {
                Route.Home -> HomeScreen { stack.add(it) }
                Route.Studio -> StudioListScreen(
                    db = db,
                    onBack = pop,
                    onEdit = { stack.add(Route.StudioEdit(it)) },
                    onHistory = { stack.add(Route.StudioHistory) },
                )
                is Route.StudioEdit -> StudioEditorScreen(r.id, db, prefs, pop)
                Route.StudioHistory -> StudioHistoryScreen(db, pop)
                Route.Settings -> SettingsScreen(db, prefs, themeMode, onThemeChange, pop)
            }
        }
    }
}
