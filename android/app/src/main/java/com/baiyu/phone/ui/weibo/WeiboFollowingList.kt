package com.baiyu.phone.ui.weibo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.domain.NpcCodec
import com.baiyu.phone.domain.weibo.WeiboActionRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleDialogFrame
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 关注的一个人：角色，或者某个角色 NPC 库里的人（npcId 不为空）。 */
internal data class Followed(
    val charId: String,
    val npcId: String,
    val name: String,
    val avatar: String,
    val rawName: String,
)

/** 关注列表：每个角色后面跟着它的 NPC，和网页版一样。 */
@Composable
internal fun weiboFollowing(): List<Followed> {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by app.db.characterDao().all().collectAsStateWithLifecycle(emptyList())
    val state by app.weibo.value.collectAsStateWithLifecycle()
    return all.filter { !it.isGroup }.flatMap { c ->
        val role = state.roles[c.id]
        val self = Followed(
            c.id, "", role?.nickname.orEmpty().ifBlank { c.name },
            role?.avatar.orEmpty().ifBlank { c.avatarPath }, c.name,
        )
        listOf(self) + NpcCodec.decode(c.groupMeta).map { Followed(c.id, it.id, it.name, it.avatar, c.name) }
    }
}

/** 行动放在页面外面跑，关掉列表也不会中断。 */
private val actionScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
private var actionBusy by mutableStateOf(false)

/** 居中弹窗：关注的人，可以进主页，或者让 Ta 发微博、评论。 */
@Composable
internal fun WeiboFollowingList(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val people = weiboFollowing()
    var target by remember { mutableStateOf<Followed?>(null) }
    var home by remember { mutableStateOf<Followed?>(null) }
    var notice by remember { mutableStateOf<Pair<String, String?>?>(null) }
    val main = MaterialTheme.colorScheme.onSurface
    val sub = MaterialTheme.colorScheme.onSurfaceVariant

    AppleDialogFrame(onDismiss = onClose, actions = listOf(AppleAction("关闭", AppleAction.Style.Bold, onClose))) {
        Text("关注", color = main, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        if (people.isEmpty()) {
            Text("还没有关注任何人", color = sub, modifier = Modifier.padding(16.dp))
        } else {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp).padding(top = 8.dp)) {
                items(people, key = { it.charId + "/" + it.npcId }) { p ->
                    Row(
                        Modifier.fillMaxWidth().padding(start = if (p.npcId.isEmpty()) 0.dp else 20.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(p.avatar, p.name, 34.dp)
                        Text(
                            if (p.npcId.isEmpty()) p.name else "${p.name} (NPC)",
                            color = main,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        )
                        if (p.npcId.isEmpty()) {
                            Text("主页", color = WeiboAccent, modifier = Modifier.clickable { home = p }.padding(4.dp))
                        }
                        Text(
                            "行动",
                            color = if (actionBusy) sub else WeiboAccent,
                            modifier = Modifier.clickable(enabled = !actionBusy) { target = p }.padding(4.dp),
                        )
                    }
                }
            }
        }
    }

    home?.let { p ->
        Dialog(onDismissRequest = { home = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                WeiboRoleHome(p.charId, p.rawName, p.avatar) { home = null }
            }
        }
    }
    target?.let { p ->
        WeiboActionDialog({ target = null }, fixed = p.charId to p.name) { charId, type, hint ->
            target = null
            val cfg = app.apiSettings.config.value
            if (!cfg.ready) {
                notice = "请先配置接口" to "到“API设置”里填好地址、密钥和模型。"
            } else {
                actionBusy = true
                actionScope.launch {
                    notice = try {
                        val runner = WeiboActionRunner(app.db, app.weibo, ChatClient())
                        "操作成功" to runner.run(charId, type, hint, cfg, p.npcId)
                    } catch (e: Exception) {
                        "操作失败" to (e.message ?: "未知错误")
                    } finally {
                        actionBusy = false
                    }
                }
            }
        }
    }
    notice?.let { (title, text) ->
        AppleDialog(
            title = title,
            message = text,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null }),
            onDismiss = { notice = null },
        )
    }
}
