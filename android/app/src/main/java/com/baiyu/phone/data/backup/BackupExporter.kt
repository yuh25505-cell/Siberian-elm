package com.baiyu.phone.data.backup

import com.baiyu.phone.data.settings.ErrorLog
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.aurora.AuroraStore
import com.baiyu.phone.data.date.DateStore
import com.baiyu.phone.data.favorite.FavoriteStore
import com.baiyu.phone.data.lovers.LoversStore
import com.baiyu.phone.data.memory.MemoryStore
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.data.forum.ForumStore
import com.baiyu.phone.data.game.LudoBankStore
import com.baiyu.phone.data.settings.ApiSettingsStore
import com.baiyu.phone.data.settings.BackgroundStore
import com.baiyu.phone.data.settings.ChatLookStore
import com.baiyu.phone.data.settings.CheckpointStore
import com.baiyu.phone.data.settings.CloudStore
import com.baiyu.phone.data.settings.CoupleStore
import com.baiyu.phone.data.settings.DesktopStore
import com.baiyu.phone.data.settings.FontStore
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.settings.PasserbyStore
import com.baiyu.phone.data.settings.PetStore
import com.baiyu.phone.data.settings.RelationStore
import com.baiyu.phone.data.settings.ThemeSettingsStore
import com.baiyu.phone.data.settings.WalletStore
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.data.studio.StudioStore
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.data.tukey.TukeyStore
import com.baiyu.phone.data.weibo.WeiboStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 把当前全部内容写成一个备份文件。 */
class BackupExporter(
    private val ctx: Context,
    private val db: AppDatabase,
    private val api: ApiSettingsStore,
    private val theme: ThemeSettingsStore,
    private val wallet: WalletStore,
    private val desktop: DesktopStore,
    private val fonts: FontStore,
    private val tukey: TukeyStore,
    private val weibo: WeiboStore
) {
    /** stripSecrets：云备份用，去掉各种密钥（GitHub 不让上传带密钥的文件）。 */
    suspend fun export(target: Uri, stripSecrets: Boolean = false) = withContext(Dispatchers.IO) {
        try {
            val out = ctx.contentResolver.openOutputStream(target, "w")
                ?: error("没法写入你选的位置")
            ZipOutputStream(BufferedOutputStream(out)).use { zip ->
                val refs = FileRefs()
                val data = buildData(refs)
                if (stripSecrets) strip(data.getJSONObject("settings"))
                put(zip, BackupFormat.DATA, data.toString().toByteArray())
                zip.putNextEntry(ZipEntry(BackupFormat.MESSAGES))
                writeMessages(zip, refs)
                zip.closeEntry()
                refs.all.forEach { (path, name) ->
                    val f = File(path)
                    if (!f.isFile) return@forEach
                    zip.putNextEntry(ZipEntry(BackupFormat.FILES + name))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(ctx.contentResolver, target) }
            throw e
        }
    }

    private fun strip(settings: JSONObject) {
        settings.optJSONObject("api")?.put("apiKeys", "")?.put("imageKey", "")
        settings.optJSONObject("cloud")?.put("token", "")
        settings.remove("errorLog")
        // 云备份不带接口预设（里面有密钥）
        settings.optJSONObject("looks")?.optJSONObject("picks")?.remove(LookStore.API_PRESETS)
        settings.optJSONObject("looks")?.optJSONObject("picks")?.let { picks ->
            val raw = picks.optString(LookStore.NAI)
            if (raw.isNotEmpty()) picks.put(LookStore.NAI, JSONObject(raw).put("key", "").toString())
        }
        // 查岗的数据是直接引用的，先复制一份再改，免得把正在用的密钥清掉
        settings.optJSONObject("kk")?.let { kk ->
            val copy = JSONObject(kk.toString())
            copy.optJSONObject("monitors")?.optJSONObject("voice")?.put("apiKey", "")
            settings.put("kk", copy)
        }
    }

    private fun put(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }

    private suspend fun buildData(refs: FileRefs): JSONObject {
        val cfg = api.config.value
        val settings = JSONObject()
            .put(
                "api",
                JSONObject().put("baseUrl", cfg.baseUrl).put("apiKeys", cfg.apiKeys)
                    .put("model", cfg.model).put("temperature", cfg.temperature.toDouble())
                    .put("imageKey", cfg.imageKey)
            )
            .put("theme", theme.mode.value.name)
            .put("errorLog", ErrorLog.read())
            .put("cloud", CloudStore.get(ctx).export())
            .put("walletBalance", wallet.balance.value)
            .put("desktop", desktop.export(refs))
            .put("fonts", fonts.export(refs))
            .put("tukey", tukey.export(refs))
            .put("weibo", weibo.export(refs))
            .put("forum", ForumStore.get(ctx).export())
            .put("studio", StudioStore.get(ctx).export())
            .put("taobao", TaobaoStore.get(ctx).export())
            .put("date", DateStore.get(ctx).export())
            .put("kk", KkStore.get(ctx).export())
            .put("ludoBanks", LudoBankStore.get(ctx).export())
            .put("looks", LookStore.get(ctx).export(refs, db.characterDao().listAll().map { it.id }.toSet()))
            .put("passerby", PasserbyStore.get(ctx).export(refs))
            .put("couple", CoupleStore.get(ctx).export(refs, db.characterDao().listAll().map { it.id }.toSet()))
            .put("pets", PetStore.get(ctx).export(refs, db.characterDao().listAll().map { it.id }.toSet()))
            .put("space", SpaceStore.get(ctx).export(refs))
            .put("favorites", FavoriteStore.get(ctx).export())
            .put("memories", MemoryStore.get(ctx).export())
            .put("lovers", LoversStore.get(ctx).export(db.characterDao().listAll().map { it.id }.toSet(), refs))
            .put("background", BackgroundStore.get(ctx).export())
            .put("relations", RelationStore.get(ctx).export(db.characterDao().listAll().map { it.id }.toSet()))
            .put("chatLook", ChatLookStore.get(ctx).export(refs, db.characterDao().listAll().map { it.id }.toSet()))
            .put("aurora", AuroraStore.get(ctx).export())
            .put("checkpoints", CheckpointStore.get(ctx).export(refs, db.characterDao().listAll().map { it.id }.toSet()))
        return JSONObject()
            .put("app", BackupFormat.APP)
            .put("format", BackupFormat.VERSION)
            .put("createdAt", System.currentTimeMillis())
            .put("settings", settings)
            .put("characters", array(db.characterDao().listAll()) { BackupCodec.character(it, refs) })
            .put("worldBookCategories", array(db.worldBookCategoryDao().list()) { BackupCodec.worldBookCategory(it) })
            .put("worldBooks", array(db.worldBookDao().list()) { BackupCodec.worldBook(it) })
            .put("stickerCategories", array(db.stickerCategoryDao().list()) { BackupCodec.stickerCategory(it) })
            .put("stickers", array(db.stickerDao().list()) { BackupCodec.sticker(it, refs) })
            .put("callRecords", array(db.callRecordDao().list()) { BackupCodec.callRecord(it) })
    }

    private fun <T> array(list: List<T>, f: (T) -> JSONObject) =
        JSONArray().also { a -> list.forEach { a.put(f(it)) } }

    private suspend fun writeMessages(zip: ZipOutputStream, refs: FileRefs) {
        val dao = db.messageDao()
        var offset = 0
        while (true) {
            val rows = dao.page(BackupFormat.MESSAGE_BATCH, offset)
            if (rows.isEmpty()) break
            rows.forEach { zip.write((BackupCodec.message(it, refs).toString() + "\n").toByteArray()) }
            offset += rows.size
        }
    }
}
