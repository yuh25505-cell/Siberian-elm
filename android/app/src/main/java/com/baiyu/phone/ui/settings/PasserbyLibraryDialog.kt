package com.baiyu.phone.ui.settings

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.PasserbyStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

/** 全局路人头像库：四列圆头像墙，最后一格是添加（本地可多选，也可以填网址）；点某张可以删除。 */
@Composable
fun PasserbyLibraryDialog(onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Library(onClose)
        }
    }
}

@Composable
private fun Library(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { PasserbyStore.get(app) }
    val items by store.value.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var choosing by remember { mutableStateOf(false) }
    var typingUrl by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val saved = withContext(Dispatchers.IO) { uris.mapNotNull { app.avatars.saveFromUri(it) } }
            if (saved.isEmpty()) failed = true else store.add(saved)
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = "路人头像库（${items.size}）",
            trailing = {
                TextButton(onClick = onClose) { Text("完成", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
            }
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(12.dp)
        ) {
            // null 代表最后那个“添加”格子
            val cells: List<String?> = items + null
            cells.chunked(4).forEach { line ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    line.forEach { cell ->
                        Box(
                            Modifier
                                .weight(1f)
                                .clickable { if (cell == null) choosing = true else removing = cell }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (cell == null) {
                                Box(
                                    Modifier.size(72.dp).clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("＋", fontSize = 30.sp, color = MaterialTheme.colorScheme.primary)
                                }
                            } else {
                                Avatar(path = cell, name = "", size = 72.dp)
                            }
                        }
                    }
                    repeat(4 - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    if (choosing) {
        AppleChoiceDialog(
            title = "添加方式",
            options = listOf("local" to "本地上传（可多选）", "url" to "网络图片网址"),
            selected = setOf("local"),
            multi = false,
            emptyText = "",
            onConfirm = { picked ->
                choosing = false
                if (picked.firstOrNull() == "url") typingUrl = true else picker.launch("image/*")
            },
            onDismiss = { choosing = false }
        )
    }

    if (typingUrl) {
        AppleInputDialog(
            title = "图片网址",
            initial = "",
            confirmText = "添加",
            onConfirm = { url ->
                typingUrl = false
                scope.launch {
                    val path = withContext(Dispatchers.IO) {
                        runCatching {
                            val tmp = File.createTempFile("passerby", ".img", app.cacheDir)
                            URL(url.trim()).openStream().use { input ->
                                tmp.outputStream().use { input.copyTo(it) }
                            }
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeFile(tmp.path, bounds)
                            val saved = if (bounds.outWidth > 0) app.avatars.saveFromUri(Uri.fromFile(tmp)) else null
                            tmp.delete()
                            saved
                        }.getOrNull()
                    }
                    if (path != null) store.add(listOf(path)) else failed = true
                }
            },
            onDismiss = { typingUrl = false }
        )
    }

    removing?.let { path ->
        AppleDialog(
            title = "删除头像",
            message = "确定删除这张头像吗？",
            onDismiss = { removing = null },
            actions = listOf(
                AppleAction("取消") { removing = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.remove(path)
                    removing = null
                }
            )
        )
    }

    if (failed) {
        AppleDialog(
            title = "添加失败",
            message = "图片读取不了",
            onDismiss = { failed = false },
            actions = listOf(AppleAction("好") { failed = false })
        )
    }
}
