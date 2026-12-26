package com.baiyu.phone.ui.date

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.date.DatePreset
import com.baiyu.phone.data.date.DateStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.phone.readPhoneImage
import com.baiyu.phone.ui.phone.rememberPhoneImage
import kotlinx.coroutines.launch

private enum class Ask { NONE, BOOKS, PRESET, MANAGE, NAME, DELETE, SPRITE }

/** 约会设置：预设、立绘组、专属提示词、文风、额外世界书、约会背景图。 */
@Composable
internal fun DateSettingsPage(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { DateStore.get(app) }
    val data by store.value.collectAsState()
    var prompt by remember { mutableStateOf(store.value.value.prompt) }
    var style by remember { mutableStateOf(store.value.value.style) }
    var picked by remember { mutableStateOf(store.value.value.bookIds.toSet()) }
    var background by remember { mutableStateOf(store.value.value.background) }
    var spriteGroupId by remember { mutableStateOf(store.value.value.spriteGroupId) }
    var presetId by remember { mutableStateOf("") }
    var ask by remember { mutableStateOf(Ask.NONE) }
    var managingSprites by remember { mutableStateOf(false) }
    val books by remember { app.db.worldBookDao().all() }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch { readPhoneImage(app, uri, 1600)?.let { background = it } }
    }
    val image = rememberPhoneImage(background)
    val card = MaterialTheme.colorScheme.surface
    val preset = data.presets.firstOrNull { it.id == presetId }
    val group = data.spriteGroups.firstOrNull { it.id == spriteGroupId }

    if (managingSprites) {
        DateSpritePage { managingSprites = false }
        return
    }

    fun current(id: String, name: String) =
        DatePreset(id, name, prompt.trim(), style.trim(), background, group?.id.orEmpty(), picked.toList())

    fun apply(p: DatePreset?) {
        presetId = p?.id.orEmpty()
        prompt = p?.prompt.orEmpty()
        style = p?.style.orEmpty()
        background = p?.background.orEmpty()
        spriteGroupId = p?.spriteGroupId.orEmpty()
        picked = p?.bookIds.orEmpty().toSet()
    }

    BackHandler { onClose() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().imePadding()) {
        DateHeader("约会设置", left = "返回", onLeft = onClose, right = listOf("保存" to {
            store.setSettings(prompt.trim(), style.trim(), picked.toList(), background, group?.id.orEmpty())
            DateNotice.show("场景设置已保存！")
            onClose()
        }))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            DateRow("预设方案", preset?.name ?: "自定义") { ask = Ask.PRESET }
            DateRow("管理预设", "") { ask = Ask.MANAGE }
            DateRow("角色立绘组", group?.name ?: "不使用") { ask = Ask.SPRITE }
            DateRow("管理立绘组", "") { managingSprites = true }
            Box(
                Modifier.padding(top = 16.dp).fillMaxWidth().height(180.dp).clip(RoundedCornerShape(22.dp)).background(card)
                    .clickable { picker.launch("image/*") },
                contentAlignment = Alignment.Center,
            ) {
                if (image != null) AsyncImage(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Text("选择约会背景", color = Rose, fontSize = 17.sp)
            }
            if (image != null) {
                Text("恢复默认背景", color = Rose, fontSize = 15.sp, modifier = Modifier.clickable { background = "" }.padding(8.dp))
            }
            DateField("专属提示词", prompt, 200) { prompt = it }
            DateField("文风", style, 140) { style = it }
            Spacer(Modifier.height(16.dp))
            DateRow("额外世界书", "${books.count { it.id in picked }} 本") { ask = Ask.BOOKS }
        }
    }

    val close = { ask = Ask.NONE }
    when (ask) {
        Ask.NONE -> Unit
        Ask.BOOKS -> AppleChoiceDialog(
            title = "额外世界书",
            options = books.map { it.id to it.name },
            selected = picked,
            multi = true,
            emptyText = "还没有世界书",
            onConfirm = {
                picked = it
                close()
            },
            onDismiss = close,
        )
        Ask.PRESET -> AppleChoiceDialog(
            title = "预设方案",
            options = listOf("" to "自定义") + data.presets.map { it.id to it.name },
            selected = setOf(presetId),
            multi = false,
            emptyText = "",
            onConfirm = { chosen ->
                val id = chosen.firstOrNull().orEmpty()
                apply(data.presets.firstOrNull { it.id == id })
                close()
            },
            onDismiss = close,
        )
        Ask.SPRITE -> AppleChoiceDialog(
            title = "角色立绘组",
            options = listOf("" to "不使用") + data.spriteGroups.map { it.id to it.name },
            selected = setOf(group?.id.orEmpty()),
            multi = false,
            emptyText = "",
            onConfirm = {
                spriteGroupId = it.firstOrNull().orEmpty()
                close()
            },
            onDismiss = close,
        )
        Ask.MANAGE -> AppleDialog(
            title = "管理预设",
            actions = buildList {
                add(AppleAction("保存为新预设") { ask = Ask.NAME })
                if (preset != null) {
                    add(AppleAction("更新选中预设") {
                        store.savePreset(current(preset.id, preset.name))
                        DateNotice.show("预设已更新！")
                        close()
                    })
                    add(AppleAction("删除选中预设", AppleAction.Style.Destructive) { ask = Ask.DELETE })
                }
                add(AppleAction("取消", AppleAction.Style.Bold) { close() })
            },
            onDismiss = close,
        )
        Ask.NAME -> AppleInputDialog(
            title = "预设名称",
            initial = "",
            confirmText = "保存",
            onConfirm = {
                val p = current(newId(), it.trim())
                store.savePreset(p)
                presetId = p.id
                DateNotice.show("预设已保存！")
                close()
            },
            onDismiss = close,
        )
        Ask.DELETE -> AppleDialog(
            title = "确认删除",
            message = "确定要删除预设 \"${preset?.name.orEmpty()}\" 吗？",
            actions = listOf(
                AppleAction("取消") { close() },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    preset?.let { store.deletePreset(it.id) }
                    apply(null)
                    DateNotice.show("预设已删除。")
                    close()
                },
            ),
            onDismiss = close,
        )
    }
}

@Composable
private fun DateRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick).padding(18.dp),
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Text("$value ›", color = Rose, fontSize = 17.sp, maxLines = 1)
    }
}

@Composable
private fun DateField(label: String, value: String, height: Int, onChange: (String) -> Unit) {
    Text(label, color = Rose, fontSize = 15.sp, modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 8.dp))
    BasicTextField(
        value = value,
        onValueChange = onChange,
        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp),
        cursorBrush = SolidColor(Rose),
        modifier = Modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface).padding(18.dp),
    )
}
