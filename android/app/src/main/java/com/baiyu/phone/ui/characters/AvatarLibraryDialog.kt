package com.baiyu.phone.ui.characters

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.domain.ChatExtras
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.WebModal
import com.baiyu.phone.ui.components.WebModalAction
import com.baiyu.phone.ui.components.WebModalButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

/** 角色头像库：方形头像墙，右上角添加，每张右上角 × 删除。角色聊天时能按名字自己换。 */
@Composable
fun AvatarLibraryDialog(cid: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = LookStore.get(app)
    val looks by store.value.collectAsStateWithLifecycle()
    val entries = ChatExtras.avatarLibrary(looks.picks, cid).toList()
    val flow = remember(cid) { app.characters.observe(cid) }
    val character by flow.collectAsStateWithLifecycle(null)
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

    WebModal(
        title = "“${character?.name.orEmpty()}”的头像库",
        onDismiss = onClose,
        heightFraction = 0.7f,
        action = { WebModalAction("添加") { naming = true } },
        footer = { WebModalButton("关闭", true, Modifier.weight(1f), onClose) }
    ) {
        if (entries.isEmpty()) {
            Text(
                "这个头像库还是空的，点击右上角“添加”吧！",
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(15.dp)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(80.dp),
                contentPadding = PaddingValues(15.dp),
                horizontalArrangement = Arrangement.spacedBy(15.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp)
            ) {
                items(entries, key = { it.first }) { (name, path) ->
                    Box(Modifier.aspectRatio(1f)) {
                        AsyncImage(
                            File(path), name,
                            Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            Modifier.align(Alignment.TopEnd).size(22.dp).clip(CircleShape)
                                .background(Color(0x99000000)).clickable { removing = name },
                            contentAlignment = Alignment.Center
                        ) { Text("×", fontSize = 15.sp, lineHeight = 15.sp, color = Color.White) }
                    }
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
