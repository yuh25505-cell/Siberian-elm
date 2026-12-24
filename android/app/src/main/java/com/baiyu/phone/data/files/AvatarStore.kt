package com.baiyu.phone.data.files

import android.content.Context
import android.net.Uri
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.settings.LookStore
import java.io.File

/** 头像图片的存取：选好的图复制进应用自己的文件夹，数据库里只记路径。 */
class AvatarStore(private val ctx: Context) {

    private val dir: File get() = File(ctx.filesDir, "avatars").also { it.mkdirs() }

    fun saveFromUri(uri: Uri): String? {
        return try {
            val input = ctx.contentResolver.openInputStream(uri) ?: return null
            val target = File(dir, newId())
            input.use { src -> target.outputStream().use { out -> src.copyTo(out) } }
            val quality = LookStore.uploadQuality(ctx)
            // 压缩失败就保留原图
            if (quality < 100) runCatching { compressImageFile(target, quality) }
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

    /** 导入备份时：把一个临时文件复制进来，返回新路径。 */
    fun saveFile(src: File): String {
        val target = File(dir, newId())
        src.copyTo(target, overwrite = true)
        return target.absolutePath
    }

    /** 导入备份成功后：除了给定的这些，其余图片文件全部清掉。 */
    fun keepOnly(paths: Set<String>) {
        dir.listFiles()?.forEach { if (it.absolutePath !in paths) it.delete() }
    }

    fun deleteAll(paths: Collection<String>) = paths.forEach { delete(it) }
}
