package com.baiyu.phone.ui.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.domain.group.GroupMeta
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.RoleTag
import com.baiyu.phone.ui.components.RoleTagData
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar
import com.baiyu.phone.ui.components.roleTags

private data class MemberItem(val id: String, val shown: String, val avatar: String, val tags: List<RoleTagData>)

private sealed interface Ask {
    data class Title(val id: String) : Ask
    data class Nick(val id: String) : Ask
    object MyName : Ask
}

private class Confirm(val title: String, val message: String, val okText: String, val onOk: () -> Unit)

/**
 * 群成员管理页：群主排最上面，接着管理员，再是普通成员。点一个人弹出操作列表，只显示你有权限做的事。
 * 左上“完成”，右上“添加”成员；也支持系统左滑返回。
 */
@Composable
fun GroupMembersScreen(id: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: GroupMembersViewModel = viewModel(key = "group-members-$id") { GroupMembersViewModel(app, id) }
    val group by vm.group.collectAsStateWithLifecycle()
    val all by vm.all.collectAsStateWithLifecycle()

    var picked by remember { mutableStateOf<MemberItem?>(null) }
    var ask by remember { mutableStateOf<Ask?>(null) }
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var adding by remember { mutableStateOf(false) }
    var choosingAdd by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }

    val g = group
    if (g == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }

    val meta = GroupMeta.decode(g.groupMeta)
    val me = g.myName.ifBlank { "我" }
    val memberIds = g.members.split(',').filter { it.isNotBlank() }
    val memberChars = memberIds.mapNotNull { mid -> all.firstOrNull { it.id == mid } }
    val items = buildList {
        add(MemberItem(GroupMeta.USER, me, "", roleTags(meta, GroupMeta.USER)))
        memberChars.forEach { add(MemberItem(it.id, meta.nick(it.id, it.name), it.avatarPath, roleTags(meta, it.id))) }
    }.sortedBy { if (meta.isOwner(it.id)) 0 else if (meta.isAdmin(it.id)) 1 else 2 }
    val iOwner = meta.isOwner(GroupMeta.USER)
    val iAdmin = meta.isAdmin(GroupMeta.USER)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        ScreenTopBar(
            title = "群成员(${items.size})",
            leading = { TextButton(onClick = onClose) { Text("完成", fontSize = 17.sp) } },
            trailing = {
                TextButton(onClick = { choosingAdd = true }) {
                    Text("添加", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(top = 12.dp)
        ) {
            GroupedList {
                items.forEachIndexed { index, m ->
                    if (index > 0) RowDivider()
                    MemberRow(m) { picked = m }
                }
            }
        }
    }

    picked?.let { p ->
        val isMe = p.id == GroupMeta.USER
        val targetOwner = meta.isOwner(p.id)
        val targetAdmin = meta.isAdmin(p.id)
        val actions = ArrayList<AppleAction>()
        if (isMe) {
            actions.add(AppleAction("修改我的群昵称") { ask = Ask.MyName; picked = null })
        } else {
            actions.add(AppleAction("修改群昵称") { ask = Ask.Nick(p.id); picked = null })
        }
        if (iOwner || iAdmin) {
            actions.add(AppleAction("设置头衔") { ask = Ask.Title(p.id); picked = null })
        }
        if (iOwner && !targetOwner) {
            actions.add(
                AppleAction(if (targetAdmin) "取消管理员" else "设为管理员") {
                    vm.admin(p.id, !targetAdmin)
                    picked = null
                }
            )
        }
        if (meta.isMuted(p.id)) {
            if (iOwner || iAdmin || isMe) {
                actions.add(AppleAction("解除禁言") { vm.unmute(p.id); picked = null })
            }
        } else if (!targetOwner && (iOwner || (iAdmin && !targetAdmin))) {
            actions.add(AppleAction("禁言") { vm.mute(p.id); picked = null })
        }
        if (iOwner && !isMe) {
            actions.add(
                AppleAction("转让群主", AppleAction.Style.Destructive) {
                    picked = null
                    confirm = Confirm(
                        "转让群主",
                        "你确定要将群主身份转让给“${p.shown}”吗？\n此操作不可撤销，你将失去群主权限。",
                        "转让"
                    ) { vm.transfer(p.id) }
                }
            )
        }
        if (!isMe && !targetOwner && (iOwner || (iAdmin && !targetAdmin))) {
            actions.add(
                AppleAction("移出群聊", AppleAction.Style.Destructive) {
                    picked = null
                    confirm = Confirm("移出成员", "确定要将“${p.shown}”移出群聊吗？", "移出") { vm.kick(p.id) }
                }
            )
        }
        actions.add(AppleAction("取消") { picked = null })
        AppleDialog(title = p.shown, onDismiss = { picked = null }, actions = actions)
    }

    ask?.let { a ->
        val (title, initial) = when (a) {
            is Ask.Title -> "设置群头衔" to meta.title(a.id)
            is Ask.Nick -> "修改群昵称" to (items.firstOrNull { it.id == a.id }?.shown ?: "")
            Ask.MyName -> "修改我的群昵称" to me
        }
        AppleInputDialog(
            title = title,
            initial = initial,
            confirmText = "保存",
            multiline = false,
            onConfirm = { text ->
                when (a) {
                    is Ask.Title -> vm.title(a.id, text)
                    is Ask.Nick -> vm.nick(a.id, text)
                    Ask.MyName -> vm.myName(text)
                }
                ask = null
            },
            onDismiss = { ask = null }
        )
    }

    confirm?.let { cf ->
        AppleDialog(
            title = cf.title,
            message = cf.message,
            onDismiss = { confirm = null },
            actions = listOf(
                AppleAction("取消") { confirm = null },
                AppleAction(cf.okText, AppleAction.Style.Destructive) {
                    cf.onOk()
                    confirm = null
                }
            )
        )
    }

    if (choosingAdd) {
        AppleDialog(
            title = "添加成员",
            actions = listOf(
                AppleAction("从角色和 NPC 里选") { choosingAdd = false; adding = true },
                AppleAction("AI 生成成员") { choosingAdd = false; asking = true },
                AppleAction("取消") { choosingAdd = false }
            ),
            onDismiss = { choosingAdd = false }
        )
    }

    if (asking) {
        GenerateMembersDialog(
            onConfirm = { n, wish -> asking = false; vm.generate(n, wish) },
            onDismiss = { asking = false }
        )
    }

    if (vm.generating) AppleProgressDialog("生成中")

    if (adding) {
        AppleChoiceDialog(
            title = "添加成员",
            options = all.filter { !it.isGroup && it.id !in memberIds }.map { it.id to it.name },
            selected = emptySet(),
            multi = true,
            emptyText = "没有可以添加的角色",
            onConfirm = { vm.add(it); adding = false },
            onDismiss = { adding = false }
        )
    }

    vm.notice?.let { msg ->
        AppleDialog(
            title = "提示",
            message = msg,
            onDismiss = { vm.notice = null },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { vm.notice = null })
        )
    }
}

@Composable
private fun MemberRow(m: MemberItem, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(m.avatar, m.shown, 40.dp)
        Column(Modifier.padding(start = 12.dp)) {
            Text(m.shown, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (m.tags.isNotEmpty()) {
                Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    m.tags.forEach { RoleTag(it) }
                }
            }
        }
    }
}
