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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.max
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.BoxWithConstraints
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

    LaunchedEffect(ds.offsets) {
        if (ds.offsets.keys.any { !it.startsWith(OFFSET_PREFIX) }) app.desktop.resetLayout()
    }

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
    val label = if (ds.textColor != 0) Color(ds.textColor) else Color.White
    val dark = isDarkDesktop()
    val haptic = LocalHapticFeedback.current
    val c = DesktopCtx(
        ds = ds,
        editing = editing,
        label = label,
        shadow = !ds.noShadow,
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
            .background(
                template.page?.current()?.let { SolidColor(it) }
                    ?: if (dark) {
                        SolidColor(Color(0xFF111827))
                    } else {
                        Brush.linearGradient(listOf(Color(0xFF6DD5FA), Color(0xFF2980B9)))
                    }
            )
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
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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
                if (page == 0) FirstPage(c, guard(onOpenChats), guard(onOpenWorldBooks), guard(onOpenWeibo), guard(onOpenPhone))
                else SecondPage(c, guard(onOpenTukey), guard(onOpenForum), guard(onOpenTaobao), guard(onOpenDate), guard(onOpenKk), guard(onOpenLovers), guard(onOpenGameHall), soon)
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                repeat(2) { i ->
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (pager.currentPage == i) 0.9f else 0.4f))
                    )
                }
            }

            BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 20.dp), contentAlignment = Alignment.Center) {
                val narrow = maxWidth < 390.dp
                Row(
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(dockColor())
                        .padding(horizontal = if (narrow) 16.dp else 25.dp, vertical = 15.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (narrow) 20.dp else 30.dp)
                ) {
                    Movable("dock.api", c) { AppIcon("api", "API设置", c, guard(onOpenApi)) }
                    Movable("dock.studio", c) { AppIcon("studio", "lrq小剧场", c, guard(onOpenStudio)) }
                    Movable("dock.font", c) { AppIcon("font", "字体", c, guard(onOpenFonts)) }
                    Movable("dock.look", c) { AppIcon("look", "外观设置", c, guard(onOpenAppearance)) }
                }
            }
        }
        DecorLayer(template.decors.filter { it.above })

        if (editing) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Pill("重置布局", Color(0xFFFF3B30).copy(alpha = 0.9f), Color.White, FontWeight.Bold) { resetAsk = true }
                Box(Modifier.size(10.dp))
                Pill("完成", Color.White.copy(alpha = 0.9f), Color(0xFF007BFF), FontWeight.ExtraBold) { editing = false }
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
private fun Pill(text: String, background: Color, color: Color, weight: FontWeight, onClick: () -> Unit) {
    Text(
        text = text,
        color = color,
        fontSize = 15.sp,
        fontWeight = weight,
        modifier = Modifier
            .shadow(6.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 7.dp)
    )
}

/** 第一页：资料卡，下面左边两个并排的小组件，右边两行两列应用。 */
@Composable
private fun FirstPage(
    c: DesktopCtx,
    onOpenChats: () -> Unit,
    onOpenWorldBooks: () -> Unit,
    onOpenWeibo: () -> Unit,
    onOpenPhone: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState(), enabled = !c.editing)
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Movable("profile", c) { ProfileCard(c) }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Movable("w1", c, Modifier.weight(1f)) {
                    CircleWidget("w1", "https://i.postimg.cc/qRqpK5kP/anime-avatar.jpg", c, Modifier.fillMaxWidth())
                }
                Movable("w2", c, Modifier.weight(1f)) {
                    CircleWidget("w2", "https://i.postimg.cc/k495F4W5/profile-banner.jpg", c, Modifier.fillMaxWidth())
                }
            }
            Column(Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(25.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Movable("app.qq", c) { AppIcon("qq", "QQ", c, onOpenChats) }
                    Movable("app.book", c) { AppIcon("book", "世界书", c, onOpenWorldBooks) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Movable("app.phone", c) { AppIcon("phone", "查手机", c, onOpenPhone) }
                    Movable("app.weibo", c) { AppIcon("weibo", "微博", c, onOpenWeibo) }
                }
            }
        }
    }
}

/** 第二页：和网页版一样按固定位置摆放；屏幕太矮时可以上下滚。 */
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
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val height = max(maxHeight, 600.dp)
        val width = maxWidth - 40.dp
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState(), enabled = !c.editing)) {
            Box(Modifier.fillMaxWidth().height(height).padding(horizontal = 20.dp)) {
                // 左上角小组件：中心在内容区 25% 处
                Movable("p2", c, Modifier.offset(x = max(width * 0.25f - 75.dp, 0.dp), y = 50.dp)) { SecondPageWidget(c) }
                // 右上角两行两列
                Column(
                    Modifier.align(Alignment.TopEnd).padding(top = 50.dp, end = 10.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(30.dp)) {
                        Movable("app.forum", c) { AppIcon("forum", "圈子", c, onOpenForum) }
                        Movable("app.love", c) { AppIcon("love", "情侣空间", c, onOpenLovers) }
                    }
                    Row(Modifier.padding(top = 19.dp), horizontalArrangement = Arrangement.spacedBy(30.dp)) {
                        Movable("app.game", c) { AppIcon("game", "游戏大厅", c, onOpenGameHall) }
                        Movable("app.x", c) { AppIcon("x", "X社交", c, soon("X社交")) }
                    }
                }
                // 中间的音乐组件
                val musicWidth = min(width * 0.92f, 400.dp)
                Movable(
                    "music", c,
                    Modifier.offset(x = width * 0.53f - musicWidth / 2, y = height * 0.53f - 95.dp).width(musicWidth)
                ) { MusicWidget(c) }
                // 左下角四个应用
                Box(Modifier.align(Alignment.BottomStart).padding(start = 15.dp, bottom = 105.dp)) {
                    Movable("app.taobao", c) { AppIcon("taobao", "桃宝", c, onOpenTaobao) }
                }
                Box(Modifier.align(Alignment.BottomStart).padding(start = 100.dp, bottom = 105.dp)) {
                    Movable("app.date", c) { AppIcon("date", "约会大作战", c, onOpenDate) }
                }
                Box(Modifier.align(Alignment.BottomStart).padding(start = 15.dp, bottom = 15.dp)) {
                    Movable("app.tutu", c) { AppIcon("tutu", "兔兔记账", c, onOpenTukey) }
                }
                Box(Modifier.align(Alignment.BottomStart).padding(start = 100.dp, bottom = 15.dp)) {
                    Movable("app.kk", c) { AppIcon("kk", "kk查岗", c, onOpenKk) }
                }
                // 右下角月份组件
                Movable("note", c, Modifier.align(Alignment.BottomEnd).padding(bottom = 30.dp).width(width * 0.45f)) {
                    NoteWidget(c, Modifier.fillMaxWidth())
                }
            }
        }
    }
}
