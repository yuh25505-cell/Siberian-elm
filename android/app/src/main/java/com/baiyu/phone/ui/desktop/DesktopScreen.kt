package com.baiyu.phone.ui.desktop

import com.baiyu.phone.ui.chat.rememberPageTemplate
import com.baiyu.phone.ui.chat.current
import com.baiyu.phone.ui.chat.DecorLayer
import com.baiyu.phone.domain.template.TemplatePage
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.look.FramePickerDialog
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import java.io.File

/**
 * 桌面：两页（左右滑），底部一排常用应用，页面小圆点。
 * 连续点三下屏幕任意位置进入编辑状态：小组件和图标都可以拖动，点“完成”保存位置，“重置布局”回到初始位置。
 * 还没迁移过来的应用，点开会提示“还在迁移中”。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesktopScreen(
    onOpenChats: () -> Unit,
    onOpenWorldBooks: () -> Unit,
    onOpenApi: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenFonts: () -> Unit,
    onOpenTukey: () -> Unit,
    onOpenWeibo: () -> Unit,
    onOpenForum: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenTaobao: () -> Unit,
    onOpenDate: () -> Unit,
    onOpenKk: () -> Unit,
    onOpenLovers: () -> Unit,
    onOpenGameHall: () -> Unit,
    onOpenPhone: () -> Unit
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val ds by app.desktop.value.collectAsStateWithLifecycle()

    var editing by remember { mutableStateOf(false) }
    var textEdit by remember { mutableStateOf<Pair<String, String>?>(null) }
    var imageKey by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<String?>(null) }
    var resetAsk by remember { mutableStateOf(false) }
    var avatarMenu by remember { mutableStateOf(false) }
    var framePicking by remember { mutableStateOf(false) }
    val lookStore = LookStore.get(app)
    val looks by lookStore.value.collectAsStateWithLifecycle()
    val profileFrame = looks.picks[LookStore.DESKTOP_FRAME].orEmpty()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val key = imageKey
        imageKey = null
        if (uri != null && key != null) {
            app.avatars.saveFromUri(uri)?.let { app.desktop.setImage(key, it) }
        }
    }

    val hasWallpaper = ds.wallpaper.isNotBlank()
    val label = when {
        ds.textColor != 0 -> Color(ds.textColor)
        hasWallpaper -> Color.White
        else -> MaterialTheme.colorScheme.onBackground
    }
    val c = DesktopCtx(
        ds = ds,
        editing = editing,
        label = label,
        shadow = hasWallpaper && !ds.noShadow,
        profileFrame = profileFrame,
        onText = { key, cur -> if (!editing) textEdit = key to cur },
        onImage = { key ->
            if (!editing) {
                if (key == "profile.avatar") {
                    avatarMenu = true
                } else {
                    imageKey = key
                    picker.launch("image/*")
                }
            }
        },
        onMoved = { key, x, y -> app.desktop.setOffset(key, x, y) }
    )
    val guard: (() -> Unit) -> () -> Unit = { f -> { if (!editing) f() } }
    val soon: (String) -> () -> Unit = { name -> guard { pending = name } }

    val pager = rememberPagerState { 2 }
    val template = rememberPageTemplate(TemplatePage.DESKTOP)

    Box(
        Modifier
            .fillMaxSize()
            .background(template.page?.current() ?: MaterialTheme.colorScheme.background)
            .pointerInput(editing) {
                if (editing) return@pointerInput
                var count = 0
                var first = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val up = waitForUpOrCancellation(PointerEventPass.Initial)
                    if (up != null && (up.position - down.position).getDistance() < 24f) {
                        val now = System.currentTimeMillis()
                        if (count == 0 || now - first > 500) {
                            first = now
                            count = 1
                        } else {
                            count++
                        }
                        if (count >= 3) {
                            count = 0
                            editing = true
                        }
                    }
                }
            }
    ) {
        if (hasWallpaper) {
            AsyncImage(
                model = File(ds.wallpaper),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        DecorLayer(template.decors.filter { !it.above })

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            HorizontalPager(
                state = pager,
                userScrollEnabled = !editing,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState(), enabled = !editing)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    if (page == 0) FirstPage(c, guard(onOpenChats), guard(onOpenWorldBooks), guard(onOpenWeibo), guard(onOpenPhone))
                    else SecondPage(c, guard(onOpenTukey), guard(onOpenForum), guard(onOpenTaobao), guard(onOpenDate), guard(onOpenKk), guard(onOpenLovers), guard(onOpenGameHall), soon)
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(2) { i ->
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(label.copy(alpha = if (pager.currentPage == i) 0.95f else 0.35f))
                    )
                }
            }

            Row(
                Modifier
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(dockColor())
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Movable("dock.api", c) { AppIcon("api", "API设置", "🔑", Color(0xFF5E5CE6), c, guard(onOpenApi)) }
                Movable("dock.studio", c) { AppIcon("studio", "lrq小剧场", "🎬", Color(0xFFFF9F0A), c, guard(onOpenStudio)) }
                Movable("dock.font", c) { AppIcon("font", "字体", "Aa", Color(0xFF30B0C7), c, guard(onOpenFonts)) }
                Movable("dock.look", c) { AppIcon("look", "外观设置", "🎨", Color(0xFFFF375F), c, guard(onOpenAppearance)) }
            }
        }
        DecorLayer(template.decors.filter { it.above })

        if (editing) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Pill("重置布局", Color(0xFFFF3B30)) { resetAsk = true }
                Box(Modifier.size(8.dp))
                Pill("完成", Color(0xFF007AFF)) { editing = false }
            }
        }
    }

    if (avatarMenu) {
        AppleDialog(
            title = "头像",
            actions = listOf(
                AppleAction("更换头像") {
                    avatarMenu = false
                    imageKey = "profile.avatar"
                    picker.launch("image/*")
                },
                AppleAction("头像框") {
                    avatarMenu = false
                    framePicking = true
                },
                AppleAction("取消", AppleAction.Style.Bold) { avatarMenu = false }
            ),
            onDismiss = { avatarMenu = false }
        )
    }
    if (framePicking) {
        FramePickerDialog(
            avatar = ds.images["profile.avatar"].orEmpty(),
            name = ds.texts["profile.name"] ?: "我",
            current = profileFrame,
            onDone = {
                lookStore.pick(LookStore.DESKTOP_FRAME, it)
                framePicking = false
            },
            onCancel = { framePicking = false }
        )
    }
    textEdit?.let { (key, cur) ->
        AppleInputDialog(
            title = "编辑文字",
            initial = cur,
            confirmText = "确定",
            onConfirm = {
                app.desktop.setText(key, it.trim())
                textEdit = null
            },
            onDismiss = { textEdit = null }
        )
    }
    pending?.let { name ->
        AppleDialog(
            title = name,
            message = "这个应用还在迁移中",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { pending = null }),
            onDismiss = { pending = null }
        )
    }
    if (resetAsk) {
        AppleDialog(
            title = "重置布局",
            message = "所有拖动过的位置会回到初始位置",
            actions = listOf(
                AppleAction("取消") { resetAsk = false },
                AppleAction("重置", AppleAction.Style.Destructive) {
                    app.desktop.resetLayout()
                    resetAsk = false
                }
            ),
            onDismiss = { resetAsk = false }
        )
    }
}

@Composable
private fun Pill(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

@Composable
private fun FirstPage(
    c: DesktopCtx,
    onOpenChats: () -> Unit,
    onOpenWorldBooks: () -> Unit,
    onOpenWeibo: () -> Unit,
    onOpenPhone: () -> Unit
) {
    Movable("profile", c) { ProfileCard(c) }
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Movable("w1", c) { CircleWidget("w1", c) }
            Movable("w2", c) { CircleWidget("w2", c) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Movable("app.qq", c) { AppIcon("qq", "QQ", "💬", Color(0xFF12B7F5), c, onOpenChats) }
                Movable("app.book", c) { AppIcon("book", "世界书", "📖", Color(0xFFFF9500), c, onOpenWorldBooks) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Movable("app.phone", c) { AppIcon("phone", "查手机", "📱", Color(0xFF34C759), c, onOpenPhone) }
                Movable("app.weibo", c) { AppIcon("weibo", "微博", "🌐", Color(0xFFE6162D), c, onOpenWeibo) }
            }
        }
    }
}

@Composable
private fun SecondPage(
    c: DesktopCtx,
    onOpenTukey: () -> Unit,
    onOpenForum: () -> Unit,
    onOpenTaobao: () -> Unit,
    onOpenDate: () -> Unit,
    onOpenKk: () -> Unit,
    onOpenLovers: () -> Unit,
    onOpenGameHall: () -> Unit,
    soon: (String) -> () -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Movable("p2", c) { SecondPageWidget(c) }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Movable("app.forum", c) { AppIcon("forum", "圈子", "🟢", Color(0xFF2E9E5B), c, onOpenForum) }
                Movable("app.love", c) { AppIcon("love", "情侣空间", "💞", Color(0xFFFF6482), c, onOpenLovers) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Movable("app.x", c) { AppIcon("x", "X社交", "✖️", Color(0xFF111111), c, soon("X社交")) }
                Movable("app.game", c) { AppIcon("game", "游戏大厅", "🎮", Color(0xFF8E5CF6), c, onOpenGameHall) }
            }
        }
    }
    Box(Modifier.padding(top = 14.dp)) { Movable("music", c) { MusicWidget(c) } }
    Box(Modifier.padding(top = 14.dp)) { Movable("note", c) { NoteWidget(c) } }
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Movable("app.taobao", c) { AppIcon("taobao", "桃宝", "🍑", Color(0xFFFF6A00), c, onOpenTaobao) }
        Movable("app.date", c) { AppIcon("date", "约会大作战", "💘", Color(0xFFAF52DE), c, onOpenDate) }
        Movable("app.kk", c) { AppIcon("kk", "kk查岗", "🐱", Color(0xFFFF9FB5), c, onOpenKk) }
        Movable("app.tutu", c) { AppIcon("tutu", "兔兔记账", "🐰", Color(0xFF64D2FF), c, onOpenTukey) }
    }
}
