package com.baiyu.phone.ui.summary

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

class SummaryViewModel(private val app: BaiyuApp, private val cid: String) : ViewModel() {

    private val runner = app.summaryRunner

    val items = runner.observe(cid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var running by mutableStateOf(false)
        private set

    fun apiReady(): Boolean = app.apiSettings.config.value.ready

    /** 立即手动总结：总结自上次以来的全部对话。没有新内容或出错时通过 onNotice 提示。 */
    fun summarizeNow(onNotice: (String, String) -> Unit) {
        if (running) return
        viewModelScope.launch {
            running = true
            try {
                val done = runner.generate(cid, app.apiSettings.config.value)
                if (!done) onNotice("无需总结", "自上次总结以来没有新的对话内容。")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onNotice("总结失败", e.message ?: "网络出错")
            } finally {
                running = false
            }
        }
    }

    fun edit(id: String, text: String) {
        viewModelScope.launch { runner.edit(id, text) }
    }

    fun remove(m: MessageEntity) {
        viewModelScope.launch { runner.remove(cid, m) }
    }
}
