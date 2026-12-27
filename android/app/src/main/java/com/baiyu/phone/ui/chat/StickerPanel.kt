package com.baiyu.phone.ui.chat

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.StickerCategoryEntity
import com.baiyu.phone.data.entity.StickerEntity
import com.baiyu.phone.data.entity.StickerKind
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.CategoryChips
import com.baiyu.phone.ui.components.StickerImage
import com.baiyu.phone.ui.stickers.MoveStickerDialog
import com.baiyu.phone.ui.stickers.StickerLibraryViewModel

/** 表情面板：和网页版一样，半屏高，上面一排按钮，中间表情，下面分类。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StickerPanel(
    stickers: List<StickerEntity>,
    categories: List<StickerCategoryEntity>,
    onPick: (StickerEntity) -> Unit,
    onManage: () -> Unit
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: StickerLibraryViewModel = viewModel(key = "stickers-panel") {
        StickerLibraryViewModel(app, StickerKind.USER, "")
    }
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val colors = MaterialTheme.colorScheme

    val tabs = categories.map { it.id to it.name } + ("" to "未分类")
    var sel by remember { mutableStateOf<String?>(null) }
    val current = sel?.takeIf { s -> tabs.any { it.first == s } } ?: tabs.first().first
    val shown = stickers.filter { it.categoryId == current }

    var editing by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var badge by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<StickerEntity?>(null) }
    var moving by remember { mutableStateOf(false) }
    var deletingPicked by remember { mutableStateOf(false) }
    var bulk by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<Pair<String, String>?>(null) }
    var uploading by remember { mutableStateOf(listOf<Uri>()) }
    var index by remember { mutableStateOf(0) }
    var named by remember { mutableStateOf(listOf<Pair<Uri, String>>()) }
    var askStop by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        uploading = uris
        index = 0
        named = emptyList()
    }

    fun finishUpload(done: List<Pair<Uri, String>>) {
        if (done.isNotEmpty()) {
            vm.addUris(done.map { it.first }, current, done.map { it.second })
            notice = "上传成功" to "已成功添加 ${done.size} 个新表情！"
        }
        uploading = emptyList()
        named = emptyList()
        askStop = false
    }

    fun nextUpload(done: List<Pair<Uri, String>>) {
        named = done
        askStop = false
        if (index + 1 >= uploading.size) finishUpload(done) else index++
    }

    fun leaveEdit() {
        editing = false
        picked = emptySet()
    }

    val half = (LocalConfiguration.current.screenHeightDp / 2).dp

    Column(
        Modifier
            .fillMaxWidth()
            .height(half)
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(colors.background)
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
            PanelButton("取消", Modifier.align(Alignment.CenterStart)) {
                leaveEdit()
                back?.onBackPressed()
            }
            Text(
                "表情包", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface,
                modifier = Modifier.align(Alignment.Center)
            )
            Row(Modifier.align(Alignment.CenterEnd)) {
                if (editing) {
                    PanelButton("完成") { leaveEdit() }
                } else {
                    PanelButton("编辑") { editing = true; badge = null }
                    PanelButton("添加") { bulk = true }
                    PanelButton("上传") { picker.launch("image/*") }
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
        if (shown.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(15.dp), contentAlignment = Alignment.TopCenter) {
                Text(
                    text = when {
                        stickers.isEmpty() -> "大人请点击右上角“添加”或“上传”来添加你的第一个表情吧！"
                        current.isEmpty() -> "没有未分类的表情哦~"
                        else -> "这个分类下还没有表情哦~"
                    },
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    color = colors.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(100.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(15.dp),
                horizontalArrangement = Arrangement.spacedBy(15.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp)
            ) {
                items(shown, key = { it.id }) { s ->
                    Column(
                        modifier = Modifier.combinedClickable(
                            onClick = {
                                when {
                                    editing -> picked = if (s.id in picked) picked - s.id else picked + s.id
                                    badge != null -> badge = null
                                    else -> onPick(s)
                                }
                            },
                            onLongClick = { if (!editing) badge = s.id }
                        ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box {
                            StickerImage(s.source, 96.dp, Modifier.clip(RoundedCornerShape(10.dp)))
                            if (editing) {
                                val on = s.id in picked
                                Box(
                                    Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape)
                                        .background(if (on) colors.primary else Color.White.copy(alpha = 0.7f))
                                        .border(2.dp, if (on) colors.primary else Color(0x66787880), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (on) Text("✓", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            } else if (badge == s.id) {
                                Box(
                                    Modifier.align(Alignment.TopEnd).size(22.dp).clip(CircleShape)
                                        .background(Color(0xFFFF3B30)).border(2.dp, Color.White, CircleShape)
                                        .clickable { removing = s; badge = null },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("×", color = Color.White, fontSize = 14.sp)
                                }
                            }
                        }
                        Text(
                            text = s.name,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            minLines = 2,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
        CategoryChips(
            tabs = tabs,
            current = current,
            onSelect = { sel = it },
            modifier = Modifier.fillMaxWidth()
        )
        if (editing) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FooterButton("移动到分类...", picked.isNotEmpty(), Modifier.weight(1f)) { moving = true }
                FooterButton("删除已选 (${picked.size})", picked.isNotEmpty(), Modifier.weight(1f)) {
                    deletingPicked = true
                }
            }
        }
    }

    uploading.getOrNull(index)?.let { uri ->
        if (askStop) {
            AppleDialog(
                title = "确认取消",
                message = "确定要取消剩余表情的上传吗？",
                onDismiss = { nextUpload(named) },
                actions = listOf(
                    AppleAction("取消") { nextUpload(named) },
                    AppleAction("确定", AppleAction.Style.Destructive) { finishUpload(named) }
                )
            )
        } else {
            key(index) {
                val fileName = remember {
                    runCatching {
                        app.contentResolver
                            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { if (it.moveToFirst()) it.getString(0) else null }
                    }.getOrNull().orEmpty().substringBeforeLast('.').ifBlank { "表情" }
                }
                AppleInputDialog(
                    title = "为表情命名 (${index + 1}/${uploading.size})",
                    initial = fileName,
                    confirmText = "确定",
                    preview = {
                        AsyncImage(
                            model = uri,
                            contentDescription = null,
                            modifier = Modifier.padding(top = 12.dp).size(100.dp)
                        )
                    },
                    onConfirm = {
                        if (it.isNotBlank()) nextUpload(named + (uri to it.trim()))
                        else notice = "提示" to "表情名不能为空！"
                    },
                    onDismiss = { askStop = true }
                )
            }
        }
    }

    if (bulk) {
        AppleInputDialog(
            title = "批量添加表情(URL)",
            initial = "",
            confirmText = "确定",
            multiline = true,
            onConfirm = { text ->
                bulk = false
                if (text.isNotBlank()) vm.addLines(text, current) { r ->
                    notice = "添加完成" to buildString {
                        append("成功添加 ${r.ok} 个")
                        if (r.badLines.isNotEmpty()) append("\n第 ${r.badLines.joinToString("、")} 行格式不对")
                    }
                }
            },
            onDismiss = { bulk = false }
        )
    }

    if (moving) {
        MoveStickerDialog(
            tabs = tabs,
            current = null,
            onConfirm = { target, newName ->
                val ids = picked.toList()
                if (newName.isNotEmpty()) vm.moveToNew(ids, newName)
                else if (target != null) ids.forEach { vm.move(it, target) }
                moving = false
                leaveEdit()
            },
            onDismiss = { moving = false }
        )
    }

    if (deletingPicked) {
        AppleDialog(
            title = "确认删除",
            message = "确定要删除选中的 ${picked.size} 个表情吗？",
            onDismiss = { deletingPicked = false },
            actions = listOf(
                AppleAction("取消") { deletingPicked = false },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    picked.forEach { vm.delete(it) }
                    deletingPicked = false
                    leaveEdit()
                }
            )
        )
    }

    removing?.let { s ->
        AppleDialog(
            title = "删除表情",
            message = "确定要删除表情 \"${s.name}\" 吗？",
            onDismiss = { removing = null },
            actions = listOf(
                AppleAction("取消") { removing = null },
                AppleAction("删除", AppleAction.Style.Destructive) { vm.delete(s.id); removing = null }
            )
        )
    }

    notice?.let { (title, text) ->
        AppleDialog(
            title = title,
            message = text,
            onDismiss = { notice = null },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null })
        )
    }
}

@Composable
private fun PanelButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        text,
        fontSize = 16.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    )
}

@Composable
private fun FooterButton(text: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(8.dp))
            .background(if (enabled) Color(0xFFFF3B30) else Color(0xFF8E8E93).copy(alpha = 0.5f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}
