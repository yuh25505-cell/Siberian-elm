package com.baiyu.phone.ui.phone

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.kk.KkViewModel

/** 手机页面和外层之间传话：现在是不是在手机主屏幕，以及打开外观页。 */
class PhoneFrame(val openLook: () -> Unit) {
    var atHome by mutableStateOf(true)
}

val LocalPhoneFrame = staticCompositionLocalOf<PhoneFrame?> { null }

/** 桌面“查手机”的独立入口：先选角色，再进他的手机。主屏幕长按空白处进外观页。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhoneApp(onClose: () -> Unit) {
    val vm: KkViewModel = viewModel(key = "phone")
    val app = LocalContext.current.applicationContext as BaiyuApp
    val characters by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val all by vm.store.monitors.collectAsStateWithLifecycle()
    var look by remember { mutableStateOf(false) }
    val frame = remember { PhoneFrame { look = true } }
    val id = vm.who?.id
    val data = id?.let { all["phone_$it"] }
    // 主屏幕和应用里各用各的壁纸
    val wallpaper = rememberPhoneImage(data?.optString(if (frame.atHome) "wallpaper" else "appWallpaper").orEmpty())

    BackHandler { if (vm.who != null) vm.who = null else onClose() }

    if (look && id != null) {
        PhoneLookPage(vm, id) { look = false }
        return
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (wallpaper != null) {
            AsyncImage(wallpaper, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            // 盖一层当前主题的底色，日间和夜间文字都看得清
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.45f)))
        }
        Box(
            Modifier.fillMaxSize()
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = id != null && frame.atHome,
                    onLongClick = { look = true },
                    onClick = {},
                )
                .statusBarsPadding().navigationBarsPadding(),
        ) {
            CompositionLocalProvider(LocalPhoneFrame provides frame) {
                if (vm.who == null) PhoneSelectPage(characters.filter { !it.isGroup }) { vm.who = it }
                else PhoneScreen(vm)
            }
        }
    }
}
