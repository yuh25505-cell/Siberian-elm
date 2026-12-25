package com.baiyu.phone.ui.summary

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import kotlinx.coroutines.delay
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

    /** 正在做的事，空就是没在忙。 */
    var busyText by mutableStateOf("")
        private set

    /** 总结最新内容：最后 N 条，N 是角色设定里的“每隔几条”。 */
    fun summarizeLatest(onNotice: (String, String) -> Unit) = work("正在总结…", "总结失败", onNotice) {
        val count = app.db.characterDao().get(cid)?.summaryCount?.takeIf { it > 0 } ?: 20
        report(runner.generate(cid, app.apiSettings.config.value, last = count), onNotice)
    }

    fun summarizeRange(range: IntRange, onNotice: (String, String) -> Unit) = work("正在总结…", "总结失败", onNotice) {
        report(runner.generate(cid, app.apiSettings.config.value, range = range), onNotice)
    }

    fun withTotal(onTotal: (Int) -> Unit) {
        viewModelScope.launch { onTotal(runner.total(cid)) }
    }

    fun condense(m: MessageEntity, onNotice: (String, String) -> Unit) = work("正在精简…", "精简失败", onNotice) {
        runner.condense(m, app.apiSettings.config.value)
        onNotice("成功", "本条总结已精简！")
    }

    /** 一条一条地精简，中间停半秒，免得接口限流；有一条失败就停下。 */
    fun condenseAll(list: List<MessageEntity>, onNotice: (String, String) -> Unit) =
        work("正在精简…", "精简失败", onNotice) {
            list.forEachIndexed { i, m ->
                busyText = "正在精简 ${i + 1}/${list.size}…"
                runner.condense(m, app.apiSettings.config.value)
                delay(500)
            }
            onNotice("成功", "所有总结都已精简完毕！")
        }

    private fun report(done: Boolean, onNotice: (String, String) -> Unit) {
        if (!done) onNotice("无需总结", "选定的范围内没有可总结的聊天记录。")
    }

    private fun work(
        label: String,
        failTitle: String,
        onNotice: (String, String) -> Unit,
        block: suspend () -> Unit
    ) {
        if (busyText.isNotEmpty()) return
        viewModelScope.launch {
            busyText = label
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onNotice(failTitle, e.message ?: "网络出错")
            } finally {
                busyText = ""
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
