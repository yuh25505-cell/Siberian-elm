package com.baiyu.phone.ui.weibo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.baiyu.phone.domain.weibo.WeiboRoleDmRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val roleDmScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
private var roleDmBusy by mutableStateOf(false)

/** 角色的粉丝私信：大标题收件箱和对话页。 */
@Composable
internal fun WeiboRoleDm(charId: String, name: String, avatar: String, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val runner = remember { WeiboRoleDmRunner(app.db, app.weibo, ChatClient()) }
    val state by app.weibo.value.collectAsStateWithLifecycle()
    val list = state.roleDms[charId].orEmpty()
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val chat = list.firstOrNull { it.id == openId }
    val back = { if (chat != null) openId = null else onBack() }
    BackHandler { back() }

    fun generate(more: Boolean) {
        if (!app.apiSettings.config.value.ready) {
            error = "请先配置接口"
        } else if (!roleDmBusy) {
            roleDmBusy = true
            roleDmScope.launch {
                try {
                    runner.generate(charId, more, app.apiSettings.config.value)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = e.message ?: "生成失败"
                } finally {
                    roleDmBusy = false
                }
            }
        }
    }
    LaunchedEffect(charId) { if (list.isEmpty()) generate(false) }

    val main = MaterialTheme.colorScheme.onSurface
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    val card = MaterialTheme.colorScheme.surface
    @Composable
    fun action(label: String, onClick: () -> Unit) =
        Text(label, color = WeiboAccent, modifier = Modifier.clickable { onClick() }.padding(8.dp))

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding().navigationBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            action("‹") { back() }
            Spacer(Modifier.weight(1f))
            if (chat == null) {
                if (list.isNotEmpty()) action("清空") {
                    confirm = "清空全部私信？" to { app.weibo.updateRoleDms(charId) { emptyList() } }
                }
                action(if (roleDmBusy) "生成中…" else "生成") { generate(list.isNotEmpty()) }
            } else {
                action("删除") {
                    confirm = "删除这个对话？" to {
                        app.weibo.updateRoleDms(charId) { l -> l.filter { it.id != chat.id } }
                    }
                }
            }
        }
        Text(
            chat?.name ?: "${name}的私信",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        if (chat == null) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(list, key = { it.id }) { c ->
                    Row(
                        Modifier.fillMaxWidth().background(card, RoundedCornerShape(16.dp))
                            .clickable { openId = c.id }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar("", c.name, 46.dp)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(c.name, color = main, fontWeight = FontWeight.SemiBold)
                            Text(
                                c.messages.lastOrNull()?.text.orEmpty(),
                                color = sub, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
                itemsIndexed(chat.messages) { index, m ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = if (m.mine) Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        if (!m.mine) Avatar("", chat.name, 30.dp)
                        Text(
                            m.text,
                            color = if (m.mine) Color.White else main,
                            modifier = Modifier.padding(horizontal = 8.dp).widthIn(max = 260.dp)
                                .background(if (m.mine) WeiboAccent else card, RoundedCornerShape(18.dp))
                                .clickable(enabled = !m.mine) {
                                    confirm = "删除这条私信？" to {
                                        app.weibo.updateRoleDms(charId) { l ->
                                            l.mapNotNull { c ->
                                                if (c.id != chat.id) c else {
                                                    val left = c.messages.filterIndexed { n, _ -> n != index }
                                                    if (left.isEmpty()) null else c.copy(messages = left)
                                                }
                                            }
                                        }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                        if (m.mine) Avatar(avatar, name, 30.dp)
                    }
                }
            }
        }
    }

    confirm?.let { (title, ok) ->
        AppleDialog(
            title = title,
            actions = listOf(
                AppleAction("取消") { confirm = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    ok()
                    confirm = null
                },
            ),
            onDismiss = { confirm = null },
        )
    }
    error?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }),
            onDismiss = { error = null },
        )
    }
}
