package com.baiyu.phone.ui.phone

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.kk.KkViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/** 桌面“查手机”的独立入口：先选角色，再进他的手机。长按空白处换壁纸。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhoneApp(onClose: () -> Unit) {
    val vm: KkViewModel = viewModel(key = "phone")
    val context = LocalContext.current
    val app = context.applicationContext as BaiyuApp
    val characters by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val all by vm.store.monitors.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }
    // 和手机内容放在同一处，会跟着备份一起导出和覆盖导入
    val key = vm.who?.let { "phone_${it.id}" }
    val saved = key?.let { all[it]?.optString("wallpaper") }.orEmpty()
    val wallpaper = remember(saved) { if (saved.isEmpty()) null else Base64.decode(saved, Base64.NO_WRAP) }

    fun save(k: String, value: String) {
        val data = JSONObject((vm.store.monitors.value[k] ?: JSONObject()).toString())
        vm.store.putMonitor(k, data.put("wallpaper", value))
    }

    var target by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val k = target
        if (uri != null && k != null) vm.viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, size) }
                    var sample = 1
                    while (maxOf(size.outWidth, size.outHeight) / sample > 1600) sample *= 2
                    val options = BitmapFactory.Options().apply { inSampleSize = sample }
                    val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                    val out = ByteArrayOutputStream()
                    bitmap!!.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                }.getOrNull()
            }
            if (text != null) save(k, text)
        }
    }

    BackHandler { if (vm.who != null) vm.who = null else onClose() }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (wallpaper != null) {
            AsyncImage(wallpaper, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            // 盖一层当前主题的底色，日间和夜间文字都看得清
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.45f)))
        }
        Box(
            Modifier.fillMaxSize()
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = key != null,
                    onLongClick = { menu = true },
                    onClick = {},
                )
                .statusBarsPadding().navigationBarsPadding(),
        ) {
            if (vm.who == null) PhoneSelectPage(characters.filter { !it.isGroup }) { vm.who = it }
            else PhoneScreen(vm)
        }
    }

    if (menu) AppleDialog(
        title = "手机壁纸",
        actions = listOfNotNull(
            AppleAction("从相册选择") {
                menu = false
                target = key
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            if (saved.isEmpty()) null else AppleAction("移除壁纸", AppleAction.Style.Destructive) {
                menu = false
                key?.let { save(it, "") }
            },
            AppleAction("取消", AppleAction.Style.Bold) { menu = false },
        ),
        onDismiss = { menu = false },
    )
}
