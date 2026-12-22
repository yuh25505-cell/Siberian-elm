package com.baiyu.phone.ui.look

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.FramedAvatar
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val FRAME_URL = Regex("url:\\s*\"(https?://[^\"]+)\"")

/** 挑头像框：上面是大预览，中间切换“内置 / 我的”，下面是网格。长按自己上传的可以删除。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FramePickerDialog(
    avatar: String,
    name: String,
    current: String,
    onDone: (String) -> Unit,
    onCancel: () -> Unit
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = LookStore.get(app)
    val looks by store.value.collectAsStateWithLifecycle()
    val builtin by produceState(emptyList<String>()) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val text = app.assets.open("avatar-frames.js").bufferedReader().use { it.readText() }
                FRAME_URL.findAll(text).map { it.groupValues[1] }.distinct().toList()
            }.getOrDefault(emptyList())
        }
    }
    var chosen by remember { mutableStateOf(current) }
    var mine by remember { mutableStateOf(current.isNotBlank() && !current.startsWith("http")) }
    var deleting by remember { mutableStateOf<String?>(null) }
    val uploader = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val paths = uris.mapNotNull { app.avatars.saveFromUri(it) }
        if (paths.isNotEmpty()) store.addFrames(paths)
    }
    val list = listOf("") + if (mine) looks.frames else builtin

    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                ScreenTopBar(
                    title = "头像框",
                    leading = { TextButton(onClick = onCancel) { Text("取消", fontSize = 17.sp) } },
                    trailing = {
                        TextButton(onClick = { onDone(chosen) }) {
                            Text("保存", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
                Box(Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                    FramedAvatar(avatar, name, 112.dp, chosen)
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(2.dp)
                ) {
                    Segment("内置", !mine, Modifier.weight(1f)) { mine = false }
                    Segment("我的", mine, Modifier.weight(1f)) { mine = true }
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(76.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(list, key = { it }) { frame ->
                        Box(
                            Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(
                                    2.dp,
                                    if (chosen == frame) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    RoundedCornerShape(16.dp)
                                )
                                .combinedClickable(
                                    onClick = { chosen = frame },
                                    onLongClick = { if (mine && frame.isNotBlank()) deleting = frame }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (frame.isBlank()) {
                                Text("无", fontSize = 17.sp)
                            } else {
                                FramedAvatar(avatar, name, 52.dp, frame)
                            }
                        }
                    }
                }
                if (mine) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(16.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable { uploader.launch("image/*") }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("上传头像框", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    deleting?.let { path ->
        AppleDialog(
            title = "删除头像框？",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    if (chosen == path) chosen = ""
                    store.removeFrame(path)
                    deleting = null
                }
            )
        )
    }
}

@Composable
private fun Segment(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}
