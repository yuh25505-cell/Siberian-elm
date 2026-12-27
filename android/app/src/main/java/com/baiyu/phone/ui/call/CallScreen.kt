package com.baiyu.phone.ui.call

import android.Manifest
import android.graphics.Bitmap
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.domain.call.CallController
import com.baiyu.phone.domain.call.CallLine
import com.baiyu.phone.domain.call.CallState
import com.baiyu.phone.domain.call.CameraShot
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.AppleInputDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val Gray = Color(0xFF8E8E93)
private val Blue = Color(0xFF007AFF)
private val Red = Color(0xFFFF3B30)

/**
 * 通话中的整屏页面。
 * 文字版：上面是参与的人，中间是通话里每一句话，下面是控制按钮。
 * 可视化版（单聊并且角色设置里打开了）：整屏是对方画面，右上角小窗是我的画面（点小窗互换大小），话显示在画面下方。
 * 按返回键只是缩小成浮窗，不会挂断。
 */
@Composable
fun CallScreen(s: CallState, chat: CharacterEntity?, byId: Map<String, CharacterEntity>, calls: CallController) {
    val visual = !s.group && chat?.visualCall == true
    val context = LocalContext.current.applicationContext
    var typing by remember { mutableStateOf(false) }
    var swapped by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf(false) }
    var cameraFailed by remember { mutableStateOf(false) }
    var front by remember { mutableStateOf(true) }
    val preview = remember { arrayOfNulls<TextureView>(1) }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        camera = it
        if (!it) cameraFailed = true
    }
    val wantCamera = visual &&
        KkStore.get(context).monitors.value["voice"]?.optJSONObject("camera")?.optBoolean(s.cid) == true
    LaunchedEffect(s.cid, wantCamera) {
        if (wantCamera) askCamera.launch(Manifest.permission.CAMERA) else camera = false
    }
    DisposableEffect(camera) {
        CameraShot.take = if (camera) shooter(File(context.cacheDir, "call_frame.jpg"), preview) else null
        onDispose { CameraShot.take = null }
    }
    val timer = rememberTimer(s.startedAt)
    val textColor = if (visual) Color.White else MaterialTheme.colorScheme.onBackground
    BackHandler { calls.setMinimized(true) }

    Surface(
        modifier = Modifier.fillMaxSize().pointerInput(Unit) {},
        color = MaterialTheme.colorScheme.background
    ) {
        Box(Modifier.fillMaxSize()) {
            if (visual) {
                val main = if (swapped) chat?.userCallImage.orEmpty() else chat?.charCallImage.orEmpty()
                if (swapped && camera) {
                    CameraView(front, Modifier.fillMaxSize()) { preview[0] = it }
                } else {
                    CallImage(main, if (swapped) "我" else s.title, Modifier.fillMaxSize())
                }
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
            }
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    TextButton(onClick = { calls.setMinimized(true) }, modifier = Modifier.align(Alignment.CenterStart)) {
                        Text("缩小", fontSize = 16.sp, color = if (visual) Color.White else Blue)
                    }
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                        Text(timer, fontSize = 13.sp, color = if (visual) Color.White else Gray)
                    }
                }
                if (visual) {
                    Row(Modifier.fillMaxWidth().padding(end = 16.dp), horizontalArrangement = Arrangement.End) {
                        val pip = if (swapped) chat?.charCallImage.orEmpty() else chat?.userCallImage.orEmpty()
                        val pipModifier = Modifier.size(width = 96.dp, height = 128.dp)
                            .clip(RoundedCornerShape(12.dp)).clickable { swapped = !swapped }
                        if (!swapped && camera) {
                            CameraView(front, pipModifier) { preview[0] = it }
                        } else {
                            CallImage(pip, if (swapped) s.title else "我", pipModifier)
                        }
                    }
                    if (camera) {
                        Row(Modifier.fillMaxWidth().padding(end = 8.dp), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { front = !front }) { Text("翻转", color = Color.White) }
                        }
                    }
                } else {
                    PeopleRow(s, byId)
                }
                Feed(s, visual, Modifier.weight(1f))
                Controls(s, onSpeak = { typing = true }, calls = calls)
            }
        }
    }
    if (typing) {
        AppleInputDialog(
            title = "你说",
            initial = "",
            confirmText = "发送",
            multiline = true,
            onConfirm = { calls.speak(it); typing = false },
            onDismiss = { typing = false }
        )
    }
    if (cameraFailed) {
        AppleDialog(
            title = "无法启动摄像头，已切换回图片模式。",
            onDismiss = { cameraFailed = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { cameraFailed = false })
        )
    }
}

/** 截下当前摄像头画面存成图片。 */
private fun shooter(file: File, preview: Array<TextureView?>): suspend () -> String? = {
    val bitmap = withContext(Dispatchers.Main) { preview[0]?.takeIf { it.isAvailable }?.getBitmap(480, 640) }
    if (bitmap == null) {
        null
    } else {
        withContext(Dispatchers.IO) {
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 70, it) }
            file.path
        }
    }
}

/** 一张画面图；没设图就显示头像占位。 */
@Composable
private fun CallImage(path: String, name: String, modifier: Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        if (path.isNotBlank()) {
            AsyncImage(File(path), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Avatar("", name, 72.dp)
        }
    }
}

@Composable
private fun PeopleRow(s: CallState, byId: Map<String, CharacterEntity>) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
    ) {
        if (s.userIn) PersonCell("我", "")
        s.people.forEach { PersonCell(it.name, byId[it.id]?.avatarPath.orEmpty()) }
    }
}

@Composable
private fun PersonCell(name: String, avatar: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Avatar(avatar, name, 56.dp)
        Text(name, fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp).widthIn(max = 64.dp))
    }
}

@Composable
private fun Feed(s: CallState, visual: Boolean, modifier: Modifier) {
    val list = rememberLazyListState()
    LaunchedEffect(s.lines.size, s.waiting) {
        val last = s.lines.size + (if (s.waiting || s.lines.isEmpty()) 1 else 0) - 1
        if (last >= 0) list.animateScrollToItem(last)
    }
    LazyColumn(
        state = list,
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(s.lines) { LineBubble(it, visual) }
        if (s.waiting || s.lines.isEmpty()) {
            item {
                Text(
                    text = when {
                        s.waiting && s.lines.isNotEmpty() -> "对方正在说话..."
                        s.group -> "群聊已建立..."
                        else -> "正在接通..."
                    },
                    fontSize = 14.sp,
                    color = if (visual) Color.White else Gray,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun LineBubble(line: CallLine, visual: Boolean) {
    val mine = line.role == "user"
    val bg = when {
        mine -> Blue
        visual -> Color.Black.copy(alpha = 0.5f)
        else -> MaterialTheme.colorScheme.surface
    }
    val fg = when {
        mine || visual -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Text(
            text = line.content,
            color = fg,
            fontSize = 16.sp,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(bg)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun Controls(s: CallState, onSpeak: () -> Unit, calls: CallController) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        RoundButton("重说", Gray, enabled = !s.waiting && s.lines.isNotEmpty(), onClick = calls::reroll)
        if (s.userIn) {
            RoundButton("说话", Blue, enabled = !s.waiting, onClick = onSpeak)
        } else {
            RoundButton("加入", Blue, enabled = !s.waiting, onClick = calls::join)
        }
        RoundButton("挂断", Red, onClick = calls::hangUp)
    }
}
