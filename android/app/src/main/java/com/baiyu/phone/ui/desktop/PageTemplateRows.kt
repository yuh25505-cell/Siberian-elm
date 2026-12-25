package com.baiyu.phone.ui.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.domain.template.TemplatePage
import com.baiyu.phone.ui.chat.TemplateEditor
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider

/** 外观设置里的“桌面模板 / 动态模板”两行，改过的可以恢复默认。 */
@Composable
internal fun PageTemplateRows() {
    val context = LocalContext.current.applicationContext
    val store = remember { LookStore.get(context) }
    val looks by store.value.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf<TemplatePage?>(null) }
    var resetting by remember { mutableStateOf<TemplatePage?>(null) }

    fun source(page: TemplatePage) = looks.picks[LookStore.PAGE_TEMPLATE + page.key].orEmpty()

    GroupedList {
        TemplatePage.values().forEachIndexed { i, page ->
            if (i > 0) RowDivider()
            GroupedValueRow(page.title, if (source(page).isBlank()) "默认" else "自定义") { editing = page }
            if (source(page).isNotBlank()) {
                RowDivider()
                GroupedActionRow("恢复默认${page.title}", destructive = true) { resetting = page }
            }
        }
    }

    editing?.let { page ->
        TemplateEditor(
            saved = source(page),
            onSave = { store.pick(LookStore.PAGE_TEMPLATE + page.key, it) },
            onClose = { editing = null },
            default = page.template,
            aiScope = page.guide
        )
    }

    resetting?.let { page ->
        AppleDialog(
            title = "恢复默认${page.title}？",
            onDismiss = { resetting = null },
            actions = listOf(
                AppleAction("取消") { resetting = null },
                AppleAction("恢复", AppleAction.Style.Destructive) {
                    store.pick(LookStore.PAGE_TEMPLATE + page.key, "")
                    resetting = null
                }
            )
        )
    }
}
