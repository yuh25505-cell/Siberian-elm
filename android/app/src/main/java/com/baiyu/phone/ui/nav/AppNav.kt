package com.baiyu.phone.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import com.baiyu.phone.common.NEW_ID
import com.baiyu.phone.common.PendingChat
import com.baiyu.phone.data.entity.StickerKind
import com.baiyu.phone.ui.call.CallRecordDetailScreen
import com.baiyu.phone.ui.call.CallRecordsScreen
import com.baiyu.phone.ui.characters.CharacterEditScreen
import com.baiyu.phone.ui.chat.ChatScreen
import com.baiyu.phone.ui.chat.FloatingPet
import com.baiyu.phone.ui.date.DateScreen
import com.baiyu.phone.ui.desktop.AppearanceScreen
import com.baiyu.phone.ui.desktop.DesktopScreen
import com.baiyu.phone.ui.desktop.IconSettingsScreen
import com.baiyu.phone.ui.desktop.PresetScreen
import com.baiyu.phone.ui.fonts.FontScreen
import com.baiyu.phone.ui.forum.ForumScreen
import com.baiyu.phone.ui.game.GameHallScreen
import com.baiyu.phone.ui.groups.GroupCreateScreen
import com.baiyu.phone.ui.groups.GroupEditScreen
import com.baiyu.phone.ui.groups.GroupMembersScreen
import com.baiyu.phone.ui.home.CharacterListScreen
import com.baiyu.phone.ui.kk.KkScreen
import com.baiyu.phone.ui.lovers.LoversScreen
import com.baiyu.phone.ui.phone.PhoneApp
import com.baiyu.phone.ui.settings.ApiSettingsScreen
import com.baiyu.phone.ui.settings.SettingsScreen
import com.baiyu.phone.ui.stickers.CharStickerScreen
import com.baiyu.phone.ui.stickers.StickerLibraryScreen
import com.baiyu.phone.ui.studio.StudioScreen
import com.baiyu.phone.ui.summary.SummaryScreen
import com.baiyu.phone.ui.taobao.TaobaoScreen
import com.baiyu.phone.ui.tukey.TukeyScreen
import com.baiyu.phone.ui.weibo.WeiboScreen
import com.baiyu.phone.ui.worldbook.WorldBookEditScreen
import com.baiyu.phone.ui.worldbook.WorldBookListScreen

private object Route {
    const val HOME = "home"
    const val CHATS = "chats"
    const val APPEARANCE = "appearance"
    const val ICONS = "icons"
    const val PRESETS = "presets"
    const val FONTS = "fonts"
    const val TUKEY = "tukey"
    const val WEIBO = "weibo"
    const val FORUM = "forum"
    const val STUDIO = "studio"
    const val TAOBAO = "taobao"
    const val DATE = "date"
    const val KK = "kk"
    const val LOVERS = "lovers"
    const val PHONE = "phone"
    const val GAME_HALL = "game-hall"
    const val CHAT = "chat/{cid}"
    const val SETTINGS = "settings"
    const val API = "settings/api"
    const val CHARACTER = "character/{id}"
    const val GROUP_CREATE = "group-create"
    const val GROUP = "group/{id}"
    const val GROUP_MEMBERS = "group-members/{id}"
    const val SUMMARIES = "summaries/{cid}"
    const val WORLD_BOOKS = "worldbooks"
    const val WORLD_BOOK = "worldbook/{id}"
    const val STICKERS = "stickers/{kind}/{cid}"
    const val CHAR_STICKERS = "char-stickers/{cid}"
    const val CALL_RECORDS = "call-records"
    const val CALL_RECORD = "call-record/{id}"
    fun callRecord(id: String) = "call-record/$id"
    fun chat(cid: String) = "chat/$cid"
    fun character(id: String) = "character/$id"
    fun group(id: String) = "group/$id"
    fun groupMembers(id: String) = "group-members/$id"
    fun summaries(cid: String) = "summaries/$cid"
    fun worldBook(id: String) = "worldbook/$id"
    fun stickers(kind: String, cid: String = "-") = "stickers/$kind/$cid"
    fun charStickers(cid: String) = "char-stickers/$cid"
}

