package com.baiyu.phone.ui.stickers

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.StickerEntity
import com.baiyu.phone.data.entity.StickerKind
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.HeaderBack
import com.baiyu.phone.ui.components.StickerImage
import com.baiyu.phone.ui.components.isNightLook
import com.baiyu.phone.ui.components.webHeaderBg
import kotlinx.coroutines.launch

/** 网页版的角色表情包管理页：上面切换“专属表情 / 通用表情”。私聊和群聊都用。 */
@Composable
fun CharStickerScreen(cid: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val character by remember(cid) { app.db.characterDao().observe(cid) }
        .collectAsStateWithLifecycle(initialValue = null)
    val exclusive by remember(cid) { app.stickers.exclusive(cid) }
        .collectAsStateWithLifecycle(initialValue = emptyList<StickerEntity>())
    val common by remember { app.stickers.common() }
        .collectAsStateWithLifecycle(initialValue = emptyList<StickerEntity>())

    var commonTab by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var deleting by remember { mutableStateOf<StickerEntity?>(null) }
    var deletingPicked by remember { mutableStateOf(false) }
    var bulk by remember { mutableStateOf(false) }
    var alert by remember { mutableStateOf<Pair<String, String>?>(null) }
    var uploading by remember { mutableStateOf(listOf<Uri>()) }
    var uploadIndex by remember { mutableStateOf(0) }
    var named by remember { mutableStateOf(listOf<Pair<Uri, String>>()) }

    val kind = if (commonTab) StickerKind.COMMON else StickerKind.EXCLUSIVE
    val owner = if (commonTab) "" else cid
    val shown = if (commonTab) common else exclusive
    val night = isNightLook()
    val accent = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant

    BackHandler(enabled = editing) { editing = false; picked = emptySet() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        uploading = uris
        uploadIndex = 0
        named = emptyList()
    }

    /** 当前这张起完名（或跳过），轮到下一张；最后一起保存。 */
    fun nextUpload(done: List<Pair<Uri, String>>) {
        named = done
        if (uploadIndex + 1 < uploading.size) {
            uploadIndex++
            return
        }
        uploading = emptyList()
        if (done.isEmpty()) return
        val targetKind = kind
        val targetOwner = owner
        scope.launch {
            app.stickers.addUris(targetKind, targetOwner, "", done.map { it.first }, done.map { it.second })
            alert = "提示" to "已成功上传 ${done.size} 个表情！"
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().background(webHeaderBg()).statusBarsPadding()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 8.dp)) {
                Box(Modifier.align(Alignment.CenterStart)) { HeaderBack(onClose) }
                val name = character?.name.orEmpty()
                Text(
                    if (character?.isGroup == true) "“$name”的群表情" else "“$name”的表情包",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 56.dp)
                )
                Text(
                    if (editing) "完成" else "编辑",
                    color = accent,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .clickable { editing = !editing; picked = emptySet() }
                        .padding(6.dp)
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        Row(
            Modifier
                .padding(15.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(if (night) Color(0xFF2C2C2E) else Color(0xFFF0F0F0))
                .padding(4.dp)
        ) {
            listOf(false to "专属表情", true to "通用表情").forEach { (isCommon, label) ->
                val active = commonTab == isCommon
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (!active) Color.Transparent
                            else if (night) Color(0xFF3A3A3C) else Color.White
                        )
                        .clickable { commonTab = isCommon; picked = emptySet() },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (active) accent else secondary,
                        modifier = Modifier.padding(10.dp)
                    )
                    Box(Modifier.fillMaxWidth().height(2.dp).background(if (active) accent else Color.Transparent))
                }
            }
        }
        if (!editing) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 15.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                PanelButton("批量添加") { bulk = true }
                PanelButton("本地上传") { picker.launch("image/*") }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (shown.isEmpty()) {
                Text(
                    "这里还是空的哦~",
                    color = secondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(15.dp)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(80.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(15.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(shown, key = { it.id }) { s ->
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                Modifier
                                    .size(80.dp)
                                    .clickable(enabled = editing) {
                                        picked = if (s.id in picked) picked - s.id else picked + s.id
                                    }
                            ) {
                                StickerImage(s.source, 80.dp, Modifier.clip(RoundedCornerShape(10.dp)))
                                if (editing) {
                                    val on = s.id in picked
                                    Box(
                                        Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(if (on) accent else Color.White.copy(alpha = 0.7f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (on) Text("✓", color = Color.White, fontSize = 13.sp)
                                    }
                                } else {
                                    Box(
                                        Modifier
                                            .align(Alignment.TopEnd)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFFF3B30))
                                            .clickable { deleting = s },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("×", color = Color.White, fontSize = 14.sp, lineHeight = 14.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (editing) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFFF3B30).copy(alpha = if (picked.isEmpty()) 0.4f else 1f))
                    .clickable(enabled = picked.isNotEmpty()) { deletingPicked = true }
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("删除已选 (${picked.size})", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    uploading.getOrNull(uploadIndex)?.let { uri ->
        key(uploadIndex) {
            val fileName = remember {
                runCatching {
                    app.contentResolver
                        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { if (it.moveToFirst()) it.getString(0) else null }
                }.getOrNull().orEmpty().substringBeforeLast('.')
            }
            AppleInputDialog(
                title = "为表情命名",
                message = "请输入表情名称",
                initial = fileName,
                confirmText = "确定",
                onConfirm = { nextUpload(if (it.isBlank()) named else named + (uri to it.trim())) },
                onDismiss = { nextUpload(named) }
            )
        }
    }

    if (bulk) {
        AppleInputDialog(
            title = if (commonTab) "批量添加通用表情" else "批量添加专属表情",
            message = "一行一个，格式：\n猫猫喝水 https://..../cat.gif",
            initial = "",
            confirmText = "确定",
            multiline = true,
            onConfirm = { text ->
                bulk = false
                if (text.isNotBlank()) {
                    val targetKind = kind
                    val targetOwner = owner
                    scope.launch {
                        val r = app.stickers.addFromLines(text, targetKind, targetOwner, "")
                        alert = "导入报告" to "成功导入：${r.ok} 个表情。"
                    }
                }
            },
            onDismiss = { bulk = false }
        )
    }

    deleting?.let { s ->
        AppleDialog(
            title = "删除表情",
            message = "确定要删除表情 \"${s.name}\" 吗？",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("确定", AppleAction.Style.Destructive) {
                    deleting = null
                    scope.launch { app.stickers.delete(listOf(s.id)) }
                }
            )
        )
    }

    if (deletingPicked) {
        AppleDialog(
            title = "确认删除",
            message = "确定要删除选中的 ${picked.size} 个表情吗？",
            onDismiss = { deletingPicked = false },
            actions = listOf(
                AppleAction("取消") { deletingPicked = false },
                AppleAction("确定", AppleAction.Style.Destructive) {
                    val ids = picked.toList()
                    deletingPicked = false
                    editing = false
                    picked = emptySet()
                    scope.launch {
                        app.stickers.delete(ids)
                        alert = "提示" to "选中的表情已删除。"
                    }
                }
            )
        )
    }

    alert?.let { (title, text) ->
        AppleDialog(
            title = title,
            message = text,
            onDismiss = { alert = null },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { alert = null })
        )
    }
}

@Composable
private fun PanelButton(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 14.sp,
        modifier = Modifier.clickable(onClick = onClick).padding(6.dp)
    )
}
