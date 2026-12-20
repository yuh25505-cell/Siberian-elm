package com.baiyu.phone.ui.worldbook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.FieldBlock
import com.baiyu.phone.ui.components.FieldRow
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar

private const val PICK_NEW_CATEGORY = "__new_category__"

@Composable
fun WorldBookEditScreen(id: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: WorldBookEditViewModel = viewModel(key = "book-edit-$id") { WorldBookEditViewModel(app.worldBooks, id) }
    val cats by vm.categories.collectAsStateWithLifecycle()

    var choosing by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val categoryName = cats.firstOrNull { it.id == vm.categoryId }?.name ?: "无"

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        ScreenTopBar(
            title = if (vm.isNew) "新世界书" else "世界书",
            leading = { TextButton(onClick = onClose) { Text("取消", fontSize = 17.sp) } },
            trailing = {
                TextButton(onClick = { vm.save(onClose) }) {
                    Text("保存", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            GroupedList {
                FieldRow("名称", vm.name) { vm.name = it }
                RowDivider()
                GroupedValueRow("分类", categoryName) { choosing = true }
            }
            GroupedList {
                FieldBlock("内容", vm.content, minLines = 10) { vm.content = it }
            }
            if (!vm.isNew) {
                GroupedList {
                    GroupedActionRow("删除世界书", destructive = true) { confirmDelete = true }
                }
            }
        }
    }

    if (choosing) {
        AppleChoiceDialog(
            title = "分类",
            options = listOf("" to "无分类") + cats.map { it.id to it.name } +
                listOf(PICK_NEW_CATEGORY to "新建分类…"),
            selected = setOf(vm.categoryId),
            multi = false,
            emptyText = "",
            onConfirm = { picked ->
                choosing = false
                val choice = picked.firstOrNull() ?: ""
                if (choice == PICK_NEW_CATEGORY) {
                    creating = true
                } else {
                    vm.categoryId = choice
                }
            },
            onDismiss = { choosing = false }
        )
    }

    if (creating) {
        AppleInputDialog(
            title = "新分类",
            initial = "",
            confirmText = "创建",
            onConfirm = { title -> creating = false; vm.createCategory(title) },
            onDismiss = { creating = false }
        )
    }

    if (confirmDelete) {
        AppleDialog(
            title = "删除这本世界书？",
            onDismiss = { confirmDelete = false },
            actions = listOf(
                AppleAction("取消") { confirmDelete = false },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    confirmDelete = false
                    vm.delete(onClose)
                }
            )
        )
    }
}
