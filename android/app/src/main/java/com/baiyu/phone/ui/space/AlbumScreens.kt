package com.baiyu.phone.ui.space

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.space.Album
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.HeaderBack
import com.baiyu.phone.ui.components.isNightLook
import com.baiyu.phone.ui.components.webHeaderBg
import kotlinx.coroutines.launch

// 网页版空相册的封面
private const val EMPTY_COVER = "https://i.postimg.cc/pT2xKzPz/album-cover-placeholder.png"

@Composable
private fun pageColor(): Color = if (isNightLook()) MaterialTheme.colorScheme.background else Color(0xFFF0F2F5)

/** 网页版顶栏：返回、居中标题、右边一个操作。 */
@Composable
private fun TitleBar(title: String, action: String, actionSize: Int, onBack: () -> Unit, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(webHeaderBg()).statusBarsPadding()) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Box(Modifier.align(Alignment.CenterStart)) { HeaderBack(onBack) }
            Text(
                title,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 56.dp)
            )
            Text(
                action,
                fontSize = actionSize.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.CenterEnd).clickable(onClick = onAction).padding(8.dp)
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 50.dp, start = 15.dp, end = 15.dp)
    )
}

@Composable
private fun Notice(text: String, onClose: () -> Unit) {
    AppleDialog(
        title = text,
        onDismiss = onClose,
        actions = listOf(AppleAction("好", AppleAction.Style.Bold, onClose))
    )
}

/** 我的相册：两列封面。长按删除相册。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumListScreen(onBack: () -> Unit) {
    val store = SpaceStore.get(LocalContext.current)
    val space by store.value.collectAsStateWithLifecycle()
    var openId by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Album?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    space.albums.firstOrNull { it.id == openId }?.let { album ->
        BackHandler { openId = null }
        AlbumPhotosScreen(album) { openId = null }
        return
    }

    Column(Modifier.fillMaxSize().background(pageColor())) {
        TitleBar("我的相册", "+", 24, onBack) { creating = true }
        if (space.albums.isEmpty()) EmptyHint("你还没有创建任何相册哦~")
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f).navigationBarsPadding(),
            contentPadding = PaddingValues(15.dp),
            horizontalArrangement = Arrangement.spacedBy(15.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            items(space.albums, key = { it.id }) { a ->
                Column(
                    Modifier.combinedClickable(onClick = { openId = a.id }, onLongClick = { deleting = a }),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AsyncImage(
                        imageModel(a.photos.firstOrNull() ?: EMPTY_COVER),
                        null,
                        Modifier.fillMaxWidth().aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentScale = ContentScale.Crop
                    )
                    Text(
                        a.name,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )
                    Text("${a.photos.size} 张", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (creating) {
        AppleInputDialog(
            title = "创建新相册",
            initial = "",
            confirmText = "确定",
            onConfirm = { v ->
                val name = v.trim()
                if (name.isNotEmpty()) {
                    store.update { it.copy(albums = listOf(Album(newId(), name)) + it.albums) }
                    notice = "相册 \"$name\" 创建成功！"
                } else {
                    notice = "相册名称不能为空！"
                }
                creating = false
            },
            onDismiss = { creating = false }
        )
    }

    deleting?.let { a ->
        AppleDialog(
            title = "删除相册",
            message = "确定要删除相册《${a.name}》吗？此操作将同时删除相册内的所有照片，且无法恢复。",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.update { s -> s.copy(albums = s.albums.filter { it.id != a.id }) }
                    deleting = null
                }
            )
        )
    }

    notice?.let { Notice(it) { notice = null } }
}

/** 相册里的照片：三列小图，右上角 × 删除，点开全屏看。 */
@Composable
private fun AlbumPhotosScreen(album: Album, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = SpaceStore.get(app)
    var viewing by remember { mutableStateOf<Int?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val uploader = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val paths = uris.mapNotNull { app.avatars.saveFromUri(it) }
        if (paths.isNotEmpty()) {
            store.update { s -> s.copy(albums = s.albums.map { if (it.id == album.id) it.copy(photos = it.photos + paths) else it }) }
            notice = "照片上传成功！"
        }
    }

    Column(Modifier.fillMaxSize().background(pageColor())) {
        TitleBar(album.name, "上传", 16, onBack) { uploader.launch("image/*") }
        if (album.photos.isEmpty()) EmptyHint("这个相册还是空的，快上传第一张照片吧！")
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f).navigationBarsPadding(),
            contentPadding = PaddingValues(15.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(album.photos, key = { it }) { p ->
                Box(
                    Modifier.aspectRatio(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    AsyncImage(
                        imageModel(p), null,
                        Modifier.fillMaxSize().clickable { viewing = album.photos.indexOf(p) },
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(5.dp).size(22.dp)
                            .clip(CircleShape)
                            .background(Color(0x99000000))
                            .clickable { deleting = p },
                        contentAlignment = Alignment.Center
                    ) { Text("×", color = Color.White, fontSize = 16.sp, lineHeight = 18.sp) }
                }
            }
        }
    }

    viewing?.let { start -> PhotoViewer(album.photos, start) { viewing = null } }

    deleting?.let { path ->
        AppleDialog(
            title = "删除照片",
            message = "确定要删除这张照片吗？此操作不可恢复。",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.update { s -> s.copy(albums = s.albums.map { if (it.id == album.id) it.copy(photos = it.photos - path) else it }) }
                    deleting = null
                    notice = "照片已删除。"
                }
            )
        )
    }

    notice?.let { Notice(it) { notice = null } }
}

/** 全屏看图：可左右滑，也可点两边箭头。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoViewer(photos: List<String>, start: Int, onClose: () -> Unit) {
    val pager = rememberPagerState(initialPage = start) { photos.size }
    val scope = rememberCoroutineScope()
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xD9000000))) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { i ->
                Box(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 60.dp), contentAlignment = Alignment.Center) {
                    AsyncImage(imageModel(photos[i]), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                }
            }
            Text(
                "×",
                color = Color.White,
                fontSize = 40.sp,
                fontWeight = FontWeight.ExtraLight,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().clickable(onClick = onClose)
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            )
            val first = pager.currentPage <= 0
            val last = pager.currentPage >= photos.size - 1
            Text(
                "‹",
                color = Color.White.copy(alpha = if (first) 0.2f else 0.7f),
                fontSize = 50.sp,
                fontWeight = FontWeight.Thin,
                modifier = Modifier.align(Alignment.CenterStart)
                    .clickable(enabled = !first) { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }
                    .padding(horizontal = 10.dp)
            )
            Text(
                "›",
                color = Color.White.copy(alpha = if (last) 0.2f else 0.7f),
                fontSize = 50.sp,
                fontWeight = FontWeight.Thin,
                modifier = Modifier.align(Alignment.CenterEnd)
                    .clickable(enabled = !last) { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }
                    .padding(horizontal = 10.dp)
            )
        }
    }
}
