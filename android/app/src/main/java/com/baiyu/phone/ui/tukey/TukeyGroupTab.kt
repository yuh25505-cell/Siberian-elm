package com.baiyu.phone.ui.tukey

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.tukey.TUKEY_DEFAULT_AVATAR
import com.baiyu.phone.data.tukey.TukeyMember
import com.baiyu.phone.data.tukey.TukeyRecord
import com.baiyu.phone.data.tukey.TukeyState
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 记账群聊：没群时先创建群；有群时把每一笔记账显示成右边的气泡，长按可删除，右下角“＋”记一笔。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TukeyGroupTab(ts: TukeyState) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    var manager by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var editor by remember { mutableStateOf(false) }
    var dissolve by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<TukeyRecord?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val group = ts.group

    if (group == null) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("💬", fontSize = 48.sp)
            Text(
                text = "创建群聊",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier
                    .padding(top = 16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(TukeyAccent)
                    .clickable { manager = true }
                    .padding(horizontal = 28.dp, vertical = 10.dp)
            )
        }
    } else {
        val records = remember(ts.records) { ts.records.sortedBy { it.timestamp } }
        val listState = rememberLazyListState()
        LaunchedEffect(records.size) {
            if (records.isNotEmpty()) listState.scrollToItem(records.lastIndex)
        }
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(group.name, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(
                        text = "•••",
                        fontSize = 20.sp,
                        color = TukeyAccent,
                        modifier = Modifier.clickable { menu = true }.padding(8.dp)
                    )
                }
                if (records.isEmpty()) {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("📝", fontSize = 40.sp)
                        Text("还没记账呢，点右下角开始吧~", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
                    }
                } else {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(records, key = { it.id }) { r ->
                            RecordRow(ts, r) { deleting = r }
                        }
                        item { Spacer(Modifier.height(100.dp)) }
                    }
                }
            }
            TukeyFab(Modifier.align(Alignment.BottomEnd)) {
                if (ts.accounts.isEmpty()) message = "请先在“钱包”页面添加一个账户！" else editor = true
            }
        }
    }

    if (manager) GroupManager(ts) { manager = false }
    if (editor) RecordEditor(ts) { editor = false }

    if (menu) {
        AppleDialog(
            title = "群聊选项",
            actions = listOf(
                AppleAction("管理群成员") {
                    menu = false
                    manager = true
                },
                AppleAction("解散群聊", AppleAction.Style.Destructive) {
                    menu = false
                    dissolve = true
                },
                AppleAction("取消") { menu = false }
            ),
            onDismiss = { menu = false }
        )
    }
    if (dissolve) {
        AppleDialog(
            title = "确认解散",
            message = "确定要解散记账群聊吗？\n\n注意：\n1. 之前的记账记录不会被删除，依然可以在报表中查看。\n2. 解散后您可以重新创建一个新的记账群。",
            actions = listOf(
                AppleAction("取消") { dissolve = false },
                AppleAction("解散", AppleAction.Style.Destructive) {
                    app.tukey.dissolveGroup()
                    dissolve = false
                }
            ),
            onDismiss = { dissolve = false }
        )
    }
    deleting?.let { r ->
        AppleDialog(
            title = "确认删除",
            message = "确定要删除这笔 ${if (r.type == "expense") "支出" else "收入"} (¥${plain(r.amount)}) 吗？\n删除后，关联账户的余额将自动回滚。",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    app.tukey.deleteRecord(r.id)
                    deleting = null
                }
            ),
            onDismiss = { deleting = null }
        )
    }
    message?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }),
            onDismiss = { message = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecordRow(ts: TukeyState, r: TukeyRecord, onLongPress: () -> Unit) {
    val expense = r.type == "expense"
    val icon = (ts.config.expense + ts.config.income).firstOrNull { it.name == r.category }?.icon.orEmpty()
    val tint = if (expense) TukeyExpense else TukeyIncome
    val time = remember(r.timestamp) { SimpleDateFormat("M/d HH:mm", Locale.CHINA).format(Date(r.timestamp)) }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.Top
    ) {
        Column(
            Modifier
                .widthIn(max = 270.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(tint.copy(alpha = 0.14f))
                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TukeyImage(icon, 24.dp)
                Text(
                    text = r.category,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f, fill = false).padding(start = 6.dp, end = 16.dp)
                )
                Text(
                    text = "${if (expense) "-" else "+"} ${money(r.amount)}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tint
                )
            }
            Text(r.remarks.ifBlank { "无备注" }, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            Text(
                text = "${r.accountName.ifBlank { "账户" }} · $time",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        TukeyImage(ts.settings.avatar, 36.dp, fallback = TUKEY_DEFAULT_AVATAR)
    }
}

@Composable
private fun GroupManager(ts: TukeyState, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    var chars by remember { mutableStateOf<List<CharacterEntity>>(emptyList()) }
    var name by remember { mutableStateOf(ts.group?.name.orEmpty()) }
    var picked by remember { mutableStateOf(ts.group?.members?.map { it.id }?.toSet().orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { chars = app.db.characterDao().list().filter { !it.isGroup } }

    TukeyDialog(
        title = if (ts.group != null) "管理群成员" else "创建记账群聊",
        onDismiss = onClose,
        actions = listOf(
            AppleAction("取消", onClick = onClose),
            AppleAction("保存", AppleAction.Style.Bold) {
                if (name.isBlank()) {
                    error = "群聊名称不能为空！"
                } else if (picked.isEmpty()) {
                    error = "请至少选择一位群成员！"
                } else {
                    val members = chars.filter { it.id in picked }
                        .map { TukeyMember(it.id, it.name, it.avatarPath, it.aiPersona) }
                    app.tukey.saveGroup(name.trim(), members)
                    onClose()
                }
            }
        )
    ) {
        TukeyField("群名", name, { name = it })
        chars.forEach { c ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { picked = if (c.id in picked) picked - c.id else picked + c.id }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = c.id in picked, onCheckedChange = null, modifier = Modifier.padding(end = 12.dp))
                Text(c.name, fontSize = 16.sp)
            }
        }
    }

    error?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }),
            onDismiss = { error = null }
        )
    }
}
