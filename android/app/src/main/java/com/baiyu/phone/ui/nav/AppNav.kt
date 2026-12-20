package com.baiyu.phone.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.baiyu.phone.ui.chat.ChatScreen
import com.baiyu.phone.ui.home.ConversationListScreen
import com.baiyu.phone.ui.settings.ApiSettingsScreen
import com.baiyu.phone.ui.settings.SettingsScreen

private object Route {
    const val HOME = "home"
    const val CHAT = "chat/{cid}"
    const val SETTINGS = "settings"
    const val API = "settings/api"
    fun chat(cid: String) = "chat/$cid"
}

/** 页面之间怎么跳，只在这里管。点通知进来时会直接跳到对应对话。 */
@Composable
fun AppNav(openChat: String?, onOpenChatHandled: () -> Unit) {
    val nav = rememberNavController()

    LaunchedEffect(openChat) {
        if (openChat != null) {
            nav.navigate(Route.chat(openChat)) { launchSingleTop = true }
            onOpenChatHandled()
        }
    }

    NavHost(navController = nav, startDestination = Route.HOME) {
        composable(Route.HOME) {
            ConversationListScreen(
                onOpenChat = { nav.navigate(Route.chat(it)) },
                onOpenSettings = { nav.navigate(Route.SETTINGS) }
            )
        }
        composable(Route.CHAT) { entry ->
            val cid = entry.arguments?.getString("cid") ?: return@composable
            ChatScreen(cid = cid, onOpenApiSettings = { nav.navigate(Route.API) })
        }
        composable(Route.SETTINGS) {
            SettingsScreen(onOpenApi = { nav.navigate(Route.API) })
        }
        composable(Route.API) {
            ApiSettingsScreen(onDone = { nav.popBackStack() })
        }
    }
}
