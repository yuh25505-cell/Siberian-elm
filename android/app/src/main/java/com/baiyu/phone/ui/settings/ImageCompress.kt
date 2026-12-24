package com.baiyu.phone.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.baiyu.phone.data.files.compressImageFile
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.RowDivider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** 扫描软件自己文件夹里的所有图片。返回“压了几张、省了多少字节”。 */
private suspend fun compressAll(root: File, quality: Int): Pair<Int, Long> = withContext(Dispatchers.IO) {
    var count = 0
    var saved = 0L
    root.walkTopDown().filter { it.isFile }.toList().forEach { f ->
        val s = runCatching { compressImageFile(f, quality) }.getOrDefault(0L)
        if (s > 0) {
            count++
            saved += s
        }
    }
    count to saved
}

/** 设置页的“压缩图片”：选清晰度后一键压缩。 */
@Composable
fun ImageCompressSection() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var ask by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var askUpload by remember { mutableStateOf(false) }

    fun start(quality: Int) {
        ask = false
        working = true
        scope.launch {
            val (count, saved) = compressAll(context.filesDir, quality)
            working = false
            result = if (count == 0) {
                "没有可压缩的图片"
            } else {
                "已压缩 $count 张，省下 " + String.format(Locale.US, "%.1f MB", saved / 1048576.0)
            }
        }
    }

    GroupedList {
        GroupedRow("压缩图片") { ask = true }
        RowDivider()
        GroupedRow("上传时压缩") { askUpload = true }
    }

    if (askUpload) {
        val store = remember { LookStore.get(context) }
        val current = LookStore.uploadQuality(context)
        fun choose(quality: Int) {
            store.pick(LookStore.IMAGE_QUALITY, quality.toString())
            askUpload = false
        }
        AppleDialog(
            title = "上传时压缩",
            onDismiss = { askUpload = false },
            actions = listOf("不压缩" to 100, "清晰" to 90, "标准" to 70, "省空间" to 50).map { (name, q) ->
                AppleAction(if (q == current) "$name ✓" else name) { choose(q) }
            } + AppleAction("取消", AppleAction.Style.Bold) { askUpload = false }
        )
    }

    if (ask) {
        AppleDialog(
            title = "压缩后无法还原",
            onDismiss = { ask = false },
            actions = listOf(
                AppleAction("清晰") { start(90) },
                AppleAction("标准") { start(70) },
                AppleAction("省空间") { start(50) },
                AppleAction("取消", AppleAction.Style.Bold) { ask = false }
            )
        )
    }

    if (working) AppleProgressDialog("正在压缩")

    result?.let { text ->
        AppleDialog(
            title = text,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { result = null }),
            onDismiss = { result = null }
        )
    }
}
