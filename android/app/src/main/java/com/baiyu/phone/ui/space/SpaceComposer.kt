package com.baiyu.phone.ui.space

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import com.baiyu.phone.ui.components.FieldBlock
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.GroupedSwitchRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar

/** 要写什么：说说还是动态；editing 不为空就是在改旧的。 */
data class Compose(val shuoshuo: Boolean, val editing: SpacePost? = null)

/** 整屏编辑页。 */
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
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().imePadding()) {
                ScreenTopBar(
                    title = if (target.shuoshuo) "说说" else "动态",
                    leading = { TextButton(onClick = onClose) { Text("取消", fontSize = 17.sp) } },
                    trailing = {
                        TextButton(onClick = { publish() }, enabled = ready) {
                            Text(if (old == null) "发布" else "保存", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    GroupedList {
                        FieldBlock("分享新鲜事", text, minLines = 4) { text = it }
                    }
                    if (!target.shuoshuo) {
                        GroupedList {
                            GroupedRow("上传图片", !textImage) { textImage = false }
                            RowDivider()
                            GroupedRow("文字图", textImage) { textImage = true }
                        }
                        if (!textImage) {
                            GroupedList {
                                if (image.isNotBlank()) {
                                    AsyncImage(
                                        imageModel(image), null,
                                        Modifier.fillMaxWidth().height(200.dp),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                                GroupedActionRow("本地上传") { picker.launch("image/*") }
                                RowDivider()
                                GroupedActionRow("网络地址") { askUrl = true }
                            }
                        }
                        GroupedList {
                            FieldBlock(if (textImage) "文字图内容" else "图片描述", desc, minLines = 3) { desc = it }
                        }
                    }
                    if (mine && (groups.isNotEmpty() || onlyGroups)) {
                        GroupedList {
                            GroupedRow("所有人可见", !onlyGroups) { onlyGroups = false }
                            RowDivider()
                            GroupedRow("仅分组可见", onlyGroups) { onlyGroups = true }
                        }
                        if (onlyGroups) {
                            GroupedList {
                                groups.forEachIndexed { i, g ->
                                    if (i > 0) RowDivider()
                                    GroupedRow(g.name, g.id in chosen) {
                                        chosen = if (g.id in chosen) chosen - g.id else chosen + g.id
                                    }
                                }
                            }
                        }
                    }
                    GroupedList {
                        GroupedSwitchRow("允许评论", commentsOn) { commentsOn = it }
                    }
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
