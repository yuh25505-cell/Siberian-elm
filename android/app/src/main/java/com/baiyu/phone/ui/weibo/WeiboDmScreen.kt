package com.baiyu.phone.ui.weibo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.weibo.DmMsg
import com.baiyu.phone.domain.weibo.WeiboDmRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

// 生成放在页面外面跑，离开页面也不会中断
private val dmScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
private var dmBusy by mutableStateOf(false)

/** 私信：粉丝列表和聊天页。 */
@Composable
internal fun WeiboDmScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val runner = remember { WeiboDmRunner(app.weibo, ChatClient()) }
    val state by app.weibo.value.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by remember { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    var confirm by remember { mutableStateOf<WeiboConfirm?>(null) }
    var notice by remember { mutableStateOf<WeiboNotice?>(null) }
    val chat = state.dms.firstOrNull { it.id == openId }
    val back = { if (chat != null) openId = null else onBack() }
    BackHandler { back() }

    fun ai(failTitle: String = "生成失败", done: WeiboNotice? = null, block: suspend () -> Unit) {
        if (!app.apiSettings.config.value.ready) {
            notice = WeiboNotice("请先配置接口")
        } else if (!dmBusy) {
            dmBusy = true
            dmScope.launch {
                try {
                    block()
                    if (done != null) notice = done
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    notice = WeiboNotice(failTitle, "发生错误: ${e.message ?: "未知错误"}")
                } finally {
                    dmBusy = false
                }
            }
        }
    }
    fun edit(f: (List<DmMsg>) -> List<DmMsg>) =
        app.weibo.updateDms { l -> l.map { if (it.id == openId) it.copy(messages = f(it.messages)) else it } }

    val main = MaterialTheme.colorScheme.onSurface
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    @Composable
    fun action(label: String, onClick: () -> Unit) =
        Text(label, color = WeiboAccent, modifier = Modifier.clickable { onClick() }.padding(8.dp))

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarsPadding().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            action("‹") { back() }
            Text(chat?.name ?: "私信", color = main, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (chat == null) {
                if (state.dms.isNotEmpty()) action("清空") {
                    confirm = WeiboConfirm(
                        title = "确认清空",
                        message = "确定要清空所有粉丝私信吗？此操作不可恢复。",
                        okText = "清空",
                        done = "所有私信已清空。",
                    ) { app.weibo.updateDms { emptyList() } }
                }
                action(if (dmBusy) "生成中…" else "生成") {
                    if (state.dms.isEmpty()) {
                        ai(done = WeiboNotice("生成成功", "粉丝私信已生成！")) {
                            runner.generate(false, app.apiSettings.config.value)
                        }
                    } else choosing = true
                }
            } else {
                action("删除") {
                    confirm = WeiboConfirm(
                        title = "删除对话",
                        message = "确定要删除与“${chat.name}”的全部对话吗？",
                        done = "对话已删除。",
                    ) { app.weibo.updateDms { l -> l.filter { it.id != chat.id } } }
                }
            }
        }
        if (chat == null) {
            LazyColumn(Modifier.fillMaxSize().navigationBarsPadding()) {
                items(state.dms, key = { it.id }) { c ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            input = ""
                            openId = c.id
                        }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar("", c.name, 48.dp)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(c.name, color = main, fontWeight = FontWeight.SemiBold)
                            Text(
                                c.messages.lastOrNull()?.text.orEmpty(),
                                color = sub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), reverseLayout = true) {
                itemsIndexed(chat.messages.asReversed()) { i, m ->
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        contentAlignment = if (m.mine) Alignment.CenterEnd else Alignment.CenterStart,
                    ) {
                        Text(
                            m.text,
                            color = if (m.mine) Color.White else main,
                            modifier = Modifier.widthIn(max = 280.dp)
                                .background(
                                    if (m.mine) WeiboAccent else MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(18.dp),
                                )
                                .clickable {
                                    val index = chat.messages.lastIndex - i
                                    confirm = WeiboConfirm(
                                        title = "删除私信",
                                        message = "确定要删除这条私信吗？\n\n“${m.text.take(30)}...”",
                                        done = "私信已删除。",
                                    ) {
                                        if (chat.messages.size <= 1) {
                                            // 最后一条删掉后整个对话也没了，回到列表
                                            app.weibo.updateDms { l -> l.filter { it.id != chat.id } }
                                            openId = null
                                        } else {
                                            edit { l -> l.filterIndexed { n, _ -> n != index } }
                                        }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    input, { input = it },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    maxLines = 4,
                )
                action("发送") {
                    if (input.isNotBlank()) {
                        edit { it + DmMsg(true, input.trim()) }
                        input = ""
                    }
                }
                action(if (dmBusy) "回复中…" else "回复") {
                    ai("回复生成失败") { runner.reply(chat.id, app.apiSettings.config.value) }
                }
                if (chat.messages.lastOrNull()?.mine == false) action("重回") {
                    if (app.apiSettings.config.value.ready && !dmBusy) {
                        edit { it.dropLastWhile { m -> !m.mine } }
                        ai("回复生成失败") { runner.reply(chat.id, app.apiSettings.config.value) }
                    }
                }
            }
        }
    }

    if (choosing) {
        AppleDialog(
            title = "生成私信",
            actions = listOf(
                AppleAction("追加新私信") {
                    choosing = false
                    ai(done = WeiboNotice("生成成功", "新的私信已添加！")) {
                        runner.generate(true, app.apiSettings.config.value)
                    }
                },
                AppleAction("全部重新生成", AppleAction.Style.Destructive) {
                    choosing = false
                    confirm = WeiboConfirm(
                        title = "重新生成",
                        message = "已有私信记录。重新生成将覆盖现有所有私信，确定吗？",
                        okText = "重新生成",
                    ) {
                        ai(done = WeiboNotice("生成成功", "粉丝私信已生成！")) {
                            runner.generate(false, app.apiSettings.config.value)
                        }
                    }
                },
                AppleAction("取消", AppleAction.Style.Bold) { choosing = false },
            ),
            onDismiss = { choosing = false },
        )
    }
    confirm?.let { WeiboConfirmDialog(it, onNotice = { n -> notice = n }, onDismiss = { confirm = null }) }
    notice?.let { WeiboNoticeDialog(it) { notice = null } }
}
