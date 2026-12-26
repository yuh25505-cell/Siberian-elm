package com.baiyu.phone.ui.lovers

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.lovers.Comment
import com.baiyu.phone.data.lovers.LoversStore
import com.baiyu.phone.data.lovers.Photo
import com.baiyu.phone.domain.lovers.LoversRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

/** 本地图片存的是文件路径，网络图片存的是链接。 */
private fun model(path: String): Any = if (path.startsWith("/")) File(path) else path

/** 情侣空间顶部：背景图、天数、番茄钟/相册/背景入口。 */
@Composable
fun LoveHeader(c: CharacterEntity, store: LoversStore, onDate: () -> Unit, onFocus: () -> Unit, onAlbum: () -> Unit, onDays: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val spaces by store.spaces.collectAsStateWithLifecycle()
    val space = spaces[c.id] ?: return
    val colors = MaterialTheme.colorScheme
    var choosing by remember { mutableStateOf(false) }
    var linking by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun set(path: String) = store.update(c.id) { it.copy(background = path) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { app.avatars.saveFromUri(it) }?.let {
            set(it)
            message = "情侣空间背景已更新！"
        }
    }

    Box(Modifier.fillMaxWidth()) {
        if (space.background.isNotBlank()) {
            AsyncImage(model(space.background), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(colors.background.copy(alpha = 0.4f)))
        } else {
            Box(Modifier.matchParentSize().background(LovePink.copy(alpha = 0.18f)))
        }
        Column(
            Modifier.fillMaxWidth().statusBarsPadding().padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LoveAvatars(c)
            Text(
                loveDays(space.start)?.let { "$it 天" } ?: "记录第一天",
                fontSize = if (space.start.isBlank()) 22.sp else 44.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                modifier = Modifier.clickable { onDate() }.padding(top = 10.dp)
            )
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Capsule("🍅 番茄钟", onFocus)
                Capsule("📷 相册", onAlbum)
                Capsule("👣 足迹", onDays)
                Capsule("🖼 背景") { choosing = true }
            }
        }
    }

    if (choosing) AppleDialog(
        title = "更换空间背景",
        onDismiss = { choosing = false },
        actions = listOf(
            AppleAction("从手机选择") { choosing = false; picker.launch("image/*") },
            AppleAction("使用网络链接") { choosing = false; linking = true },
            AppleAction("恢复默认", AppleAction.Style.Destructive) { choosing = false; set("") },
            AppleAction("取消", AppleAction.Style.Bold) { choosing = false }
        )
    )
    if (linking) AppleInputDialog(
        title = "图片链接", initial = "", confirmText = "保存",
        onConfirm = { v ->
            linking = false
            if (v.trim().startsWith("http")) {
                set(v.trim())
                message = "情侣空间背景已更新！"
            } else {
                message = "请输入一个有效的URL或选择一个文件！"
            }
        },
        onDismiss = { linking = false }
    )
    message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }), onDismiss = { message = null })
    }
}

@Composable
private fun Capsule(text: String, onClick: () -> Unit) {
    Text(
        text, color = LovePink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 7.dp)
    )
}

@Composable
fun AlbumPage(c: CharacterEntity, store: LoversStore) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val spaces by store.spaces.collectAsStateWithLifecycle()
    val photos = spaces[c.id]?.photos.orEmpty()
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val runner = remember { LoversRunner(ChatClient()) }

    var openId by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var describing by remember { mutableStateOf<String?>(null) }
    var commenting by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { app.avatars.saveFromUri(it) }?.let { describing = it }
    }

    fun addComment(id: String, comment: Comment) = store.update(c.id) { s ->
        s.copy(photos = s.photos.map { if (it.id == id) it.copy(comments = it.comments + comment) else it })
    }

    fun send(photo: Photo, text: String) {
        addComment(photo.id, Comment(newId(), true, text))
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) {
            message = "请先配置接口"
            return
        }
        busy = true
        scope.launch {
            try {
                addComment(photo.id, Comment(newId(), false, runner.photo(cfg, c, photo.text, text)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "失败了：${e.message}"
            } finally {
                busy = false
            }
        }
    }

    val open = photos.firstOrNull { it.id == openId }
    if (open != null) {
        BackHandler { openId = null }
        Column(
            Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (open.path.isNotBlank()) {
                AsyncImage(
                    model(open.path), null,
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)), contentScale = ContentScale.FillWidth
                )
            }
            Text(open.text, fontSize = 18.sp, color = colors.onBackground)
            open.comments.forEach {
                Text(
                    "${if (it.mine) "我" else c.name}：${it.text}", color = colors.onSurface,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surface).padding(12.dp)
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Capsule("删除") { deleting = true }
                Capsule("评论") { commenting = true }
            }
        }
    } else {
        Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("相册", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, modifier = Modifier.weight(1f))
                Text("+", fontSize = 30.sp, color = LovePink, modifier = Modifier.clickable { adding = true }.padding(horizontal = 10.dp))
            }
            if (photos.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("还没有照片", color = colors.onSurfaceVariant)
                }
            } else LazyVerticalGrid(
                GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(photos, key = { it.id }) { p ->
                    Box(
                        Modifier.aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(colors.surface)
                            .clickable { openId = p.id },
                        contentAlignment = Alignment.Center
                    ) {
                        if (p.path.isNotBlank()) {
                            AsyncImage(model(p.path), p.text, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Text(
                                p.text, color = colors.onSurface, textAlign = TextAlign.Center,
                                maxLines = 6, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (adding) AppleDialog(
        title = "添加照片",
        onDismiss = { adding = false },
        actions = listOf(
            AppleAction("上传图片") { adding = false; picker.launch("image/*") },
            AppleAction("文字图") { adding = false; describing = "" },
            AppleAction("取消", AppleAction.Style.Bold) { adding = false }
        )
    )
    describing?.let { path ->
        fun cancel() {
            app.avatars.delete(path)
            describing = null
        }
        AppleInputDialog(
            title = if (path.isBlank()) "文字图描述" else "图片描述", initial = "", confirmText = "保存",
            onConfirm = { v ->
                if (v.isBlank()) {
                    message = if (path.isBlank()) "文字图描述不能为空！" else "图片描述不能为空！"
                } else {
                    store.update(c.id) {
                        it.copy(photos = listOf(Photo(newId(), path, v.trim(), System.currentTimeMillis())) + it.photos)
                    }
                    describing = null
                }
            },
            onDismiss = { cancel() }
        )
    }
    if (commenting && open != null) AppleInputDialog(
        title = "评论", initial = "", confirmText = "发送",
        onConfirm = { v ->
            commenting = false
            if (v.isNotBlank()) send(open, v.trim())
        },
        onDismiss = { commenting = false }
    )
    if (deleting && open != null) AppleDialog(
        title = "删除这张照片？",
        onDismiss = { deleting = false },
        actions = listOf(
            AppleAction("取消") { deleting = false },
            AppleAction("删除", AppleAction.Style.Destructive) {
                deleting = false
                openId = null
                store.update(c.id) { s -> s.copy(photos = s.photos.filterNot { it.id == open.id }) }
                message = "照片已删除。"
            }
        )
    )
    if (busy) AppleProgressDialog("对方正在评论…")
    message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }), onDismiss = { message = null })
    }
}
