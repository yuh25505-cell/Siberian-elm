package com.baiyu.phone.ui.tukey

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.tukey.TUKEY_DEFAULT_ICON
import com.baiyu.phone.data.tukey.TukeyState
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

private data class AccountDraft(val id: String?, val category: String, val type: String)

/** 钱包：顶部净资产卡片，下面按大类分组列出账户；点账户编辑，右下角“＋”添加新账户。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TukeyWalletTab(ts: TukeyState) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    var selecting by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf<AccountDraft?>(null) }
    var customKind by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    var assets = 0.0
    var liabilities = 0.0
    ts.accounts.forEach { a ->
        val kind = ts.config.kinds.firstOrNull { it.name == a.category } ?: return@forEach
        when (kind.isAsset) {
            true -> assets += a.balance
            false -> liabilities += a.balance
            null -> {
                if (a.type == "借出") assets += a.balance
                if (a.type == "借入") liabilities += a.balance
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            TukeyTitle("钱包")
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF6FB7FF), Color(0xFF8E7BFF))))
                    .padding(20.dp)
            ) {
                Text("净资产", fontSize = 13.sp, color = Color.White.copy(alpha = 0.8f))
                Text(
                    text = "¥ ${money(assets - liabilities)}",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("总资产", fontSize = 13.sp, color = Color.White.copy(alpha = 0.8f))
                        Text("¥ ${money(assets)}", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("总负债", fontSize = 13.sp, color = Color.White.copy(alpha = 0.8f))
                        Text("¥ ${money(liabilities)}", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                }
            }

            ts.config.kinds.forEach { kind ->
                val list = ts.accounts.filter { it.category == kind.name }
                if (list.isEmpty()) return@forEach
                Surface(
                    shape = TukeyCardShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Column(Modifier.padding(vertical = 8.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text(kind.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("¥ ${money(list.sumOf { it.balance })}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                        list.forEach { a ->
                            val icon = kind.types.firstOrNull { it.name == a.type }?.iconUrl ?: TUKEY_DEFAULT_ICON
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { draft = AccountDraft(a.id, a.category, a.type) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TukeyImage(icon, 36.dp)
                                Text(a.name, fontSize = 16.sp, modifier = Modifier.weight(1f).padding(start = 12.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("¥ ${money(a.balance)}", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                    Text(a.type, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(100.dp))
        }
        TukeyFab(Modifier.align(Alignment.BottomEnd)) { selecting = true }
    }

    if (selecting) {
        TukeyDialog(
            title = "选择账户类型",
            onDismiss = { selecting = false },
            actions = listOf(AppleAction("取消") { selecting = false })
        ) {
            ts.config.kinds.forEach { kind ->
                Text(kind.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    kind.types.forEach { t ->
                        TypeChip(t.iconUrl, t.name) {
                            selecting = false
                            draft = AccountDraft(null, kind.name, t.name)
                        }
                    }
                    TypeChip("", "+ 自定义") {
                        selecting = false
                        customKind = kind.name
                    }
                }
            }
        }
    }

    customKind?.let { kind ->
        AddIconFlow(
            title = "添加${kind}类型",
            onDone = { name, icon ->
                app.tukey.addAccountType(kind, name, icon)
                customKind = null
                selecting = true
                notice = "账户类型 \"$name\" 添加成功！"
            },
            onCancel = { customKind = null }
        )
    }

    draft?.let { d -> AccountEditor(ts, d, onDone = { notice = it }) { draft = null } }

    notice?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null }),
            onDismiss = { notice = null }
        )
    }
}

@Composable
private fun TypeChip(icon: String, name: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(68.dp).clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TukeyImage(icon, 40.dp)
        Text(name, fontSize = 12.sp, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun AccountEditor(ts: TukeyState, draft: AccountDraft, onDone: (String) -> Unit, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val existing = draft.id?.let { id -> ts.accounts.firstOrNull { it.id == id } }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var balance by remember { mutableStateOf(existing?.let { plain(it.balance) }.orEmpty()) }
    var remarks by remember { mutableStateOf(existing?.remarks.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val actions = buildList {
        add(AppleAction("保存", AppleAction.Style.Bold) {
            val b = balance.toDoubleOrNull()
            if (name.isBlank()) {
                error = "账户名称不能为空！"
            } else if (b == null) {
                error = "请输入有效的账户余额！"
            } else {
                app.tukey.saveAccount(draft.id, draft.category, draft.type, name.trim(), b, remarks.trim())
                onDone(if (draft.id == null) "新账户已添加！" else "账户已更新！")
                onClose()
            }
        })
        if (existing != null) add(AppleAction("删除", AppleAction.Style.Destructive) { confirmDelete = true })
        add(AppleAction("取消", onClick = onClose))
    }

    TukeyDialog(if (existing != null) "编辑账户" else "添加新账户", onClose, actions) {
        TukeyField("分类", draft.category, {}, enabled = false)
        Spacer(Modifier.height(8.dp))
        TukeyField("类型", draft.type, {}, enabled = false)
        Spacer(Modifier.height(8.dp))
        TukeyField("名称", name, { name = it })
        Spacer(Modifier.height(8.dp))
        TukeyField("余额", balance, { balance = it }, keyboard = KeyboardType.Decimal)
        Spacer(Modifier.height(8.dp))
        TukeyField("备注", remarks, { remarks = it })
    }

    error?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }),
            onDismiss = { error = null }
        )
    }
    if (confirmDelete && existing != null) {
        AppleDialog(
            title = "删除账户",
            message = "确定要删除这个账户吗？此操作不可恢复。",
            actions = listOf(
                AppleAction("取消") { confirmDelete = false },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    app.tukey.deleteAccount(existing.id)
                    confirmDelete = false
                    onDone("账户已删除。")
                    onClose()
                }
            ),
            onDismiss = { confirmDelete = false }
        )
    }
}
