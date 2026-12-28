package com.baiyu.phone.ui.groups

import androidx.compose.material3.Surface
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.domain.group.GroupMeta
import com.baiyu.phone.domain.group.NpcMembers
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.RoleTag
import com.baiyu.phone.ui.components.RoleTagData
import com.baiyu.phone.ui.components.WebPageHeader
import com.baiyu.phone.ui.components.isDarkLook
import com.baiyu.phone.ui.components.roleTags
import java.io.File

private data class MemberItem(val id: String, val shown: String, val avatar: String, val tags: List<RoleTagData>)

/** 成员后面的一个操作：short 是行内小按钮的字，long 是点整行弹出菜单里的字。 */
private class Op(val short: String, val long: String, val danger: Boolean = false, val run: () -> Unit)

private sealed interface Ask {
    data class Title(val id: String) : Ask
    data class Nick(val id: String) : Ask
    object MyName : Ask
}

private class Confirm(val title: String, val message: String, val okText: String, val onOk: () -> Unit)

/** 群成员管理页：群主、管理员、普通成员依次排。每人后面是有权限做的操作，底部是三种添加方式。支持系统左滑返回。 */
@Composable
fun GroupMembersScreen(id: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: GroupMembersViewModel = viewModel(key = "group-members-$id") { GroupMembersViewModel(app, id) }
    val group by vm.group.collectAsStateWithLifecycle()
    val all by vm.all.collectAsStateWithLifecycle()
    val looks by LookStore.get(app).value.collectAsStateWithLifecycle()

    var picked by remember { mutableStateOf<MemberItem?>(null) }
    var ask by remember { mutableStateOf<Ask?>(null) }
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var adding by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<CharacterEntity?>(null) }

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
        add(MemberItem(GroupMeta.USER, me, looks.picks[LookStore.myAvatar(id)].orEmpty(), roleTags(meta, GroupMeta.USER)))
        memberChars.forEach {
            val face = looks.picks[memberAvatarKey(id, it.id)]?.takeIf { p -> p.isNotBlank() } ?: it.avatarPath
            add(MemberItem(it.id, meta.nick(it.id, it.name), face, roleTags(meta, it.id)))
        }
    }.sortedBy { if (meta.isOwner(it.id)) 0 else if (meta.isAdmin(it.id)) 1 else 2 }
    val iOwner = meta.isOwner(GroupMeta.USER)
    val iAdmin = meta.isAdmin(GroupMeta.USER)

    fun opsFor(p: MemberItem): List<Op> {
        val isMe = p.id == GroupMeta.USER
        val targetOwner = meta.isOwner(p.id)
        val targetAdmin = meta.isAdmin(p.id)
        val ops = ArrayList<Op>()
        if (isMe) {
            ops.add(Op("改名", "修改我的群昵称") { ask = Ask.MyName })
        } else {
            ops.add(Op("改名", "修改群昵称") { ask = Ask.Nick(p.id) })
        }
        if (iOwner || iAdmin) ops.add(Op("头衔", "设置头衔") { ask = Ask.Title(p.id) })
        if (iOwner && !targetOwner) {
            ops.add(
                Op(if (targetAdmin) "取消管理" else "设为管理", if (targetAdmin) "取消管理员" else "设为管理员") {
                    vm.admin(p.id, !targetAdmin)
                }
            )
        }
        if (iOwner && !isMe) {
            ops.add(
                Op("转让", "转让群主", true) {
                    confirm = Confirm(
                        "转让群主",
                        "你确定要将群主身份转让给“${p.shown}”吗？\n此操作不可撤销，你将失去群主权限。",
                        "转让"
                    ) { vm.transfer(p.id) }
                }
            )
        }
        if (meta.isMuted(p.id)) {
            if (iOwner || iAdmin || isMe) ops.add(Op(if (isMe) "解除禁言" else "解禁", "解除禁言") { vm.unmute(p.id) })
        } else if (!targetOwner && (iOwner || (iAdmin && !targetAdmin))) {
            ops.add(Op("禁言", "禁言") { vm.mute(p.id) })
        }
        if (!isMe && !targetOwner && (iOwner || (iAdmin && !targetAdmin))) {
            ops.add(
                Op("踢出", "移出群聊", true) {
                    confirm = Confirm("移出成员", "确定要将“${p.shown}”移出群聊吗？", "移出") {
                        vm.kick(p.id)
                        // 移出后把群里单独换的头像也清掉
                        val key = memberAvatarKey(id, p.id)
                        if (looks.picks[key].orEmpty().isNotBlank()) LookStore.get(app).pick(key, "")
                    }
                }
            )
        }
        return ops
    }

    val dark = isDarkLook()
    val line = MaterialTheme.colorScheme.outlineVariant

    Column(Modifier.fillMaxSize().background(if (dark) Color.Black else Color.White)) {
        WebPageHeader("群成员管理", onClose) { Spacer(Modifier.width(30.dp)) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            items.forEach { m ->
                MemberRow(m, opsFor(m)) { picked = m }
                HorizontalDivider(color = line)
            }
        }
        HorizontalDivider(color = line)
        Column(
            Modifier.fillMaxWidth()
                .background(if (dark) Color(0xFF1C1C1E) else Color(0xFFF7F7F7))
                .navigationBarsPadding()
                .padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val accent = MaterialTheme.colorScheme.primary
            BigButton("从好友列表添加", accent) { adding = true }
            BigButton("创建群内新成员", Color(0xFF4CD964)) { naming = true }
            BigButton("✨ AI 生成成员", accent) { asking = true }
        }
    }

    picked?.let { p ->
        val target = memberChars.firstOrNull { it.id == p.id }
        val edit = if (target == null) emptyList() else listOf(
            AppleAction("编辑资料") {
                picked = null
                editing = target
            }
        )
        val actions = edit + opsFor(p).map { op ->
            AppleAction(op.long, if (op.danger) AppleAction.Style.Destructive else AppleAction.Style.Normal) {
                picked = null
                op.run()
            }
        } + AppleAction("取消") { picked = null }
        AppleDialog(title = p.shown, onDismiss = { picked = null }, actions = actions)
    }

    editing?.let { member ->
        MemberEditDialog(
            groupId = id,
            meta = meta,
            member = member,
            isNpc = NpcMembers.isMember(member),
            takenNames = memberChars.filter { it.id != member.id }.map { it.name }.toSet()
        ) { editing = null }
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

    if (naming) {
        AppleInputDialog(
            title = "创建新成员",
            initial = "",
            confirmText = "下一步",
            onConfirm = { text ->
                naming = false
                if (text.isNotBlank()) newName = text.trim()
            },
            onDismiss = { naming = false }
        )
    }

    newName?.let { name ->
        AppleInputDialog(
            title = "请输入“$name”的人设",
            initial = "",
            confirmText = "创建",
            multiline = true,
            onConfirm = { persona -> newName = null; vm.create(name, persona.trim()) },
            onDismiss = { newName = null }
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
        var picked by remember { mutableStateOf(setOf<String>()) }
        var nobody by remember { mutableStateOf(false) }
        Dialog(onDismissRequest = { adding = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) {
                ContactPickerPage(
                    people = all.filter { !it.isGroup && it.id !in memberIds },
                    picked = picked,
                    emptyText = "没有更多可以邀请的联系人了。",
                    onToggle = { picked = if (it in picked) picked - it else picked + it },
                    onCancel = { adding = false },
                    onDone = { if (picked.isEmpty()) nobody = true else { vm.add(picked); adding = false } }
                )
            }
        }
        if (nobody) {
            AppleDialog(
                title = "提示",
                message = "请至少选择一个要添加的联系人。",
                onDismiss = { nobody = false },
                actions = listOf(AppleAction("好", AppleAction.Style.Bold) { nobody = false })
            )
        }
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
private fun BigButton(text: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().background(color, RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(15.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemberRow(m: MemberItem, ops: List<Op>, onClick: () -> Unit) {
    val dark = isDarkLook()
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (m.avatar.isNotBlank()) {
            AsyncImage(
                File(m.avatar), null, Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)),
                contentScale = ContentScale.Crop
            )
        } else {
            Avatar(m.avatar, m.shown, 40.dp)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(m.shown, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (m.tags.isNotEmpty()) {
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    m.tags.forEach { RoleTag(it) }
                }
            }
        }
        // 行内按钮放不下时自动换行；改别人的昵称网页版没有小按钮，仍在点整行的菜单里
        FlowRow(
            Modifier.widthIn(max = 190.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ops.filter { m.id == GroupMeta.USER || it.short != "改名" }.forEach { op ->
                val shape = RoundedCornerShape(5.dp)
                val red = Color(0xFFFF4D4F)
                Text(
                    op.short,
                    fontSize = 12.sp,
                    color = if (op.short == "踢出") red else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .background(if (dark) Color(0xFF3E3E42) else Color(0xFFF8F9FA), shape)
                        .border(
                            1.dp,
                            if (op.short == "踢出") red else MaterialTheme.colorScheme.outlineVariant,
                            shape
                        )
                        .clickable(onClick = op.run)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}
