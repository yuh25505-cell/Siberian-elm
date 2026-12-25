package com.baiyu.phone.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.settings.BackgroundStore
import com.baiyu.phone.data.settings.RelationStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar

private val INTERVALS = listOf(60 to "1分钟", 300 to "5分钟", 900 to "15分钟", 1800 to "30分钟", 3600 to "1小时")
private val LEVELS = listOf("" to "关闭", "low" to "低频", "medium" to "中频", "high" to "高频")

private fun minutesText(seconds: Int) =
    if (seconds % 60 == 0) "${seconds / 60}" else "%.1f".format(seconds / 60.0)

private fun hoursText(hours: Double) =
    if (hours % 1.0 == 0.0) "${hours.toInt()}" else "$hours"

/** 后台活动：总开关、检测间隔、每个角色的频率（可以一个个设，也可以批量设）。 */
@Composable
internal fun BackgroundPage() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { BackgroundStore.get(app) }
    val config by store.config.collectAsStateWithLifecycle()
    var chats by remember { mutableStateOf<List<CharacterEntity>>(emptyList()) }
    var picking by remember { mutableStateOf<CharacterEntity?>(null) }
    var typing by remember { mutableStateOf(false) }
    var typingCooldown by remember { mutableStateOf(false) }
    // null 表示没在批量设置；否则是勾上的角色
    var selected by remember { mutableStateOf<Set<String>?>(null) }
    var batching by remember { mutableStateOf(false) }
    var nothing by remember { mutableStateOf(false) }
    val relationStore = remember { RelationStore.get(app) }
    val relations by relationStore.value.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { chats = app.db.characterDao().list().filter { !it.isGroup } }
    BackHandler(enabled = selected != null) { selected = null }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        ScreenTopBar(title = "后台活动")
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            GroupedList {
                GroupedRow("开启后台活动", config.enabled) {
                    selected = null
                    store.save(config.copy(enabled = !config.enabled))
                }
            }
            if (config.enabled) {
                GroupedList {
                    INTERVALS.forEachIndexed { i, (seconds, label) ->
                        if (i > 0) RowDivider()
                        GroupedRow(label, config.seconds == seconds) { store.save(config.copy(seconds = seconds)) }
                    }
                    RowDivider()
                    val custom = INTERVALS.none { it.first == config.seconds }
                    val label = if (custom) "自定义 · ${minutesText(config.seconds)}分钟" else "自定义"
                    GroupedRow(label, custom) { typing = true }
                }
                GroupedList {
                    GroupedRow(text = "拉黑冷静期 · ${hoursText(relations.cooldownHours)}小时", onClick = { typingCooldown = true })
                }
                if (chats.isNotEmpty()) {
                    val marks = selected
                    GroupedList {
                        if (marks == null) {
                            GroupedRow(text = "批量设置", onClick = { selected = emptySet() })
                        } else {
                            GroupedRow(text = "全选", onClick = { selected = chats.map { it.id }.toSet() })
                            RowDivider()
                            GroupedRow(text = "全不选", onClick = { selected = emptySet() })
                            RowDivider()
                            GroupedRow(text = "设置频率", onClick = { if (marks.isEmpty()) nothing = true else batching = true })
                            RowDivider()
                            GroupedRow(text = "完成", onClick = { selected = null })
                        }
                    }
                    GroupedList {
                        chats.forEachIndexed { i, c ->
                            if (i > 0) RowDivider()
                            val level = LEVELS.firstOrNull { it.first == config.levels[c.id].orEmpty() }?.second ?: "关闭"
                            GroupedRow("${c.name} · $level", marks != null && c.id in marks) {
                                if (marks == null) picking = c
                                else selected = if (c.id in marks) marks - c.id else marks + c.id
                            }
                        }
                    }
                }
            }
        }
    }

    if (typing) {
        AppleInputDialog(
            title = "几分钟一次",
            initial = minutesText(config.seconds),
            confirmText = "确定",
            onConfirm = { text ->
                val minutes = text.trim().toDoubleOrNull()
                if (minutes != null && minutes > 0) {
                    store.save(config.copy(seconds = (minutes * 60).toInt().coerceIn(30, 86400)))
                    typing = false
                }
            },
            onDismiss = { typing = false },
        )
    }

    if (typingCooldown) {
        AppleInputDialog(
            title = "冷静几小时",
            initial = hoursText(relations.cooldownHours),
            confirmText = "确定",
            onConfirm = { text ->
                val hours = text.trim().toDoubleOrNull()
                if (hours != null && hours > 0) {
                    relationStore.setCooldown(hours)
                    typingCooldown = false
                }
            },
            onDismiss = { typingCooldown = false },
        )
    }

    picking?.let { c ->
        AppleDialog(
            title = c.name,
            actions = LEVELS.map { (key, label) ->
                AppleAction(label) {
                    val levels = if (key.isEmpty()) config.levels - c.id else config.levels + (c.id to key)
                    store.save(config.copy(levels = levels))
                    picking = null
                }
            } + AppleAction("取消", AppleAction.Style.Bold) { picking = null },
            onDismiss = { picking = null },
        )
    }

    if (batching) {
        AppleDialog(
            title = "设置频率",
            actions = LEVELS.map { (key, label) ->
                AppleAction(label) {
                    val ids = selected.orEmpty()
                    val levels = if (key.isEmpty()) config.levels - ids else config.levels + ids.associateWith { key }
                    store.save(config.copy(levels = levels))
                    batching = false
                    selected = null
                }
            } + AppleAction("取消", AppleAction.Style.Bold) { batching = false },
            onDismiss = { batching = false },
        )
    }

    if (nothing) {
        AppleDialog(
            title = "请先选择角色",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { nothing = false }),
            onDismiss = { nothing = false },
        )
    }
}
