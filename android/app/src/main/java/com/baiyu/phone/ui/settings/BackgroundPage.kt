package com.baiyu.phone.ui.settings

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
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar

private val INTERVALS = listOf(60 to "1分钟", 300 to "5分钟", 900 to "15分钟", 1800 to "30分钟", 3600 to "1小时")
private val LEVELS = listOf("" to "关闭", "low" to "低频", "medium" to "中频", "high" to "高频")

/** 后台活动：总开关、检测间隔、每个角色的频率。 */
@Composable
internal fun BackgroundPage() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { BackgroundStore.get(app) }
    val config by store.config.collectAsStateWithLifecycle()
    var chats by remember { mutableStateOf<List<CharacterEntity>>(emptyList()) }
    var picking by remember { mutableStateOf<CharacterEntity?>(null) }
    LaunchedEffect(Unit) { chats = app.db.characterDao().list().filter { !it.isGroup } }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        ScreenTopBar(title = "后台活动")
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            GroupedList {
                GroupedRow("开启后台活动", config.enabled) { store.save(config.copy(enabled = !config.enabled)) }
            }
            if (config.enabled) {
                GroupedList {
                    INTERVALS.forEachIndexed { i, (seconds, label) ->
                        if (i > 0) RowDivider()
                        GroupedRow(label, config.seconds == seconds) { store.save(config.copy(seconds = seconds)) }
                    }
                }
                if (chats.isNotEmpty()) {
                    GroupedList {
                        chats.forEachIndexed { i, c ->
                            if (i > 0) RowDivider()
                            val level = LEVELS.firstOrNull { it.first == config.levels[c.id].orEmpty() }?.second ?: "关闭"
                            GroupedRow(text = "${c.name} · $level", onClick = { picking = c })
                        }
                    }
                }
            }
        }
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
}
