package com.baiyu.phone.ui.characters

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.data.weibo.WeiboRole
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.components.GroupedSwitchRow
import com.baiyu.phone.ui.components.MoeButton
import com.baiyu.phone.ui.components.MoeInput
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.summary.SummaryViewModel
import org.json.JSONObject

/** 微博职业和微博指令，和微博里的角色资料是同一份数据，改了马上生效。 */
@Composable
internal fun WeiboRoleFields(cid: String) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val state by app.weibo.value.collectAsStateWithLifecycle()
    val role = state.roles[cid] ?: WeiboRole()
    var job by remember(cid) { mutableStateOf<String?>(null) }
    var rule by remember(cid) { mutableStateOf<String?>(null) }
    fun now() = app.weibo.value.value.roles[cid] ?: WeiboRole()

    MoeInput("微博职业", job ?: role.profession) {
        job = it
        app.weibo.setRole(cid, now().copy(profession = it))
    }
    MoeInput("微博指令 (AI发微博时的行为准则)", rule ?: role.instruction, minLines = 2) {
        rule = it
        app.weibo.setRole(cid, now().copy(instruction = it))
    }
}

/** 视频通话的两个开关。和语音设置放在一起，会一起进备份。 */
@Composable
internal fun CallSwitches(cid: String) {
    val ctx = LocalContext.current.applicationContext
    val store = remember { KkStore.get(ctx) }
    val all by store.monitors.collectAsStateWithLifecycle()
    val cfg = all["voice"] ?: JSONObject()

    fun on(group: String) = cfg.optJSONObject(group)?.optBoolean(cid) == true
    fun write(group: String, value: Boolean) {
        val next = JSONObject((store.monitors.value["voice"] ?: JSONObject()).toString())
        val map = next.optJSONObject(group) ?: JSONObject()
        store.putMonitor("voice", next.put(group, map.put(cid, value)))
    }

    GroupedSwitchRow("我的画面使用真实摄像头", on("camera")) { write("camera", it) }
    RowDivider()
    GroupedSwitchRow("开启语音接入", on("access")) { write("access", it) }
}

/** 聊天设置里的“立即手动总结”：先选总结最新还是指定范围。 */
@Composable
internal fun ManualSummaryButton(cid: String) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: SummaryViewModel = viewModel(key = "summary-$cid") { SummaryViewModel(app, cid) }
    var choosing by remember { mutableStateOf(false) }
    var askStart by remember { mutableStateOf(false) }
    var total by remember { mutableStateOf(0) }
    var rangeStart by remember { mutableStateOf<Int?>(null) }
    var notice by remember { mutableStateOf<Pair<String, String>?>(null) }
    val onNotice: (String, String) -> Unit = { t, m -> notice = t to m }

    MoeButton("立即手动总结") {
        if (vm.apiReady()) choosing = true else notice = "还没设置接口" to "请先到设置里填好接口。"
    }

    if (choosing) {
        AppleDialog(
            title = "手动总结",
            onDismiss = { choosing = false },
            actions = listOf(
                AppleAction("总结最新内容") { choosing = false; vm.summarizeLatest(onNotice) },
                AppleAction("总结指定范围") {
                    choosing = false
                    vm.withTotal {
                        total = it
                        if (it == 0) notice = "无法总结" to "聊天记录为空，无法进行总结。" else askStart = true
                    }
                },
                AppleAction("取消", AppleAction.Style.Bold) { choosing = false }
            )
        )
    }
    if (askStart) {
        AppleInputDialog(
            title = "开始序号 (1 - $total)",
            initial = "1",
            confirmText = "下一步",
            onConfirm = {
                val n = it.trim().toIntOrNull()
                askStart = false
                if (n == null || n !in 1..total) notice = "指定范围" to "请输入有效的开始序号。" else rangeStart = n
            },
            onDismiss = { askStart = false }
        )
    }
    rangeStart?.let { start ->
        AppleInputDialog(
            title = "结束序号 ($start - $total)",
            initial = total.toString(),
            confirmText = "总结",
            onConfirm = {
                val n = it.trim().toIntOrNull()
                rangeStart = null
                if (n == null || n !in start..total) {
                    notice = "指定范围" to "请输入有效的结束序号。"
                } else {
                    vm.summarizeRange(start..n, onNotice)
                }
            },
            onDismiss = { rangeStart = null }
        )
    }
    if (vm.busyText.isNotEmpty()) AppleProgressDialog(vm.busyText)
    notice?.let { (t, m) ->
        AppleDialog(
            title = t,
            message = m,
            onDismiss = { notice = null },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null })
        )
    }
}
