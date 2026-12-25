package com.baiyu.phone.ui.taobao

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.data.taobao.DEFAULT_DOLLS
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 娃娃图：网址直接加载，本地上传的存成图片数据。 */
@Composable
internal fun DollImage(src: String, modifier: Modifier) {
    if (src.startsWith("data:")) {
        val bitmap = remember(src) {
            runCatching {
                val bytes = Base64.decode(src.substringAfter(','), Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
        if (bitmap != null) {
            Image(bitmap = bitmap, contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier)
        }
    } else {
        AsyncImage(model = src, contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier)
    }
}

/** 缩到最长边 360，保留透明底。读不出来返回 null。 */
private fun readDoll(ctx: Context, uri: Uri): String? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 720) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val source = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        source?.let { bmp ->
            val scale = minOf(1f, 360f / maxOf(bmp.width, bmp.height))
            val small = Bitmap.createScaledBitmap(
                bmp,
                (bmp.width * scale).toInt().coerceAtLeast(1),
                (bmp.height * scale).toInt().coerceAtLeast(1),
                true,
            )
            val out = ByteArrayOutputStream()
            small.compress(Bitmap.CompressFormat.PNG, 100, out)
            "data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }
    }.getOrNull()
}

@Composable
internal fun DollManagerPage(store: TaobaoStore, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by store.value.collectAsStateWithLifecycle()
    val dolls = state.dolls.ifEmpty { DEFAULT_DOLLS }
    var adding by remember { mutableStateOf(false) }
    var typing by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    var restored by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Int?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        scope.launch {
            val list = withContext(Dispatchers.IO) { uris.mapNotNull { readDoll(context, it) } }
            if (list.isNotEmpty()) store.addDolls(list)
        }
    }

    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("娃娃图库", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
            Text("恢复默认", fontSize = 16.sp, color = Orange, modifier = Modifier.clickable { resetting = true }.padding(8.dp))
            Text("＋", fontSize = 28.sp, color = Orange, modifier = Modifier.clickable { adding = true }.padding(horizontal = 8.dp))
            Text("完成", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Orange, modifier = Modifier.clickable(onClick = onClose).padding(8.dp))
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(dolls) { i, src ->
                Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface)) {
                    DollImage(src, Modifier.fillMaxSize().padding(8.dp))
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp).clip(CircleShape)
                            .background(Color(0xFFFF3B30)).clickable { deleting = i },
                        contentAlignment = Alignment.Center,
                    ) { Text("✕", fontSize = 12.sp, color = Color.White) }
                }
            }
        }
    }

    if (adding) {
        AppleDialog(
            title = "添加娃娃",
            actions = listOf(
                AppleAction("本地上传") {
                    adding = false
                    picker.launch("image/*")
                },
                AppleAction("网址上传") {
                    adding = false
                    typing = true
                },
                AppleAction("取消", AppleAction.Style.Bold) { adding = false },
            ),
            onDismiss = { adding = false },
        )
    }
    if (typing) {
        AppleInputDialog(
            title = "图片链接",
            initial = "",
            confirmText = "添加",
            onConfirm = {
                if (it.isNotBlank()) store.addDolls(listOf(it.trim()))
                typing = false
            },
            onDismiss = { typing = false },
        )
    }
    deleting?.let { index ->
        AppleDialog(
            title = "确定要删除这个娃娃吗？",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.removeDoll(index)
                    deleting = null
                },
            ),
            onDismiss = { deleting = null },
        )
    }
    if (resetting) {
        AppleDialog(
            title = "清空当前娃娃并恢复默认？",
            actions = listOf(
                AppleAction("取消") { resetting = false },
                AppleAction("恢复默认", AppleAction.Style.Destructive) {
                    store.resetDolls()
                    resetting = false
                    restored = true
                },
            ),
            onDismiss = { resetting = false },
        )
    }
    if (restored) {
        AppleDialog(
            title = "已恢复默认娃娃！",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { restored = false }),
            onDismiss = { restored = false },
        )
    }
}
