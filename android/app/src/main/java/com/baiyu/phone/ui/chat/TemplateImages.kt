package com.baiyu.phone.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar
import com.baiyu.phone.ui.components.StickerImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 模板里用的图片素材：添加、删除、插进模板。名字对图片，存在 LookStore 里，跟着备份走。 */
@Composable
internal fun TemplateImages(onInsert: (String) -> Unit, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { LookStore.get(app) }
    val looks by store.value.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<String?>(null) }

    val images = looks.picks
        .filter { it.key.startsWith(LookStore.TEMPLATE_IMAGE) && it.value.isNotBlank() }
        .mapKeys { it.key.removePrefix(LookStore.TEMPLATE_IMAGE) }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch { pending = withContext(Dispatchers.IO) { app.avatars.saveFromUri(uri) } }
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                ScreenTopBar(
                    title = "图片素材",
                    leading = { TextButton(onClick = onClose) { Text("完成", fontSize = 17.sp) } },
                    trailing = {
                        TextButton(onClick = { gallery.launch("image/*") }) { Text("添加", fontSize = 17.sp) }
                    }
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                    if (images.isNotEmpty()) {
                        GroupedList {
                            images.entries.sortedBy { it.key }.forEachIndexed { index, item ->
                                if (index > 0) RowDivider()
                                Row(
                                    Modifier.fillMaxWidth().clickable { picked = item.key }.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    StickerImage(item.value, 44.dp)
                                    Text(item.key, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pending?.let { path ->
        AppleInputDialog(
            title = "图片名字",
            initial = "",
            confirmText = "保存",
            multiline = false,
            onConfirm = { input ->
                // 名字要写进模板的引号里，引号和尖括号（含中文的）会把模板写坏，去掉
                val name = input.filterNot { it in "\"'<>“”‘’＂＜＞\n" }.trim().take(40)
                if (name.isNotEmpty()) {
                    store.pick(LookStore.TEMPLATE_IMAGE + name, path)
                    pending = null
                }
            },
            onDismiss = {
                store.dropImage(path)
                pending = null
            }
        )
    }

    picked?.let { name ->
        AppleDialog(
            title = name,
            onDismiss = { picked = null },
            actions = listOf(
                AppleAction("插入模板", AppleAction.Style.Bold) {
                    picked = null
                    onInsert(name)
                },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.pick(LookStore.TEMPLATE_IMAGE + name, "")
                    picked = null
                },
                AppleAction("取消") { picked = null }
            )
        )
    }
}
