package com.baiyu.phone.ui.tukey

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.tukey.TukeyRecord
import com.baiyu.phone.data.tukey.TukeyState
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 报表：账户、月份、类型三个筛选；每日明细可删记录，月度统计有总收支、支出分类饼图、每日支出折线图。 */
@Composable
internal fun TukeyReportsTab(ts: TukeyState) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val monthFmt = remember { SimpleDateFormat("yyyy-MM", Locale.CHINA) }
    val dayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.CHINA) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.CHINA) }

    val months = remember(ts.records) {
        ts.records.sortedByDescending { it.timestamp }
            .map { monthFmt.format(Date(it.timestamp)) }
            .distinct()
            .ifEmpty { listOf(monthFmt.format(Date())) }
    }
    var accountSel by remember { mutableStateOf<String?>(null) }
    var monthSel by remember { mutableStateOf<String?>(null) }
    var monthly by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<TukeyRecord?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val account = ts.accounts.firstOrNull { it.id == accountSel }
    val month = monthSel?.takeIf { it in months } ?: months.first()
    val list = remember(ts.records, account) {
        ts.records.filter { account == null || it.accountId == account.id }
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item { TukeyTitle("报表") }
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterPill(account?.name ?: "所有账户", Modifier.weight(1f)) { picker = "account" }
                FilterPill(month, Modifier.weight(1f)) { picker = "month" }
                FilterPill(if (monthly) "月度统计" else "每日明细", Modifier.weight(1f)) { picker = "type" }
            }
        }

        if (!monthly) {
            if (list.isEmpty()) {
                item { Empty("没有找到任何记账记录。") }
            } else {
                val days = list.sortedByDescending { it.timestamp }.groupBy { dayFmt.format(Date(it.timestamp)) }
                days.forEach { (day, recs) ->
                    item(key = "day-$day") {
                        val expense = recs.filter { it.type == "expense" }.sumOf { it.amount }
                        val income = recs.filter { it.type == "income" }.sumOf { it.amount }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(day, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text("支出: ${money(expense)}", fontSize = 12.sp, color = TukeyExpense)
                            Text(
                                "收入: ${money(income)}",
                                fontSize = 12.sp,
                                color = TukeyIncome,
                                modifier = Modifier.padding(start = 10.dp)
                            )
                        }
                    }
                    items(recs, key = { it.id }) { r ->
                        DailyRecord(ts, r, timeFmt.format(Date(r.timestamp))) { deleting = r }
                    }
                }
            }
        } else {
            item { MonthlySummary(list, month) }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    when (picker) {
        "account" -> AppleChoiceDialog(
            title = "账户",
            options = listOf("all" to "所有账户") + ts.accounts.map { it.id to it.name },
            selected = setOf(account?.id ?: "all"),
            multi = false,
            emptyText = "还没有账户",
            onConfirm = {
                accountSel = it.firstOrNull()?.takeIf { id -> id != "all" }
                picker = null
            },
            onDismiss = { picker = null }
        )
        "month" -> AppleChoiceDialog(
            title = "月份",
            options = months.map { it to it },
            selected = setOf(month),
            multi = false,
            emptyText = "还没有记录",
            onConfirm = {
                monthSel = it.firstOrNull()
                picker = null
            },
            onDismiss = { picker = null }
        )
        "type" -> AppleChoiceDialog(
            title = "报表类型",
            options = listOf("daily" to "每日明细", "monthly" to "月度统计"),
            selected = setOf(if (monthly) "monthly" else "daily"),
            multi = false,
            emptyText = "",
            onConfirm = {
                monthly = it.firstOrNull() == "monthly"
                picker = null
            },
            onDismiss = { picker = null }
        )
    }

    deleting?.let { r ->
        AppleDialog(
            title = "确认删除",
            message = "确定要删除这笔 ${if (r.type == "expense") "支出" else "收入"} (¥${plain(r.amount)}) 吗？\n删除后，关联账户的余额将自动回滚。",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    deleteTukeyRecord(app, ts, r)
                    deleting = null
                    message = "记录已删除，余额已回滚。"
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

@Composable
private fun FilterPill(text: String, modifier: Modifier, onClick: () -> Unit) {
    Text(
        text = "$text ▾",
        fontSize = 13.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
    )
}

@Composable
private fun Empty(text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 60.dp)
    )
}

@Composable
private fun DailyRecord(ts: TukeyState, r: TukeyRecord, time: String, onDelete: () -> Unit) {
    val expense = r.type == "expense"
    val tint = if (expense) TukeyExpense else TukeyIncome
    val icon = (ts.config.expense + ts.config.income).firstOrNull { it.name == r.category }?.icon.orEmpty()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(tint.copy(alpha = 0.12f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TukeyImage(icon, 32.dp)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(r.category, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (r.remarks.isNotBlank()) Text(r.remarks, fontSize = 13.sp)
            Text(
                text = "${r.accountName.ifBlank { "账户" }} · $time",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text("${if (expense) "-" else "+"}${money(r.amount)}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = tint)
        Text("🗑", fontSize = 16.sp, modifier = Modifier.clickable(onClick = onDelete).padding(start = 12.dp, top = 4.dp, bottom = 4.dp))
    }
}

/** 月度统计：总支出/总收入/结余、支出分类占比、这个月每天的支出。 */
@Composable
private fun MonthlySummary(list: List<TukeyRecord>, month: String) {
    val (start, end, daysInMonth) = remember(month) {
        val parts = month.split("-")
        val cal = Calendar.getInstance().apply {
            clear()
            set(parts[0].toInt(), parts[1].toInt() - 1, 1)
        }
        val s = cal.timeInMillis
        val d = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.add(Calendar.MONTH, 1)
        Triple(s, cal.timeInMillis, d)
    }
    val inMonth = remember(list, start, end) { list.filter { it.timestamp in start until end } }
    val income = inMonth.filter { it.type == "income" }.sumOf { it.amount }
    val expenses = inMonth.filter { it.type == "expense" }
    val expense = expenses.sumOf { it.amount }
    val byCategory = remember(expenses) {
        expenses.groupBy { it.category }.map { it.key to it.value.sumOf { r -> r.amount } }
    }
    val byDay = remember(expenses, daysInMonth) {
        val arr = DoubleArray(daysInMonth)
        expenses.forEach { r ->
            val day = Calendar.getInstance().apply { timeInMillis = r.timestamp }.get(Calendar.DAY_OF_MONTH)
            if (day in 1..daysInMonth) arr[day - 1] += r.amount
        }
        arr.toList()
    }

    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp)
        ) {
            SummaryItem("总支出", "¥ ${money(expense)}", TukeyExpense, Modifier.weight(1f))
            SummaryItem("总收入", "¥ ${money(income)}", TukeyIncome, Modifier.weight(1f))
            SummaryItem("结余", "¥ ${money(income - expense)}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
        }
        ChartCard("支出分类占比") { TukeyPieChart(byCategory) }
        ChartCard("月度支出趋势") { TukeyLineChart(byDay) }
    }
}

@Composable
private fun SummaryItem(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = color, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun ChartCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 12.dp))
        content()
    }
}
