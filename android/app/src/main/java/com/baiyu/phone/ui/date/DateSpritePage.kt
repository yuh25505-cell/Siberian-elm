package com.baiyu.phone.ui.date

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.date.DateSprite
import com.baiyu.phone.data.date.DateSpriteGroup
import com.baiyu.phone.data.date.DateStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.phone.rememberPhoneImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/** 立绘要保留透明背景，所以存成 WEBP，不能存成 JPEG。 */
@Suppress("DEPRECATION")
private suspend fun readSprite(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, size) }
        var sample = 1
        while (maxOf(size.outWidth, size.outHeight) / sample > 1200) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        val out = ByteArrayOutputStream()
        bitmap!!.compress(Bitmap.CompressFormat.WEBP, 85, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()
}

/** 约会画面里的立绘，位置算法和网页版一样。 */
@Composable
internal fun DateSpriteLayer(sprite: DateSprite) {
    val bytes = rememberPhoneImage(sprite.image) ?: return
    AsyncImage(
        bytes,
        null,
        Modifier.fillMaxSize().layout { measurable, constraints ->
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val sw = (w * sprite.size / 100f).roundToInt().coerceAtLeast(1)
            val placeable = measurable.measure(Constraints(minWidth = sw, maxWidth = sw))
            layout(w, h) {
                val down = (100 - sprite.y) / 100f
                placeable.place(
                    (w * sprite.x / 100f - sw / 2f).roundToInt(),
                    (h - h * down - placeable.height + placeable.height * down).roundToInt(),
                )
            }
        },
        contentScale = ContentScale.FillWidth,
    )
}

/** 立绘组管理：先是组列表，点进去编辑。 */
@Composable
internal fun DateSpritePage(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val store = remember { DateStore.get(app) }
    val data by store.value.collectAsState()
    var editing by remember { mutableStateOf<DateSpriteGroup?>(null) }

    editing?.let { group ->
        SpriteEditor(group, store) { editing = null }
        return
    }

    BackHandler { onClose() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        DateHeader("立绘组", left = "返回", onLeft = onClose, right = listOf("新建" to { editing = DateSpriteGroup(newId(), "") }))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            data.spriteGroups.forEach { g ->
                Row(
                    Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surface).clickable { editing = g }.padding(18.dp),
                ) {
                    Text(g.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    Text("${g.sprites.size} 张 ›", color = Rose, fontSize = 17.sp)
                }
            }
        }
    }
}

@Composable
private fun SpriteEditor(group: DateSpriteGroup, store: DateStore, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(group.name) }
    val sprites = remember { mutableStateListOf<DateSprite>().apply { addAll(group.sprites) } }
    var pickingFor by remember { mutableStateOf<String?>(null) }
    var incomplete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    fun change(id: String, transform: (DateSprite) -> DateSprite) {
        val i = sprites.indexOfFirst { it.id == id }
        if (i >= 0) sprites[i] = transform(sprites[i])
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val id = pickingFor
        if (uri != null && id != null) scope.launch {
            readSprite(app, uri)?.let { image -> change(id) { it.copy(image = image) } }
        }
    }

    BackHandler { onClose() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().imePadding()) {
        DateHeader("编辑立绘组", left = "返回", onLeft = onClose, right = listOf("保存" to {
            if (name.isBlank() || sprites.any { it.description.isBlank() || it.image.isEmpty() }) {
                incomplete = true
            } else {
                store.saveSpriteGroup(DateSpriteGroup(group.id, name.trim(), sprites.map { it.copy(description = it.description.trim()) }))
                onClose()
            }
        }))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            SpriteInput(name, "组名称") { name = it }
            sprites.forEach { s ->
                key(s.id) {
                    Column(
                        Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surface).padding(14.dp),
                    ) {
                        val bytes = rememberPhoneImage(s.image)
                        Box(
                            Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    pickingFor = s.id
                                    picker.launch("image/*")
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (bytes != null) AsyncImage(bytes, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            else Text("选择图片", color = Rose, fontSize = 17.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        SpriteInput(s.description, "描述") { text -> change(s.id) { it.copy(description = text) } }
                        SpriteSlider("左右", s.x, 0f..100f) { v -> change(s.id) { it.copy(x = v) } }
                        SpriteSlider("上下", s.y, 0f..100f) { v -> change(s.id) { it.copy(y = v) } }
                        SpriteSlider("大小", s.size, 10f..150f) { v -> change(s.id) { it.copy(size = v) } }
                        Text(
                            "删除这张",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 15.sp,
                            modifier = Modifier.clickable { sprites.removeAll { it.id == s.id } }.padding(top = 6.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            DateButton("添加立绘", filled = false) { sprites.add(DateSprite(newId())) }
            Spacer(Modifier.height(10.dp))
            DateButton("删除整个立绘组", filled = false) { deleting = true }
        }
    }
    if (incomplete) AppleDialog(
        title = "请填好组名称、每张图片和描述",
        actions = listOf(AppleAction("好", AppleAction.Style.Bold) { incomplete = false }),
        onDismiss = { incomplete = false },
    )
    if (deleting) AppleDialog(
        title = "删除整个立绘组？",
        actions = listOf(
            AppleAction("取消") { deleting = false },
            AppleAction("删除", AppleAction.Style.Destructive) {
                deleting = false
                store.deleteSpriteGroup(group.id)
                onClose()
            },
        ),
        onDismiss = { deleting = false },
    )
}

@Composable
private fun SpriteInput(value: String, hint: String, onChange: (String) -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp),
    ) {
        if (value.isEmpty()) Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
            cursorBrush = SolidColor(Rose),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SpriteSlider(label: String, value: Int, range: ClosedFloatingPointRange<Float>, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Rose, activeTrackColor = Rose),
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
        )
        Text("$value%", color = Rose, fontSize = 14.sp)
    }
}
