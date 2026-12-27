package com.baiyu.phone.ui.call

import android.Manifest
import android.graphics.Bitmap
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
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
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val Glass = Color.White.copy(alpha = 0.2f)

/**
 * 通话中的整屏页面，和网页版一样一直是深色。
 * 文字版：计时、参与人头像、通话内容框、底部圆按钮。
 * 可视化版（单聊并且角色设置里打开了）：整屏是对方画面，右上角小窗是我的画面（点小窗互换）。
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
    BackHandler { calls.setMinimized(true) }
    WhiteStatusIcons()

    Box(Modifier.fillMaxSize().background(CallBg).pointerInput(Unit) {}) {
        if (visual) {
            val main = if (swapped) chat?.userCallImage.orEmpty() else chat?.charCallImage.orEmpty()
            if (swapped && camera) {
                CameraView(front, Modifier.fillMaxSize()) { preview[0] = it }
            } else {
                CallImage(main, Modifier.fillMaxSize())
            }
        }
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                CallCircle(
                    CallIcon.SHRINK, "缩小", Color.Black.copy(alpha = 0.4f),
                    Modifier.align(Alignment.CenterStart).border(1.dp, Glass, CircleShape),
                    size = 40.dp, iconSize = 24.dp
                ) { calls.setMinimized(true) }
                Text(timer, fontSize = 16.sp, color = Color.White, modifier = Modifier.align(Alignment.Center))
            }
            if (visual) {
                Row(Modifier.fillMaxWidth().padding(end = 15.dp), horizontalArrangement = Arrangement.End) {
                    val pip = if (swapped) chat?.charCallImage.orEmpty() else chat?.userCallImage.orEmpty()
                    val shape = RoundedCornerShape(10.dp)
                    val pipModifier = Modifier.size(width = 100.dp, height = 178.dp)
                        .clip(shape).border(2.dp, Color.White.copy(alpha = 0.3f), shape).clickable { swapped = !swapped }
                    if (!swapped && camera) {
                        CameraView(front, pipModifier) { preview[0] = it }
                    } else {
                        CallImage(pip, pipModifier)
                    }
                }
                Feed(s, true, Modifier.weight(1f).fillMaxWidth())
            } else {
                PeopleRow(s, byId)
                Feed(
                    s, false,
                    Modifier.weight(1f).fillMaxWidth().padding(start = 15.dp, end = 15.dp, bottom = 15.dp)
                        .clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.08f))
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.3f), Color.Black.copy(alpha = 0.7f)))
                    )
                    .navigationBarsPadding()
                    .padding(20.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                CallCircle(
                    CallIcon.REROLL, "重新生成", Glass,
                    enabled = !s.waiting && s.lines.isNotEmpty(), onClick = calls::reroll
                )
                if (camera) CallCircle(CallIcon.CAMERA, "翻转摄像头", Glass) { front = !front }
                if (s.userIn) {
                    CallCircle(
                        CallIcon.SPEAK, "说话", Glass, iconSize = 38.dp, enabled = !s.waiting, fill = true
                    ) { typing = true }
                }
                CallCircle(CallIcon.HANG_UP, "挂断", CallRed, onClick = calls::hangUp)
                if (!s.userIn) {
                    CallCircle(CallIcon.JOIN, "加入", Color(0xFF007BFF), enabled = !s.waiting, onClick = calls::join)
                }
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

/** 一张画面图；没设图就是黑底。 */
@Composable
private fun CallImage(path: String, modifier: Modifier) {
    Box(modifier.background(Color.Black)) {
        if (path.isNotBlank()) {
            AsyncImage(File(path), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
private fun PeopleRow(s: CallState, byId: Map<String, CharacterEntity>) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally)
    ) {
        if (s.userIn) PersonCell("我", "")
        s.people.forEach { PersonCell(it.name, byId[it.id]?.avatarPath.orEmpty()) }
    }
}

@Composable
private fun PersonCell(name: String, avatar: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.border(3.dp, Glass, CircleShape).padding(3.dp)) { Avatar(avatar, name, 74.dp) }
        Text(name, fontSize = 13.sp, color = CallSub, maxLines = 1, modifier = Modifier.padding(top = 8.dp).widthIn(max = 80.dp))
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
        modifier = modifier,
        contentPadding = PaddingValues(15.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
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
                    color = CallSub,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun LineBubble(line: CallLine, visual: Boolean) {
    val mine = line.role == "user"
    val shape = RoundedCornerShape(if (visual) 18.dp else 12.dp)
    val bg = when {
        visual && mine -> Color(0xFF28A046).copy(alpha = 0.3f)
        visual -> Color.Black.copy(alpha = 0.3f)
        mine -> CallGreen
        else -> Color.White.copy(alpha = 0.15f)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Text(
            text = line.content,
            color = Color.White,
            fontSize = 16.sp,
            style = if (visual) TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.9f), blurRadius = 4f)) else TextStyle.Default,
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(shape)
                .background(bg)
                .then(if (visual) Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), shape) else Modifier)
                .padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}
