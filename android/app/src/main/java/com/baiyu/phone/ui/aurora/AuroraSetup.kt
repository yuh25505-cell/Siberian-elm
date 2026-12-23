package com.baiyu.phone.ui.aurora

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** 漫游设置的居中弹窗，右上角进书架。 */
@Composable
internal fun AuroraSetupDialog(onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var title by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(AuroraMode.VIDEO) }
    var media by remember { mutableStateOf<Uri?>(null) }
    var image by remember { mutableStateOf<Uri?>(null) }
    var sub by remember { mutableStateOf<Uri?>(null) }
    var subUrl by remember { mutableStateOf("") }
    var text by remember { mutableStateOf<Uri?>(null) }
    var textUrl by remember { mutableStateOf("") }
    var shelf by remember { mutableStateOf(false) }

    if (shelf) {
        AuroraShelf(onBack = { shelf = false }, onOpened = onClose)
        return
    }

    val ready = title.isNotBlank() && when (mode) {
        AuroraMode.VIDEO -> media != null
        AuroraMode.TEXT -> text != null || textUrl.isNotBlank()
        AuroraMode.CUSTOM -> media != null && image != null
    }

    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(14.dp), color = colors.surface) {
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().padding(top = 8.dp, start = 8.dp, end = 8.dp)) {
                    Text("漫游共赏", color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.Center))
                    TextButton(onClick = { shelf = true }, modifier = Modifier.align(Alignment.CenterEnd)) { Text("书架", fontSize = 16.sp) }
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                    Input(title, "作品名称") { title = it }
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(9.dp)).background(colors.background).padding(2.dp)) {
                        AuroraMode.entries.forEach { m ->
                            Box(
                                Modifier.weight(1f).clip(RoundedCornerShape(7.dp))
                                    .background(if (m == mode) colors.surface else colors.background)
                                    .clickable {
                                        mode = m
                                        media = null
                                        sub = null
                                        subUrl = ""
                                    }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(m.label, color = colors.onSurface, fontSize = 14.sp) }
                        }
                    }
                    when (mode) {
                        AuroraMode.VIDEO -> FileRow("视频文件", media, "video/*") { media = it }
                        AuroraMode.TEXT -> {
                            FileRow("小说文件", text, "text/*") { text = it }
                            Input(textUrl, "txt链接") { textUrl = it }
                        }
                        AuroraMode.CUSTOM -> {
                            FileRow("背景图片", image, "image/*") { image = it }
                            FileRow("音频文件", media, "audio/*") { media = it }
                        }
                    }
                    if (mode != AuroraMode.TEXT) {
                        FileRow("字幕文件", sub, "*/*") { sub = it }
                        Input(subUrl, "字幕链接") { subUrl = it }
                    }
                }
                HorizontalDivider(Modifier.padding(top = 12.dp))
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(Modifier.weight(1f).clickable(onClick = onClose).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text("取消", color = colors.primary, fontSize = 17.sp)
                    }
                    VerticalDivider()
                    Box(
                        Modifier.weight(1f).clickable(enabled = ready) {
                            AuroraSession.start(
                                AuroraShow(mode, title.trim(), media, image, sub, subUrl.trim(), text, textUrl.trim())
                            )
                            onClose()
                        }.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("开始漫游", color = colors.primary.copy(alpha = if (ready) 1f else 0.4f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun Input(value: String, hint: String, onChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp))
            .background(colors.background).padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (value.isEmpty()) Text(hint, color = colors.onSurfaceVariant, fontSize = 16.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = colors.onSurface, fontSize = 16.sp),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun FileRow(label: String, value: Uri?, type: String, onPick: (Uri) -> Unit) {
    val ctx = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let(onPick) }
    val name = remember(value) {
        value?.let { uri ->
            runCatching {
                ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: "已选择"
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp))
            .background(colors.background).clickable { picker.launch(type) }.padding(12.dp)
    ) {
        Text(label, color = colors.onSurface, fontSize = 16.sp)
        Spacer(Modifier.width(12.dp))
        Text(
            name ?: "选择",
            color = if (name == null) colors.primary else colors.onSurfaceVariant,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}
