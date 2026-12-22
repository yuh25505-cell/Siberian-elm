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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import com.baiyu.phone.ui.components.ScreenTopBar

/** 我的相册：两列封面。长按删除相册。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumListScreen(onBack: () -> Unit) {
    val store = SpaceStore.get(LocalContext.current)
    val space by store.value.collectAsStateWithLifecycle()
    var openId by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Album?>(null) }

    space.albums.firstOrNull { it.id == openId }?.let { album ->
        BackHandler { openId = null }
        AlbumPhotosScreen(album) { openId = null }
        return
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = "我的相册",
            leading = { TextButton(onClick = onBack) { Text("‹ 动态", fontSize = 17.sp) } },
            trailing = { TextButton(onClick = { creating = true }) { Text("＋", fontSize = 24.sp) } }
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f).navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            items(space.albums, key = { it.id }) { a ->
                Column(Modifier.combinedClickable(onClick = { openId = a.id }, onLongClick = { deleting = a })) {
                    Box(
                        Modifier.aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        a.photos.lastOrNull()?.let {
                            AsyncImage(imageModel(it), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    }
                    Text(a.name, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                    Text("${a.photos.size}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (creating) {
        AppleInputDialog(
            title = "新建相册",
            initial = "",
            confirmText = "创建",
            onConfirm = { v ->
                if (v.isNotBlank()) store.update { it.copy(albums = listOf(Album(newId(), v.trim())) + it.albums) }
                creating = false
            },
            onDismiss = { creating = false }
        )
    }

    deleting?.let { a ->
        AppleDialog(
            title = "删除相册“${a.name}”？",
            message = "里面的照片会一起删除",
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
}

/** 相册里的照片：三列小图，点开全屏左右滑。 */
@Composable
private fun AlbumPhotosScreen(album: Album, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = SpaceStore.get(app)
    var viewing by remember { mutableStateOf<Int?>(null) }
    val uploader = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val paths = uris.mapNotNull { app.avatars.saveFromUri(it) }
        if (paths.isNotEmpty()) {
            store.update { s -> s.copy(albums = s.albums.map { if (it.id == album.id) it.copy(photos = it.photos + paths) else it }) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = album.name,
            leading = { TextButton(onClick = onBack) { Text("‹ 相册", fontSize = 17.sp) } },
            trailing = { TextButton(onClick = { uploader.launch("image/*") }) { Text("上传", fontSize = 17.sp) } }
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f).navigationBarsPadding(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(album.photos, key = { it }) { p ->
                AsyncImage(
                    imageModel(p), null,
                    Modifier.aspectRatio(1f).clickable { viewing = album.photos.indexOf(p) },
                    contentScale = ContentScale.Crop
                )
            }
        }
    }

    viewing?.let { start ->
        PhotoViewer(album.photos, start, onClose = { viewing = null }) { path ->
            store.update { s -> s.copy(albums = s.albums.map { if (it.id == album.id) it.copy(photos = it.photos - path) else it }) }
            viewing = null
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoViewer(photos: List<String>, start: Int, onClose: () -> Unit, onDelete: (String) -> Unit) {
    val pager = rememberPagerState(initialPage = start) { photos.size }
    var asking by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { i ->
                AsyncImage(imageModel(photos[i]), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
            TextButton(onClick = onClose, modifier = Modifier.align(Alignment.TopStart)) {
                Text("完成", color = Color.White, fontSize = 17.sp)
            }
            TextButton(onClick = { asking = true }, modifier = Modifier.align(Alignment.TopEnd)) {
                Text("删除", color = Color.White, fontSize = 17.sp)
            }
        }
    }
    if (asking) {
        AppleDialog(
            title = "删除这张照片？",
            onDismiss = { asking = false },
            actions = listOf(
                AppleAction("取消") { asking = false },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    asking = false
                    photos.getOrNull(pager.currentPage)?.let(onDelete)
                }
            )
        )
    }
}
