package com.baiyu.phone.ui.kk

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.phone.PhoneScreen

/** kk查岗：选角色 → 房子 → 房间翻找 / 电脑 / 监控 / 衣帽间 / 手机。页面在这里切换。 */
@Composable
fun KkScreen() {
    val vm: KkViewModel = viewModel()
    val app = LocalContext.current.applicationContext as BaiyuApp
    val houses by vm.store.value.collectAsStateWithLifecycle()
    val characters by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val house = vm.who?.let { houses[it.id] }
    val banner = Modifier.fillMaxWidth().height(150.dp)

    BackHandler(enabled = vm.page != "select") {
        when {
            vm.page == "computer" && vm.window.isNotEmpty() -> vm.window = ""
            vm.page == "computer" -> vm.page = "area"
            vm.page == "area" || vm.page == "monitor" || vm.page == "wardrobe" || vm.page == "phone" -> vm.page = "house"
            else -> vm.page = "select"
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        when {
            vm.page == "house" && house != null -> Column(Modifier.fillMaxSize()) {
                KkImage(house.imagePrompt, banner)
                Box(Modifier.weight(1f)) { KkHousePage(vm, house) }
                Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
                    KkPill("📹 监控") { vm.page = "monitor" }
                    KkPill("👗 衣帽间") { vm.page = "wardrobe" }
                    KkPill("📱 手机") { vm.page = "phone" }
                }
            }
            vm.page == "monitor" && house != null -> KkMonitorPage(vm, house)
            vm.page == "wardrobe" && house != null -> KkWardrobePage(vm)
            vm.page == "phone" && house != null -> PhoneScreen(vm)
            vm.page == "area" && house != null -> Column(Modifier.fillMaxSize()) {
                KkImage(house.areas.firstOrNull { it.name == vm.areaName }?.imagePrompt.orEmpty(), banner)
                Box(Modifier.weight(1f)) { KkAreaPage(vm, house) }
            }
            vm.page == "computer" && house != null -> KkComputerPage(vm, house)
            else -> KkSelectPage(characters.filter { !it.isGroup }) { vm.pick(it) }
        }
        vm.toast?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.surface,
                fontSize = 14.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }

    vm.asking?.let { c ->
        AppleDialog(
            title = "是否生成电脑内容？",
            actions = listOf(
                AppleAction("不需要") {
                    vm.asking = null
                    vm.generate(c, includeComputer = false, again = false)
                },
                AppleAction("必须生成", AppleAction.Style.Bold) {
                    vm.asking = null
                    vm.generate(c, includeComputer = true, again = false)
                },
            ),
            onDismiss = { vm.asking = null },
        )
    }
    vm.find?.let { f -> KkFindDialog(f, onShare = { vm.share(f) }, onDismiss = { vm.find = null }) }
    if (vm.busy) AppleProgressDialog("正在努力寻找中...")
    vm.message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { vm.message = null }), onDismiss = { vm.message = null })
    }
}
