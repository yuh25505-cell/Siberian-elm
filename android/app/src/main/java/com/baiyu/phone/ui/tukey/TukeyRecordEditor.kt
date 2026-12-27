package com.baiyu.phone.ui.tukey

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.tukey.TukeyState
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 记一笔：支出/收入切换、选分类（可自定义）、金额、账户、时间、备注。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecordEditor(ts: TukeyState, onClose: () -> Unit, onSaved: () -> Unit = {}) {
    val ctx = LocalContext.current
    val app = ctx.applicationContext as BaiyuApp
    var type by remember { mutableStateOf("expense") }
    var category by remember { mutableStateOf<String?>(null) }
    var amount by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }
    var accountId by remember { mutableStateOf(ts.accounts.firstOrNull()?.id.orEmpty()) }
    var time by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pickAccount by remember { mutableStateOf(false) }
    var addCategory by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val cats = if (type == "expense") ts.config.expense else ts.config.income
    val selected = cats.firstOrNull { it.name == category }
    val account = ts.accounts.firstOrNull { it.id == accountId }
    val timeText = remember(time) { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(time)) }

    fun pickTime() {
        val c = Calendar.getInstance().apply { timeInMillis = time }
        DatePickerDialog(
            ctx,
            { _, y, m, d ->
                TimePickerDialog(
                    ctx,
                    { _, h, mi ->
                        time = Calendar.getInstance().apply {
                            set(y, m, d, h, mi, 0)
                            set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                    },
                    c.get(Calendar.HOUR_OF_DAY),
                    c.get(Calendar.MINUTE),
                    true
                ).show()
            },
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH),
            c.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    TukeyDialog(
        title = "记一笔",
        onDismiss = onClose,
        actions = listOf(
            AppleAction("取消", onClick = onClose),
            AppleAction("保存", AppleAction.Style.Bold) {
                val amt = amount.toDoubleOrNull()
                if (selected == null) {
                    error = "请选择一个分类！"
                } else if (amt == null || amt <= 0.0) {
                    error = "请输入有效的金额！"
                } else if (account == null) {
                    error = "请先在“钱包”页面添加一个账户！"
                } else {
                    saveTukeyRecord(app, ts, type, amt, selected.name, remarks.trim(), account.id, time)
                    onClose()
                    onSaved()
                }
            }
        )
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TypePill("支出", type == "expense", Modifier.weight(1f)) {
                type = "expense"
                category = null
            }
            TypePill("收入", type == "income", Modifier.weight(1f)) {
                type = "income"
                category = null
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selected != null) TukeyImage(selected.icon, 32.dp)
            Text(
                text = selected?.name ?: "请选择分类",
                fontSize = 15.sp,
                color = if (selected == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = if (selected != null) 8.dp else 0.dp)
            )
        }
        TukeyField("金额", amount, { amount = it }, keyboard = KeyboardType.Decimal)
        FlowRow(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            cats.forEach { c ->
                val on = c.name == category
                Column(
                    modifier = Modifier.width(64.dp).clickable { category = c.name }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TukeyImage(
                        c.icon,
                        40.dp,
                        Modifier.border(2.dp, if (on) TukeyAccent else Color.Transparent, CircleShape)
                    )
                    Text(c.name, fontSize = 12.sp, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Column(
                modifier = Modifier.width(64.dp).clickable { addCategory = true }.padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "+",
                    fontSize = 24.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .width(40.dp)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(top = 4.dp)
                )
                Text("自定义", fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        PickRow("账户", account?.name ?: "") { pickAccount = true }
        Spacer(Modifier.height(8.dp))
        PickRow("时间", timeText) { pickTime() }
        Spacer(Modifier.height(8.dp))
        TukeyField("备注", remarks, { remarks = it })
    }

    if (pickAccount) {
        TukeyDialog(
            title = "选择账户",
            onDismiss = { pickAccount = false },
            actions = listOf(AppleAction("取消") { pickAccount = false })
        ) {
            ts.accounts.forEach { a ->
                Text(
                    text = a.name,
                    fontSize = 16.sp,
                    fontWeight = if (a.id == accountId) FontWeight.Bold else FontWeight.Normal,
                    color = if (a.id == accountId) TukeyAccent else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            accountId = a.id
                            pickAccount = false
                        }
                        .padding(vertical = 12.dp)
                )
            }
        }
    }

    if (addCategory) {
        AddIconFlow(
            title = "添加${if (type == "expense") "支出" else "收入"}分类",
            onDone = { name, icon ->
                app.tukey.addCategory(type, name, icon)
                addCategory = false
                error = "分类 \"$name\" 添加成功！"
            },
            onCancel = { addCategory = false }
        )
    }

    error?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }),
            onDismiss = { error = null }
        )
    }
}

@Composable
private fun TypePill(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Text(
        text = text,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        color = if (on) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (on) TukeyAccent else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
    )
}

@Composable
private fun PickRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(52.dp))
        Text(value, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text("›", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
