package com.baiyu.phone.ui.phone

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.kk.KkSelectPage
import com.baiyu.phone.ui.kk.KkViewModel

/** 桌面“查手机”的独立入口：先选角色，再进他的手机。不需要先生成房子。 */
@Composable
fun PhoneApp(onClose: () -> Unit) {
    val vm: KkViewModel = viewModel(key = "phone")
    val app = LocalContext.current.applicationContext as BaiyuApp
    val characters by remember { app.db.characterDao().all() }.collectAsState(emptyList())

    BackHandler { if (vm.who != null) vm.who = null else onClose() }

    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) {}.statusBarsPadding().navigationBarsPadding(),
    ) {
        if (vm.who == null) KkSelectPage(characters.filter { !it.isGroup }) { vm.who = it }
        else PhoneScreen(vm)
    }
}
