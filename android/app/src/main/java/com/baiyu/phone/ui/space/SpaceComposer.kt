package com.baiyu.phone.ui.space

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.space.ME
import com.baiyu.phone.data.space.PostType
import com.baiyu.phone.data.space.SpacePost
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedSwitchRow
import com.baiyu.phone.ui.components.isNightLook

/** 要写什么：说说还是动态；editing 不为空就是在改旧的。 */
data class Compose(val shuoshuo: Boolean, val editing: SpacePost? = null)

@Composable
private fun Field(value: String, hint: String, lines: Int, onChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val night = isNightLook()
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        minLines = lines,
        maxLines = 8,
        textStyle = LocalTextStyle.current.copy(fontSize = 14.sp, color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Box(
                Modifier
                    .clip(shape)
                    .background(if (night) Color(0xFF1C1C1E) else if (focused) Color.White else Color(0xFFF7F9FC))
                    .border(
                        1.dp,
                        if (focused) colors.primary else if (night) colors.outlineVariant else Color(0xFFEEF2F7),
                        shape
                    )
                    .padding(12.dp)
            ) {
                if (value.isEmpty()) Text(hint, fontSize = 14.sp, color = colors.onSurfaceVariant)
                inner()
            }
        }
    )
}

@Composable
private fun Label(text: String) {
    Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun DialogButton(text: String, filled: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(8.dp)
    val alpha = if (enabled) 1f else 0.4f
    Text(
        text,
        fontSize = 16.sp,
        color = if (filled) Color.White else accent,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(shape)
            .background(if (filled) accent.copy(alpha = alpha) else Color.Transparent)
            .border(1.dp, accent.copy(alpha = alpha), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp)
    )
}

/** 单选圆点或多选方框，后面跟文字。 */
@Composable
private fun Choice(text: String, on: Boolean, round: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = if (round) CircleShape else RoundedCornerShape(4.dp)
    Row(
        Modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(18.dp).clip(shape)
                .background(if (on) colors.primary else Color.Transparent)
                .border(1.dp, if (on) colors.primary else colors.outline, shape),
            contentAlignment = Alignment.Center
        ) {
            if (on) {
                if (round) Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White))
                else Text("✓", color = Color.White, fontSize = 12.sp, lineHeight = 14.sp)
            }
        }
        Text(text, fontSize = 15.sp)
    }
}

