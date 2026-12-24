package com.baiyu.phone.data.files

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.File

/** 压一张图，返回省了多少字节。不是图片、动图、压完没变小的都原样保留。用 WebP 是为了保住透明底。 */
@Suppress("DEPRECATION")
fun compressImageFile(f: File, quality: Int): Long {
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
