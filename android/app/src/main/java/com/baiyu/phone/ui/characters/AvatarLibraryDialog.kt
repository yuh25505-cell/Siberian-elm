package com.baiyu.phone.ui.characters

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
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.domain.ChatExtras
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

/** 角色头像库：三列圆头像墙，最后一格是添加；点某张可以删除。角色聊天时能按名字自己换。 */
@Composable
fun AvatarLibraryDialog(cid: String, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Library(cid, onClose)
        }
    }
}

@Composable
private fun Library(cid: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = LookStore.get(app)
    val looks by store.value.collectAsStateWithLifecycle()
    val entries = ChatExtras.avatarLibrary(looks.picks, cid).toList()
    val scope = rememberCoroutineScope()

    var naming by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    var typingUrl by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }

    fun keep(path: String?) {
        if (path != null) store.pick(ChatExtras.avatarKey(cid, newName), path) else failed = true
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            keep(withContext(Dispatchers.IO) { app.avatars.saveFromUri(uri) })
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = "头像库",
            trailing = {
                TextButton(onClick = onClose) { Text("完成", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
            }
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp)
        ) {
            // null 代表最后那个“添加”格子
            val cells: List<Pair<String, String>?> = entries + null
            cells.chunked(3).forEach { line ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    line.forEach { cell ->
                        Column(
                            Modifier
                                .weight(1f)
                                .clickable {
                                    if (cell == null) naming = true else removing = cell.first
                                }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (cell == null) {
                                Box(
                                    Modifier.size(84.dp).clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("＋", fontSize = 32.sp, color = MaterialTheme.colorScheme.primary)
                                }
                            } else {
                                Avatar(path = cell.second, name = cell.first, size = 84.dp)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(cell?.first ?: "添加", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    if (naming) {
        AppleInputDialog(
            title = "头像名字",
            initial = "",
            confirmText = "下一步",
            onConfirm = { newName = it.trim(); naming = false; choosing = true },
            onDismiss = { naming = false }
        )
    }

    if (choosing) {
        AppleChoiceDialog(
            title = "图片来源",
            options = listOf("local" to "本地上传", "url" to "网址上传"),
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
                            val tmp = File.createTempFile("avatar", ".img", app.cacheDir)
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
                    keep(path)
                }
            },
            onDismiss = { typingUrl = false }
        )
    }

    removing?.let { name ->
        AppleDialog(
            title = "删除头像",
            message = "确定要从头像库中删除“$name”吗？",
            onDismiss = { removing = null },
            actions = listOf(
                AppleAction("取消") { removing = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.pick(ChatExtras.avatarKey(cid, name), "")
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
