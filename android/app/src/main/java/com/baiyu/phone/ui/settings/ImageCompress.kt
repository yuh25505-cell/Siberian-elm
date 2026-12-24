package com.baiyu.phone.ui.settings

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** 压一张图，返回省了多少字节。不是图片、动图、压完没变小的都原样保留。用 WebP 是为了保住透明底。 */
@Suppress("DEPRECATION")
private fun compressOne(f: File, quality: Int): Long {
    val info = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.path, info)
    val mime = info.outMimeType ?: return 0
    if (mime != "image/jpeg" && mime != "image/png" && mime != "image/webp") return 0
    if (info.outWidth.toLong() * info.outHeight > 40_000_000L) return 0

    val head = ByteArray(65536)
    val read = f.inputStream().use { it.read(head) }
    if (read <= 0) return 0
    val text = String(head, 0, read, Charsets.ISO_8859_1)
    if (mime == "image/webp" && read > 20 && text.substring(12, 16) == "VP8X" && head[20].toInt() and 2 != 0) return 0
    if (mime == "image/png" && "acTL" in text) return 0

    // 重新保存会丢掉照片自带的方向，所以先按方向转好
    val turn = if (mime == "image/jpeg") {
        when (ExifInterface(f.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
            0, 1 -> 0f
            3 -> 180f
            6 -> 90f
            8 -> 270f
            else -> return 0
        }
    } else 0f
    var bitmap = BitmapFactory.decodeFile(f.path) ?: return 0
    if (turn != 0f) {
        val m = Matrix().apply { postRotate(turn) }
        bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
    }

    val tmp = File(f.parentFile, f.name + ".tmp")
    try {
        val ok = tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.WEBP, quality, it) }
        val before = f.length()
        val after = tmp.length()
        return if (ok && after in 1 until before && tmp.renameTo(f)) before - after else 0
    } finally {
        tmp.delete()
    }
}

/** 扫描软件自己文件夹里的所有图片。返回“压了几张、省了多少字节”。 */
private suspend fun compressAll(root: File, quality: Int): Pair<Int, Long> = withContext(Dispatchers.IO) {
    var count = 0
    var saved = 0L
    root.walkTopDown().filter { it.isFile }.toList().forEach { f ->
        val s = runCatching { compressOne(f, quality) }.getOrDefault(0L)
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
