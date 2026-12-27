package com.baiyu.phone.ui.music

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.baiyu.phone.data.music.MusicStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 添加歌曲的一串弹窗。要一直挂在页面上，open 为 true 时开始。
 * start 写 file / url / search 时跳过选择框，直接走对应那一步。
 */
@Composable
internal fun AddSongFlow(open: Boolean, onAdded: (String) -> Unit = {}, start: String = "", onClose: () -> Unit) {
    val context = LocalContext.current
    val store = remember { MusicStore.get(context) }
    val scope = rememberCoroutineScope()

    var askWord by remember { mutableStateOf(false) }
    var word by remember { mutableStateOf<String?>(null) }
    var askUrl by remember { mutableStateOf(false) }
    var url by remember { mutableStateOf<String?>(null) }
    var file by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var name by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            fileName = context.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
                .orEmpty().substringBeforeLast('.')
            file = uri
        }
    }

    fun reset() {
        url = null
        file = null
        name = null
        fileName = ""
    }

    if (open && start.isNotEmpty()) {
        LaunchedEffect(start) {
            onClose()
            when (start) {
                "file" -> picker.launch("audio/*")
                "url" -> askUrl = true
                else -> askWord = true
            }
        }
    } else if (open) {
        AppleDialog(
            title = "添加歌曲",
            actions = listOf(
                AppleAction("搜索歌曲") {
                    onClose()
                    askWord = true
                },
                AppleAction("网络链接") {
                    onClose()
                    askUrl = true
                },
                AppleAction("本地文件") {
                    onClose()
                    picker.launch("audio/*")
                },
                AppleAction("取消") { onClose() },
            ),
            onDismiss = onClose,
        )
    }
    if (askWord) {
        AppleInputDialog(
            title = "搜索歌曲",
            initial = "",
            confirmText = "搜索",
            onConfirm = {
                askWord = false
                if (it.isNotBlank()) word = it.trim()
            },
            onDismiss = { askWord = false },
        )
    }
    word?.let { SongResults(it, store) { word = null } }
    if (askUrl) {
        AppleInputDialog(
            title = "歌曲链接",
            initial = "",
            confirmText = "下一步",
            onConfirm = {
                askUrl = false
                if (it.trim().startsWith("http")) url = it.trim() else notice = "请输入有效的链接"
            },
            onDismiss = { askUrl = false },
        )
    }
    if ((url != null || file != null) && name == null) {
        AppleInputDialog(
            title = "歌名",
            initial = fileName,
            confirmText = "下一步",
            onConfirm = { name = it.trim() },
            onDismiss = { reset() },
        )
    }
    name?.let { songName ->
        AppleInputDialog(
            title = "歌手",
            initial = "未知歌手",
            confirmText = "添加",
            onConfirm = {
                val artist = it.trim()
                val link = url
                val local = file
                reset()
                if (link != null) {
                    onAdded(store.addUrl(songName, artist, link))
                } else if (local != null) {
                    scope.launch {
                        val id = withContext(Dispatchers.IO) { store.addFile(local, songName, artist) }
                        if (id == null) notice = "添加失败，单首歌曲不能超过 20MB" else onAdded(id)
                    }
                }
            },
            onDismiss = { reset() },
        )
    }
    notice?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null }),
            onDismiss = { notice = null },
        )
    }
}
