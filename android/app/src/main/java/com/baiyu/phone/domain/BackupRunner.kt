package com.baiyu.phone.domain

import android.content.Context
import android.net.Uri
import com.baiyu.phone.data.backup.BackupExporter
import com.baiyu.phone.data.backup.BackupImporter
import com.baiyu.phone.data.settings.CloudStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

sealed interface BackupState {
    data object Idle : BackupState
    data class Working(val text: String) : BackupState
    data class Done(val title: String, val message: String? = null) : BackupState
}

/**
 * 导出和导入备份的流程。放在应用层执行，用户中途离开设置页也不会被打断（打断导入会出大问题）。
 * 本地备份和云备份排队进行，不会同时读写。
 */
class BackupRunner(
    private val ctx: Context,
    private val exporter: BackupExporter,
    private val importer: BackupImporter
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()
    private val _state = MutableStateFlow<BackupState>(BackupState.Idle)
    val state: StateFlow<BackupState> = _state

    fun export(target: Uri) = run("正在导出…", "导出完成", "导出失败") { exporter.export(target) }

    fun import(source: Uri) = run("正在导入…", "导入完成", "导入失败") { importer.import(source) }

    fun cloudUpload() = run("正在上传…", "上传完成", "上传失败", "云端备份已去掉各种密钥，恢复后请重新填写") {
        upload()
    }

    fun cloudRestore() = run("正在恢复…", "恢复完成", "恢复失败") {
        withContext(Dispatchers.IO) {
            val cloud = CloudBackup(CloudStore.get(ctx).config.value)
            val dir = File(ctx.cacheDir, "cloud-down").also { it.deleteRecursively(); it.mkdirs() }
            try {
                val zip = File(dir, "backup.zip")
                cloud.download(zip)
                importer.import(Uri.fromFile(zip))
            } finally {
                dir.deleteRecursively()
            }
        }
    }

    /** 到时间了就悄悄上传一次，不弹窗；正在忙别的备份时跳过。 */
    suspend fun autoUpload() {
        val cfg = CloudStore.get(ctx).config.value
        if (!cfg.auto) return
        val minutes = (cfg.interval.toLongOrNull() ?: 30L).coerceAtLeast(5L)
        if (System.currentTimeMillis() - cfg.lastAt < minutes * 60_000) return
        if (!lock.tryLock()) return
        try {
            upload()
        } catch (e: Exception) {
            // 失败了等下一个间隔再试
            val store = CloudStore.get(ctx)
            store.save(store.config.value.copy(lastAt = System.currentTimeMillis()))
        } finally {
            lock.unlock()
        }
    }

    private suspend fun upload() = withContext(Dispatchers.IO) {
        val store = CloudStore.get(ctx)
        val cloud = CloudBackup(store.config.value)
        val dir = File(ctx.cacheDir, "cloud-up").also { it.deleteRecursively(); it.mkdirs() }
        try {
            val zip = File(dir, "backup.zip")
            exporter.export(Uri.fromFile(zip), stripSecrets = true)
            cloud.upload(zip)
            store.save(store.config.value.copy(lastAt = System.currentTimeMillis()))
        } finally {
            dir.deleteRecursively()
        }
    }

    fun dismiss() {
        if (_state.value is BackupState.Done) _state.value = BackupState.Idle
    }

    private fun run(working: String, ok: String, fail: String, note: String? = null, job: suspend () -> Unit) {
        if (_state.value is BackupState.Working) return
        _state.value = BackupState.Working(working)
        scope.launch {
            _state.value = try {
                lock.withLock { job() }
                BackupState.Done(ok, note)
            } catch (e: Exception) {
                BackupState.Done(fail, e.message ?: "未知原因")
            }
        }
    }
}
