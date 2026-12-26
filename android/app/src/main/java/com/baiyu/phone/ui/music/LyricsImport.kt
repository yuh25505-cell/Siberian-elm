package com.baiyu.phone.ui.music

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
import okhttp3.OkHttpClient
import okhttp3.Request

/** 给一首歌导入歌词：网络链接或本地 .lrc 文件。要一直挂在页面上，target 是歌曲编号时开始。 */
@Composable
internal fun LyricsImport(target: String?, onDone: () -> Unit) {
    val context = LocalContext.current
    val store = remember { MusicStore.get(context) }
    val scope = rememberCoroutineScope()
    var askUrl by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    fun save(text: String?) {
        val id = target ?: return
        if (text.isNullOrBlank()) {
            notice = "无法获取歌词文件"
        } else {
            store.setLyrics(id, text)
            onDone()
        }
        busy = false
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) {
            busy = false
            onDone()
        } else {
            scope.launch {
                save(withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                    }.getOrNull()
                })
            }
        }
    }

    if (target != null && !busy && !askUrl && notice == null) {
        AppleDialog(
            title = "选择歌词来源",
            actions = listOf(
                AppleAction("使用网络链接") { askUrl = true },
                AppleAction("从本地上传") {
                    busy = true
                    picker.launch("*/*")
                },
                AppleAction("取消", AppleAction.Style.Bold) { onDone() },
            ),
            onDismiss = onDone,
        )
    }
    if (askUrl) {
        AppleInputDialog(
            title = "歌词链接",
            initial = "",
            confirmText = "确定",
            onConfirm = { url ->
                askUrl = false
                busy = true
                scope.launch {
                    save(withContext(Dispatchers.IO) {
                        runCatching {
                            OkHttpClient().newCall(Request.Builder().url(url.trim()).build()).execute()
                                .use { if (it.isSuccessful) it.body!!.string() else null }
                        }.getOrNull()
                    })
                }
            },
            onDismiss = {
                askUrl = false
                onDone()
            },
        )
    }
    notice?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null; onDone() }),
            onDismiss = { notice = null; onDone() },
        )
    }
}
