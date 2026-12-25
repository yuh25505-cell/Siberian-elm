package com.baiyu.phone.data.backup

import com.baiyu.phone.data.settings.ErrorLog
import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.aurora.AuroraStore
import com.baiyu.phone.data.date.DateStore
import com.baiyu.phone.data.favorite.FavoriteStore
import com.baiyu.phone.data.lovers.LoversStore
import com.baiyu.phone.data.memory.MemoryStore
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.files.AvatarStore
import com.baiyu.phone.data.forum.ForumStore
import com.baiyu.phone.data.game.LudoBankStore
import com.baiyu.phone.data.settings.ApiConfig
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
import com.baiyu.phone.data.settings.ThemeMode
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
import java.io.BufferedInputStream
import java.io.File
import java.util.zip.ZipInputStream

/**
 * 用备份文件覆盖当前全部内容。
 * 先把备份读到临时文件夹并检查，确认没问题才开始清空和写入；写入中途出错会整体撤回，原来的内容不会丢。
 */
class BackupImporter(
    private val ctx: Context,
    private val db: AppDatabase,
    private val avatars: AvatarStore,
    private val api: ApiSettingsStore,
    private val theme: ThemeSettingsStore,
    private val wallet: WalletStore,
    private val desktop: DesktopStore,
    private val fonts: FontStore,
    private val tukey: TukeyStore,
    private val weibo: WeiboStore
) {
    private class Staged(val data: JSONObject, val messages: File, val files: File)

    suspend fun import(source: Uri) = withContext(Dispatchers.IO) {
        val work = File(ctx.cacheDir, "restore")
        work.deleteRecursively()
        work.mkdirs()
        try {
            apply(stage(source, work))
        } finally {
            work.deleteRecursively()
        }
    }

    private fun stage(source: Uri, work: File): Staged {
        val filesDir = File(work, "files").also { it.mkdirs() }
        val messages = File(work, BackupFormat.MESSAGES)
        var data: String? = null
        val input = ctx.contentResolver.openInputStream(source) ?: error("打不开这个文件")
        ZipInputStream(BufferedInputStream(input)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                when {
                    entry.isDirectory -> Unit
                    name == BackupFormat.DATA -> data = String(zip.readBytes())
                    name == BackupFormat.MESSAGES -> messages.outputStream().use { zip.copyTo(it) }
                    name.startsWith(BackupFormat.FILES) -> {
                        val short = name.removePrefix(BackupFormat.FILES)
                        if (BackupFormat.FILE_NAME.matches(short)) {
                            File(filesDir, short).outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
            }
        }
        val json = try {
            JSONObject(data ?: error("x"))
        } catch (e: Exception) {
            error("这不是白榆的备份文件")
        }
        if (json.optString("app") != BackupFormat.APP) error("这不是白榆的备份文件")
        if (json.optInt("format", 1) > BackupFormat.VERSION) error("这个备份来自更新的版本，请先把应用更新到最新")
        if (!messages.exists()) messages.writeText("")
        return Staged(json, messages, filesDir)
    }

    private suspend fun apply(s: Staged) {
        val newPaths = ArrayList<String>()
        var committed = false
        val map = HashMap<String, String>()
        val file: (String) -> String = { ref ->
            if (ref.startsWith(BackupFormat.FILE_MARK)) map[ref].orEmpty() else ref
        }
        try {
            s.files.listFiles()?.forEach { f ->
                val path = avatars.saveFile(f)
                newPaths.add(path)
                map[BackupFormat.FILE_MARK + f.name] = path
            }
            val d = s.data
            val characters = list(d.optJSONArray("characters")) { BackupCodec.character(it, file) }
            val bookCats = list(d.optJSONArray("worldBookCategories")) { BackupCodec.worldBookCategory(it) }
            val books = list(d.optJSONArray("worldBooks")) { BackupCodec.worldBook(it) }
            val stickerCats = list(d.optJSONArray("stickerCategories")) { BackupCodec.stickerCategory(it) }
            val stickers = list(d.optJSONArray("stickers")) { BackupCodec.sticker(it, file) }
            val calls = list(d.optJSONArray("callRecords")) { BackupCodec.callRecord(it) }

            db.withTransaction {
                db.messageDao().clear()
                db.callRecordDao().clear()
                db.stickerDao().clear()
                db.stickerCategoryDao().clear()
                db.worldBookDao().clear()
                db.worldBookCategoryDao().clear()
                db.characterDao().clear()

                characters.forEach { db.characterDao().save(it) }
                calls.forEach { db.callRecordDao().save(it) }
                bookCats.forEach { db.worldBookCategoryDao().save(it) }
                books.forEach { db.worldBookDao().save(it) }
                stickerCats.forEach { db.stickerCategoryDao().save(it) }
                stickers.chunked(BackupFormat.MESSAGE_BATCH).forEach { db.stickerDao().saveAll(it) }
                readMessages(s.messages, file)
            }
            committed = true
        } catch (e: Exception) {
            if (!committed) avatars.deleteAll(newPaths)
            throw e
        }
        avatars.keepOnly(newPaths.toSet())
        val settings = s.data.optJSONObject("settings")
        applySettings(settings)
        CloudStore.get(ctx).restore(settings?.optJSONObject("cloud"))
        ErrorLog.set(settings?.optString("errorLog").orEmpty())
        desktop.restore(settings?.optJSONObject("desktop"), file)
        fonts.restore(settings?.optJSONObject("fonts"), file)
        tukey.restore(settings?.optJSONObject("tukey"), file)
        weibo.restore(settings?.optJSONObject("weibo"), file)
        ForumStore.get(ctx).restore(settings?.optJSONObject("forum"))
        StudioStore.get(ctx).restore(settings?.optJSONObject("studio"))
        TaobaoStore.get(ctx).restore(settings?.optJSONObject("taobao"))
        DateStore.get(ctx).restore(settings?.optJSONObject("date"))
        KkStore.get(ctx).restore(settings?.optJSONObject("kk"))
        LudoBankStore.get(ctx).restore(settings?.optJSONObject("ludoBanks"))
        LookStore.get(ctx).restore(settings?.optJSONObject("looks"), file)
        PasserbyStore.get(ctx).restore(settings?.optJSONArray("passerby"), file)
        CoupleStore.get(ctx).restore(settings?.optJSONObject("couple"), file)
        PetStore.get(ctx).restore(settings?.optJSONObject("pets"), file)
        SpaceStore.get(ctx).restore(settings?.optJSONObject("space"), file)
        FavoriteStore.get(ctx).restore(settings?.optJSONArray("favorites"))
        MemoryStore.get(ctx).restore(settings?.optJSONArray("memories"))
        LoversStore.get(ctx).restore(settings?.optJSONObject("lovers"), file)
        BackgroundStore.get(ctx).restore(settings?.optJSONObject("background"))
        RelationStore.get(ctx).restore(settings?.optJSONObject("relations"))
        ChatLookStore.get(ctx).restore(settings?.optJSONObject("chatLook"), file)
        AuroraStore.get(ctx).restore(settings?.optJSONArray("aurora"))
        CheckpointStore.get(ctx).restore(settings?.optJSONObject("checkpoints"), file)
    }

    private suspend fun readMessages(src: File, file: (String) -> String) {
        val batch = ArrayList<MessageEntity>(BackupFormat.MESSAGE_BATCH)
        src.bufferedReader().useLines { lines ->
            for (line in lines) {
                if (line.isBlank()) continue
                batch.add(BackupCodec.message(JSONObject(line), file))
                if (batch.size >= BackupFormat.MESSAGE_BATCH) {
                    db.messageDao().saveAll(batch.toList())
                    batch.clear()
                }
            }
        }
        if (batch.isNotEmpty()) db.messageDao().saveAll(batch.toList())
    }

    private fun applySettings(o: JSONObject?) {
        val a = o?.optJSONObject("api")
        api.save(
            ApiConfig(
                baseUrl = a?.optString("baseUrl").orEmpty(),
                apiKeys = a?.optString("apiKeys").orEmpty(),
                model = a?.optString("model").orEmpty(),
                temperature = a?.optDouble("temperature", ApiConfig.DEFAULT_TEMPERATURE.toDouble())
                    ?.toFloat() ?: ApiConfig.DEFAULT_TEMPERATURE,
                imageKey = a?.optString("imageKey").orEmpty()
            )
        )
        theme.set(
            runCatching { ThemeMode.valueOf(o?.optString("theme").orEmpty()) }
                .getOrDefault(ThemeMode.SYSTEM)
        )
        wallet.set(o?.optDouble("walletBalance", WalletStore.DEFAULT_YUAN) ?: WalletStore.DEFAULT_YUAN)
    }

    private fun <T> list(a: JSONArray?, f: (JSONObject) -> T): List<T> =
        if (a == null) emptyList() else (0 until a.length()).map { f(a.getJSONObject(it)) }
}
