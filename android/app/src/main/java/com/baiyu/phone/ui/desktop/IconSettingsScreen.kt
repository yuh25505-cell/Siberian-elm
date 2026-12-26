package com.baiyu.phone.ui.desktop

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlinx.coroutines.launch
import java.io.File

private data class IconDef(val id: String, val label: String, val glyph: String, val tint: Color)

private val ICONS = listOf(
    IconDef("qq", "QQ", "💬", Color(0xFF12B7F5)),
    IconDef("book", "世界书", "📖", Color(0xFFFF9500)),
    IconDef("phone", "查手机", "📱", Color(0xFF34C759)),
    IconDef("weibo", "微博", "🌐", Color(0xFFE6162D)),
    IconDef("forum", "圈子", "🟢", Color(0xFF2E9E5B)),
    IconDef("love", "情侣空间", "💞", Color(0xFFFF6482)),
    IconDef("x", "X社交", "✖️", Color(0xFF111111)),
    IconDef("game", "游戏大厅", "🎮", Color(0xFF8E5CF6)),
    IconDef("taobao", "桃宝", "🍑", Color(0xFFFF6A00)),
    IconDef("date", "约会大作战", "💘", Color(0xFFAF52DE)),
    IconDef("kk", "kk查岗", "🐱", Color(0xFFFF9FB5)),
    IconDef("tutu", "兔兔记账", "🐰", Color(0xFF64D2FF)),
    IconDef("api", "API设置", "🔑", Color(0xFF5E5CE6)),
    IconDef("studio", "lrq小剧场", "🎬", Color(0xFFFF9F0A)),
    IconDef("font", "字体", "Aa", Color(0xFF30B0C7)),
    IconDef("look", "外观设置", "🎨", Color(0xFFFF375F))
)

/** 自定义图标：每个应用图标可以换成自己的图（相册或网址），也能恢复默认。 */
@Composable
fun IconSettingsScreen() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val ds by app.desktop.value.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf<IconDef?>(null) }
    var urlFor by remember { mutableStateOf<IconDef?>(null) }
    var nameFor by remember { mutableStateOf<IconDef?>(null) }
    var pickFor by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val key = pickFor
        pickFor = null
        if (uri != null && key != null) {
            val path = app.avatars.saveFromUri(uri)
            if (path != null) app.desktop.setImage(key, path) else message = "读取失败"
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        ScreenTopBar(title = "图标与名称")
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            GroupedList {
                ICONS.forEachIndexed { i, def ->
                    if (i > 0) RowDivider()
                    val shown = ds.texts["name-${def.id}"]?.takeIf { it.isNotBlank() } ?: def.label
                    IconRow(def.copy(label = shown), ds.images["icon-${def.id}"].orEmpty()) {
                        if (!busy) target = def
                    }
                }
            }
            GroupedList {
                GroupedActionRow("恢复默认名称", destructive = true) { resetting = true }
            }
        }
    }

    if (resetting) {
        AppleDialog(
            title = "恢复默认名称",
            message = "确定要将所有应用的名称恢复为默认吗？",
            actions = listOf(
                AppleAction("取消") { resetting = false },
                AppleAction("恢复", AppleAction.Style.Destructive) {
                    ICONS.forEach { app.desktop.setText("name-${it.id}", "") }
                    resetting = false
                }
            ),
            onDismiss = { resetting = false }
        )
    }

    target?.let { def ->
        val key = "icon-${def.id}"
        val has = ds.images[key].orEmpty().isNotBlank()
        val actions = buildList {
            add(AppleAction("本地上传") {
                pickFor = key
                target = null
                picker.launch("image/*")
            })
            add(AppleAction("网址上传") {
                urlFor = def
                target = null
            })
            if (has) {
                add(AppleAction("恢复默认", AppleAction.Style.Destructive) {
                    app.desktop.clearImage(key)
                    target = null
                })
            }
            add(AppleAction("修改名称") {
                nameFor = def
                target = null
            })
            if (!ds.texts["name-${def.id}"].isNullOrBlank()) {
                add(AppleAction("恢复默认名字") {
                    app.desktop.setText("name-${def.id}", "")
                    target = null
                })
            }
            add(AppleAction("取消") { target = null })
        }
        AppleDialog(
            title = ds.texts["name-${def.id}"]?.takeIf { it.isNotBlank() } ?: def.label,
            actions = actions,
            onDismiss = { target = null }
        )
    }

    nameFor?.let { def ->
        AppleInputDialog(
            title = "应用名称",
            initial = ds.texts["name-${def.id}"]?.takeIf { it.isNotBlank() } ?: def.label,
            confirmText = "保存",
            onConfirm = {
                app.desktop.setText("name-${def.id}", it.trim())
                nameFor = null
            },
            onDismiss = { nameFor = null }
        )
    }

    urlFor?.let { def ->
        AppleInputDialog(
            title = "图片网址",
            initial = "",
            confirmText = "确定",
            onConfirm = { url ->
                urlFor = null
                busy = true
                scope.launch {
                    val err = app.desktop.setImageFromUrl("icon-${def.id}", url.trim())
                    busy = false
                    if (err != null) message = err
                }
            },
            onDismiss = { urlFor = null }
        )
    }

    message?.let { text ->
        AppleDialog(
            title = text,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }),
            onDismiss = { message = null }
        )
    }
}

@Composable
private fun IconRow(def: IconDef, path: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(def.tint),
            contentAlignment = Alignment.Center
        ) {
            if (path.isNotBlank()) {
                AsyncImage(
                    model = File(path),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                Text(def.glyph, fontSize = 20.sp)
            }
        }
        Text(
            text = def.label,
            fontSize = 17.sp,
            modifier = Modifier.weight(1f).padding(start = 12.dp)
        )
        Text(
            text = "更换  ›",
            fontSize = 17.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
