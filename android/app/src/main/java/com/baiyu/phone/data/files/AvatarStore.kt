package com.baiyu.phone.data.files

import android.content.Context
import android.net.Uri
import com.baiyu.phone.common.newId
import java.io.File

/** 头像图片的存取：选好的图复制进应用自己的文件夹，数据库里只记路径。 */
class AvatarStore(private val ctx: Context) {

    private val dir: File get() = File(ctx.filesDir, "avatars").also { it.mkdirs() }

    fun saveFromUri(uri: Uri): String? {
        return try {
            val input = ctx.contentResolver.openInputStream(uri) ?: return null
            val target = File(dir, newId())
            input.use { src -> target.outputStream().use { out -> src.copyTo(out) } }
            target.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    fun saveBytes(bytes: ByteArray): String {
        val target = File(dir, newId())
        target.writeBytes(bytes)
        return target.absolutePath
    }

    fun delete(path: String) {
        if (path.isBlank()) return
        try {
            File(path).delete()
        } catch (_: Exception) {
        }
    }
}
