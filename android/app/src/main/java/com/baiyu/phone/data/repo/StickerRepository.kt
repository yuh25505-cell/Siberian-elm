package com.baiyu.phone.data.repo

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.StickerCategoryEntity
import com.baiyu.phone.data.entity.StickerEntity
import com.baiyu.phone.data.files.AvatarStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** 批量添加的结果：成功几个、哪几行格式不对。 */
data class BulkResult(val ok: Int, val badLines: List<Int>)

/** 表情包的存取，界面只通过它读写。复制图片文件这类慢事都放在后台做。 */
class StickerRepository(
    private val ctx: Context,
    private val db: AppDatabase,
    private val files: AvatarStore
) {
    private val dao get() = db.stickerDao()
    private val catDao get() = db.stickerCategoryDao()

    fun user(): Flow<List<StickerEntity>> = dao.user()
    fun common(): Flow<List<StickerEntity>> = dao.common()
    fun exclusive(cid: String): Flow<List<StickerEntity>> = dao.exclusive(cid)
    fun categories(): Flow<List<StickerCategoryEntity>> = catDao.all()

    /** 本次回复里AI能用的表情（通用 + 该角色专属）。 */
    suspend fun forAi(cid: String): List<StickerEntity> = dao.usableByAi(cid)

    /** 从相册选图添加，没给名字就用图片文件名。返回成功个数。 */
    suspend fun addUris(
        kind: String,
        ownerCid: String,
        categoryId: String,
        uris: List<Uri>,
        names: List<String> = emptyList()
    ): Int =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val list = uris.mapIndexedNotNull { i, uri ->
                val path = files.saveFromUri(uri) ?: return@mapIndexedNotNull null
                val name = names.getOrNull(i) ?: displayName(uri)
                StickerEntity(newId(), name, path, kind, ownerCid, categoryId, now + i)
            }
            if (list.isNotEmpty()) dao.saveAll(list)
            list.size
        }

    /**
     * 批量添加，一行一个，写法和网页版一样：名称在前，链接在后，中间用冒号或空格隔开；
     * 链接可以是 http 开头的网址，也可以是 data:image 开头的图片数据。
     */
    suspend fun addFromLines(text: String, kind: String, ownerCid: String, categoryId: String): BulkResult =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val good = ArrayList<StickerEntity>()
            val bad = ArrayList<Int>()
            text.lines().forEachIndexed { index, raw ->
                val line = raw.trim()
                if (line.isEmpty()) return@forEachIndexed
                val http = line.indexOf("http")
                val data = line.indexOf("data:image")
                val split = when {
                    http > -1 -> http
                    data > -1 -> data
                    else -> -1
                }
                if (split <= 0) {
                    bad.add(index + 1)
                    return@forEachIndexed
                }
                val name = line.substring(0, split).trim().trimEnd(':', '：').trim()
                val url = line.substring(split).trim()
                val source = if (url.startsWith("http")) url else decodeData(url)
                if (name.isEmpty() || source == null) {
                    bad.add(index + 1)
                    return@forEachIndexed
                }
                good.add(StickerEntity(newId(), name, source, kind, ownerCid, categoryId, now + index))
            }
            if (good.isNotEmpty()) dao.saveAll(good)
            BulkResult(good.size, bad)
        }

    suspend fun rename(id: String, name: String) = dao.rename(id, name)

    suspend fun move(ids: List<String>, categoryId: String) = dao.moveMany(ids, categoryId)

    suspend fun delete(ids: List<String>) {
        withContext(Dispatchers.IO) {
            dao.getMany(ids).forEach { if (!it.source.startsWith("http")) files.delete(it.source) }
        }
        ids.chunked(500).forEach { dao.deleteMany(it) }
    }

    suspend fun addCategory(name: String): String {
        val id = newId()
        catDao.save(StickerCategoryEntity(id, name, System.currentTimeMillis()))
        return id
    }

    suspend fun renameCategory(id: String, name: String) = catDao.rename(id, name)

    /** 删除分类：里面的表情变成未分类，不会被删掉。 */
    suspend fun deleteCategory(id: String) {
        dao.clearCategory(id)
        catDao.delete(id)
    }

    /** 删除分类和里面的全部表情。 */
    suspend fun deleteCategoryWithStickers(id: String) {
        delete(dao.idsInCategory(id))
        catDao.delete(id)
    }

    /** 角色已经被删掉了，它的专属表情（连图片文件）一起清掉。 */
    suspend fun cleanOrphans() {
        val gone = dao.allExclusive().filter { db.characterDao().get(it.ownerCid) == null }
        if (gone.isNotEmpty()) delete(gone.map { it.id })
    }

    private fun decodeData(url: String): String? {
        val comma = url.indexOf(',')
        if (comma < 0) return null
        return try {
            files.saveBytes(Base64.decode(url.substring(comma + 1), Base64.DEFAULT))
        } catch (e: Exception) {
            null
        }
    }

    private fun displayName(uri: Uri): String {
        val raw = try {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
        return (raw ?: "表情").substringBeforeLast('.').ifBlank { "表情" }
    }
}
