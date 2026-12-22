package com.baiyu.phone.ui.phone

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.domain.phone.PhoneLook
import com.baiyu.phone.domain.phone.objects
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.kk.KkViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private enum class Slot(val title: String, val field: String, val widget: Boolean) {
    HOME("主屏幕壁纸", "wallpaper", false),
    APP("应用内壁纸", "appWallpaper", false),
    TOP("左上角小组件", "widget1", true),
    BOTTOM("右下角小组件", "widget2", true),
}

private fun read(data: JSONObject, s: Slot): String =
    if (s.widget) data.optJSONObject("widgets")?.optString(s.field).orEmpty() else data.optString(s.field)

/** 手机外观：两张壁纸、两个小组件、外观预设。 */
@Composable
fun PhoneLookPage(vm: KkViewModel, characterId: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val all by vm.store.monitors.collectAsStateWithLifecycle()
    val key = "phone_$characterId"
    val data = all[key] ?: JSONObject()
    val presets = all[PhoneLook.PRESETS]?.optJSONArray("list").objects()

    var menu by remember { mutableStateOf<Slot?>(null) }
    var target by remember { mutableStateOf<Slot?>(null) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var naming by remember { mutableStateOf<Int?>(null) }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var exporting by remember { mutableStateOf<JSONObject?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    fun latest() = vm.store.monitors.value[key] ?: JSONObject()
    fun list() = vm.store.monitors.value[PhoneLook.PRESETS]?.optJSONArray("list").objects()
    fun savePresets(next: List<JSONObject>) = vm.store.putMonitor(PhoneLook.PRESETS, PhoneLook.wrap(next))

    fun write(s: Slot, value: String) {
        val next = JSONObject(latest().toString())
        if (s.widget) {
            val widgets = next.optJSONObject("widgets") ?: JSONObject()
            next.put("widgets", widgets.put(s.field, value))
        } else next.put(s.field, value)
        vm.store.putMonitor(key, next)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val s = target
        if (uri != null && s != null) scope.launch {
            val text = readPhoneImage(context, uri, if (s.widget) 600 else 1600)
            if (text == null) notice = "图片读取失败" else write(s, text)
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val preset = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
                    .getOrNull()?.let { PhoneLook.parse(it) }
            }
            if (preset == null) notice = "导入失败，文件格式不正确" else {
                savePresets(list() + preset)
                notice = "导入成功"
            }
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val preset = exporting
        if (uri != null && preset != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)!!.use { it.write(preset.toString().toByteArray()) }
                }.isSuccess
            }
            notice = if (ok) "导出成功" else "导出失败"
        }
    }

    BackHandler { onClose() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("手机外观", fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("完成", color = MaterialTheme.colorScheme.primary, fontSize = 17.sp, modifier = Modifier.clickable(onClick = onClose).padding(12.dp))
            }
            listOf(listOf(Slot.HOME, Slot.APP) to 0.55f, listOf(Slot.TOP, Slot.BOTTOM) to 1f).forEach { (row, ratio) ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    row.forEach { s ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            val bytes = rememberPhoneImage(read(data, s))
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(22.dp))
                                    .background(MaterialTheme.colorScheme.surface).clickable { menu = s },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (bytes != null) AsyncImage(bytes, s.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                else Text("＋", fontSize = 30.sp, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(s.title, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
            Text("外观预设", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, top = 16.dp))
            GroupedList {
                presets.forEachIndexed { i, p ->
                    GroupedRow(p.optString("name")) { selected = i }
                    RowDivider()
                }
                GroupedActionRow("保存当前外观") { naming = -1 }
                RowDivider()
                GroupedActionRow("导入预设") { importer.launch(arrayOf("*/*")) }
            }
        }
    }

    menu?.let { s ->
        AppleDialog(
            title = s.title,
            actions = listOfNotNull(
                AppleAction("从相册选择") {
                    menu = null
                    target = s
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                if (read(data, s).isEmpty()) null else AppleAction("移除图片", AppleAction.Style.Destructive) {
                    menu = null
                    write(s, "")
                },
                AppleAction("取消", AppleAction.Style.Bold) { menu = null },
            ),
            onDismiss = { menu = null },
        )
    }

    selected?.let { i ->
        val p = presets.getOrNull(i) ?: return@let
        val name = p.optString("name")
        AppleDialog(
            title = name,
            actions = listOf(
                AppleAction("应用") {
                    selected = null
                    vm.store.putMonitor(key, PhoneLook.apply(latest(), p.optJSONObject("data") ?: JSONObject()))
                    notice = "已应用"
                },
                AppleAction("用当前外观更新") {
                    selected = null
                    confirm = "覆盖预设“$name”？" to {
                        savePresets(list().mapIndexed { n, old -> if (n == i) PhoneLook.preset(name, latest()) else old })
                    }
                },
                AppleAction("重命名") {
                    selected = null
                    naming = i
                },
                AppleAction("导出") {
                    selected = null
                    exporting = p
                    exporter.launch("[CharPhone]$name.json")
                },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    selected = null
                    confirm = "删除预设“$name”？" to { savePresets(list().filterIndexed { n, _ -> n != i }) }
                },
                AppleAction("取消", AppleAction.Style.Bold) { selected = null },
            ),
            onDismiss = { selected = null },
        )
    }

    naming?.let { i ->
        AppleInputDialog(
            title = if (i < 0) "保存预设" else "重命名",
            initial = presets.getOrNull(i)?.optString("name").orEmpty(),
            confirmText = "好",
            onConfirm = { text ->
                val name = text.trim()
                if (i < 0) savePresets(list() + PhoneLook.preset(name, latest()))
                else savePresets(list().mapIndexed { n, old -> if (n == i) JSONObject(old.toString()).put("name", name) else old })
                naming = null
            },
            onDismiss = { naming = null },
        )
    }

    confirm?.let { (title, run) ->
        AppleDialog(
            title = title,
            actions = listOf(
                AppleAction("取消") { confirm = null },
                AppleAction("确定", AppleAction.Style.Destructive) {
                    run()
                    confirm = null
                },
            ),
            onDismiss = { confirm = null },
        )
    }

    notice?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null }), onDismiss = { notice = null })
    }
}
