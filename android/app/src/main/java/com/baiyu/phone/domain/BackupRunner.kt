package com.baiyu.phone.domain

import android.net.Uri
import com.baiyu.phone.data.backup.BackupExporter
import com.baiyu.phone.data.backup.BackupImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface BackupState {
    data object Idle : BackupState
    data class Working(val text: String) : BackupState
    data class Done(val title: String, val message: String? = null) : BackupState
}

/**
 * 导出和导入备份的流程。放在应用层执行，用户中途离开设置页也不会被打断（打断导入会出大问题）。
 */
class BackupRunner(
    private val exporter: BackupExporter,
    private val importer: BackupImporter
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow<BackupState>(BackupState.Idle)
    val state: StateFlow<BackupState> = _state

    fun export(target: Uri) = run("正在导出…", "导出完成", "导出失败") { exporter.export(target) }

    fun import(source: Uri) = run("正在导入…", "导入完成", "导入失败") { importer.import(source) }

    fun dismiss() {
        if (_state.value is BackupState.Done) _state.value = BackupState.Idle
    }

    private fun run(working: String, ok: String, fail: String, job: suspend () -> Unit) {
        if (_state.value is BackupState.Working) return
        _state.value = BackupState.Working(working)
        scope.launch {
            _state.value = try {
                job()
                BackupState.Done(ok)
            } catch (e: Exception) {
                BackupState.Done(fail, e.message ?: "未知原因")
            }
        }
    }
}