/** 屏幕中间的发布弹窗。 */
@Composable
fun SpaceComposer(target: Compose, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val old = target.editing
    var text by remember { mutableStateOf(old?.text.orEmpty()) }
    var image by remember { mutableStateOf(old?.image.orEmpty()) }
    var desc by remember { mutableStateOf(old?.desc.orEmpty()) }
    var textImage by remember { mutableStateOf(old?.type == PostType.TEXT_IMAGE) }
    var commentsOn by remember { mutableStateOf(old?.commentsOn ?: true) }
    var askUrl by remember { mutableStateOf(false) }
    val groups = remember { SpaceStore.get(app).value.value.groups }
    val mine = old == null || old.author == ME
    var onlyGroups by remember { mutableStateOf(old?.visibleTo?.isNotEmpty() == true) }
    var chosen by remember { mutableStateOf(old?.visibleTo.orEmpty()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { app.avatars.saveFromUri(it) }?.let { image = it }
    }
    val filled = when {
        target.shuoshuo -> text.isNotBlank()
        textImage -> desc.isNotBlank()
        else -> image.isNotBlank() && desc.isNotBlank()
    }
    val ready = filled && (!onlyGroups || chosen.isNotEmpty())

    fun publish() {
        val type = when {
            target.shuoshuo -> PostType.SHUOSHUO
            textImage -> PostType.TEXT_IMAGE
            else -> PostType.IMAGE
        }
        val base = old ?: SpacePost(newId(), "user", type, "", at = System.currentTimeMillis())
        val post = base.copy(
            type = type,
            text = text.trim(),
            image = if (type == PostType.IMAGE) image else "",
            desc = if (type == PostType.SHUOSHUO) "" else desc.trim(),
            commentsOn = commentsOn,
            visibleTo = if (onlyGroups) chosen else emptyList()
        )
        SpaceStore.get(app).update { s ->
            s.copy(posts = if (old == null) listOf(post) + s.posts else s.posts.map { if (it.id == post.id) post else it })
        }
        onClose()
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val colors = MaterialTheme.colorScheme
        val night = isNightLook()
        Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .fillMaxWidth(0.9f)
                    .fillMaxHeight(0.9f)
                    .wrapContent()
                    .clip(RoundedCornerShape(15.dp))
                    .background(if (night) Color(0xFF2C2C2E) else Color.White)
            ) {
                Text(
                    if (old == null) "发布动态" else "编辑动态",
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(15.dp)
                )
                HorizontalDivider(color = colors.outlineVariant)
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(15.dp)
                ) {
                    Field(
                        text,
                        if (target.shuoshuo) "分享新鲜事..." else "分享新鲜事...（非必填的公开文字）",
                        3
                    ) { text = it }
                    if (!target.shuoshuo) {
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (night) Color(0xFF1C1C1E) else Color(0xFFE9ECEF))
                                .padding(4.dp)
                        ) {
                            listOf("上传图片" to false, "使用文字图" to true).forEach { (label, value) ->
                                val on = textImage == value
                                Text(
                                    label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (on) colors.onSurface else colors.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (!on) Color.Transparent
                                            else if (night) Color(0xFF3A3A3C) else Color.White
                                        )
                                        .clickable { textImage = value }
                                        .padding(8.dp)
                                )
                            }
                        }
                        if (!textImage) {
                            if (image.isNotBlank()) {
                                Box(Modifier.fillMaxWidth()) {
                                    AsyncImage(
                                        imageModel(image), null,
                                        Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.surfaceVariant),
                                        contentScale = ContentScale.Fit
                                    )
                                    Box(
                                        Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFFF3B30))
                                            .border(2.dp, Color.White, CircleShape)
                                            .clickable { image = "" },
                                        contentAlignment = Alignment.Center
                                    ) { Text("×", color = Color.White, fontSize = 16.sp, lineHeight = 18.sp) }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DialogButton("本地上传", false, true, Modifier.weight(1f)) { picker.launch("image/*") }
                                DialogButton("网络URL", false, true, Modifier.weight(1f)) { askUrl = true }
                            }
                            Label("图片描述")
                            Field(desc, "简单描述图片内容，帮助AI理解", 1) { desc = it }
                        } else {
                            Label("文字图")
                            Field(desc, "在这里写下图片描述...", 4) { desc = it }
                        }
                    }
                    if (mine) {
                        Label("可见范围")
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            Choice("所有人可见", !onlyGroups, true) { onlyGroups = false }
                            Choice("仅分组可见", onlyGroups, true) { onlyGroups = true }
                        }
                        if (onlyGroups && groups.isNotEmpty()) {
                            Column(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (night) Color(0xFF1C1C1E) else Color(0xFFF0F2F5))
                                    .padding(10.dp)
                            ) {
                                groups.forEach { g ->
                                    Choice(g.name, g.id in chosen, false) {
                                        chosen = if (g.id in chosen) chosen - g.id else chosen + g.id
                                    }
                                }
                            }
                        }
                    }
                    GroupedSwitchRow("允许角色看见评论区", commentsOn) { commentsOn = it }
                }
                HorizontalDivider(color = colors.outlineVariant)
                Row(
                    Modifier.fillMaxWidth().padding(15.dp),
                    horizontalArrangement = Arrangement.spacedBy(15.dp)
                ) {
                    DialogButton("取消", false, true, Modifier.weight(1f), onClose)
                    DialogButton(if (old == null) "发布" else "保存", true, ready, Modifier.weight(1f)) { publish() }
                }
            }
        }
    }

    if (askUrl) {
        AppleInputDialog(
            title = "图片网址",
            initial = "",
            confirmText = "确定",
            onConfirm = { v ->
                if (v.trim().startsWith("http")) image = v.trim()
                askUrl = false
            },
            onDismiss = { askUrl = false }
        )
    }
}

/** 高度跟内容走，最高不超过外面给的范围。 */
private fun Modifier.wrapContent(): Modifier = this.then(Modifier.wrapContentHeight())