/** 页面之间怎么跳，只在这里管。点通知进来时会直接跳到对应角色的聊天。 */
@Composable
fun AppNav(openChat: String?, onOpenChatHandled: () -> Unit) {
    val nav = rememberNavController()

    LaunchedEffect(openChat) {
        if (openChat != null) {
            nav.navigate(Route.chat(openChat)) { launchSingleTop = true }
            onOpenChatHandled()
        }
    }

    LaunchedEffect(PendingChat.id) {
        PendingChat.id?.let {
            nav.navigate(Route.chat(it)) { launchSingleTop = true }
            PendingChat.id = null
        }
    }

    NavHost(navController = nav, startDestination = Route.HOME) {
        composable(Route.HOME) {
            DesktopScreen(
                onOpenChats = { nav.navigate(Route.CHATS) },
                onOpenWorldBooks = { nav.navigate(Route.WORLD_BOOKS) },
                onOpenApi = { nav.navigate(Route.API) },
                onOpenAppearance = { nav.navigate(Route.APPEARANCE) },
                onOpenFonts = { nav.navigate(Route.FONTS) },
                onOpenTukey = { nav.navigate(Route.TUKEY) },
                onOpenWeibo = { nav.navigate(Route.WEIBO) },
                onOpenForum = { nav.navigate(Route.FORUM) },
                onOpenStudio = { nav.navigate(Route.STUDIO) },
                onOpenTaobao = { nav.navigate(Route.TAOBAO) },
                onOpenDate = { nav.navigate(Route.DATE) },
                onOpenKk = { nav.navigate(Route.KK) },
                onOpenLovers = { nav.navigate(Route.LOVERS) },
                onOpenGameHall = { nav.navigate(Route.GAME_HALL) },
                onOpenPhone = { nav.navigate(Route.PHONE) }
            )
        }
        composable(Route.FONTS) { FontScreen() }
        composable(Route.TUKEY) { TukeyScreen() }
        composable(Route.WEIBO) { WeiboScreen() }
        composable(Route.FORUM) { ForumScreen() }
        composable(Route.STUDIO) { StudioScreen() }
        composable(Route.TAOBAO) { TaobaoScreen() }
        composable(Route.DATE) { DateScreen() }
        composable(Route.KK) { KkScreen(onOpenChat = { nav.navigate(Route.chat(it)) }) }
        composable(Route.LOVERS) { LoversScreen() }
        composable(Route.PHONE) { PhoneApp(onClose = { nav.popBackStack() }) }
        composable(Route.GAME_HALL) { GameHallScreen() }
        composable(Route.APPEARANCE) {
            AppearanceScreen(
                onOpenMore = { nav.navigate(Route.SETTINGS) },
                onOpenIcons = { nav.navigate(Route.ICONS) },
                onOpenPresets = { nav.navigate(Route.PRESETS) }
            )
        }
        composable(Route.ICONS) { IconSettingsScreen() }
        composable(Route.PRESETS) { PresetScreen() }
        composable(Route.CHATS) {
            CharacterListScreen(
                onOpenChat = { nav.navigate(Route.chat(it)) },
                onOpenSettings = { nav.navigate(Route.SETTINGS) },
                onCreateCharacter = { nav.navigate(Route.character(NEW_ID)) },
                onCreateGroup = { nav.navigate(Route.GROUP_CREATE) },
                onEditCharacter = { nav.navigate(Route.character(it)) },
                onEditGroup = { nav.navigate(Route.group(it)) }
            )
        }
        composable(Route.CHAT) { entry ->
            val cid = entry.arguments?.getString("cid") ?: return@composable
            Box(Modifier.fillMaxSize()) {
                ChatScreen(
                    cid = cid,
                    onOpenApiSettings = { nav.navigate(Route.API) },
                    onOpenCharacter = { nav.navigate(Route.character(it)) },
                    onOpenGroup = { nav.navigate(Route.group(it)) },
                    onManageStickers = { nav.navigate(Route.stickers(StickerKind.USER)) }
                )
                // 宠物只在顶栏和输入框之间活动，不挡按钮
                Box(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(top = 45.dp, bottom = 64.dp)
                ) { FloatingPet(cid) }
            }
        }
        composable(Route.CHARACTER) { entry ->
            val id = entry.arguments?.getString("id") ?: return@composable
            CharacterEditScreen(
                id = id,
                onClose = { nav.popBackStack() },
                onDeleted = { nav.popBackStack(Route.CHATS, false) },
                onOpenSummaries = { nav.navigate(Route.summaries(it)) },
                onOpenStickers = { nav.navigate(Route.charStickers(it)) }
            )
        }
        composable(Route.GROUP_CREATE) {
            GroupCreateScreen(
                onClose = { nav.popBackStack() },
                onCreated = { id ->
                    nav.navigate(Route.chat(id)) {
                        popUpTo(Route.GROUP_CREATE) { inclusive = true }
                    }
                }
            )
        }
        composable(Route.GROUP) { entry ->
            val id = entry.arguments?.getString("id") ?: return@composable
            GroupEditScreen(
                id = id,
                onClose = { nav.popBackStack() },
                onDeleted = { nav.popBackStack(Route.CHATS, false) },
                onOpenStickers = { nav.navigate(Route.charStickers(it)) },
                onOpenMembers = { nav.navigate(Route.groupMembers(it)) },
                onOpenSummaries = { nav.navigate(Route.summaries(it)) }
            )
        }
        composable(Route.GROUP_MEMBERS) { entry ->
            val id = entry.arguments?.getString("id") ?: return@composable
            GroupMembersScreen(id = id, onClose = { nav.popBackStack() })
        }
        dialog(Route.SUMMARIES, dialogProperties = DialogProperties(usePlatformDefaultWidth = false)) { entry ->
            val cid = entry.arguments?.getString("cid") ?: return@dialog
            SummaryScreen(cid = cid, onClose = { nav.popBackStack() })
        }
        composable(Route.STICKERS) { entry ->
            val kind = entry.arguments?.getString("kind") ?: return@composable
            val cid = entry.arguments?.getString("cid")?.takeIf { it != "-" }.orEmpty()
            StickerLibraryScreen(kind = kind, cid = cid)
        }
        composable(Route.CHAR_STICKERS) { entry ->
            val cid = entry.arguments?.getString("cid") ?: return@composable
            CharStickerScreen(cid = cid, onClose = { nav.popBackStack() })
        }
        composable(Route.SETTINGS) {
            SettingsScreen(
                onOpenApi = { nav.navigate(Route.API) },
                onOpenWorldBooks = { nav.navigate(Route.WORLD_BOOKS) },
                onOpenStickers = { nav.navigate(Route.stickers(it)) },
                onOpenCallRecords = { nav.navigate(Route.CALL_RECORDS) }
            )
        }
        composable(Route.CALL_RECORDS) {
            CallRecordsScreen(onOpenRecord = { nav.navigate(Route.callRecord(it)) })
        }
        composable(Route.CALL_RECORD) { entry ->
            val id = entry.arguments?.getString("id") ?: return@composable
            CallRecordDetailScreen(id = id, onClose = { nav.popBackStack() })
        }
        composable(Route.API) {
            ApiSettingsScreen(onDone = { nav.popBackStack() })
        }
        composable(Route.WORLD_BOOKS) {
            WorldBookListScreen(onOpenBook = { nav.navigate(Route.worldBook(it)) })
        }
        composable(Route.WORLD_BOOK) { entry ->
            val id = entry.arguments?.getString("id") ?: return@composable
            WorldBookEditScreen(id = id, onClose = { nav.popBackStack() })
        }
    }
}
