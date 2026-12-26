package com.baiyu.phone.ui.phone

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.domain.phone.PhoneSection
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 角色手机的主屏幕。长按某个图标可以换图。onIcon 传空字符串表示恢复默认。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhoneHome(name: String, data: JSONObject, onOpen: (PhoneSection) -> Unit, onClear: () -> Unit, onIcon: (String, String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val frame = LocalPhoneFrame.current
    var menu by remember { mutableStateOf<PhoneSection?>(null) }
    var target by remember { mutableStateOf<String?>(null) }
    val save by rememberUpdatedState(onIcon)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val k = target
        if (uri != null && k != null) scope.launch {
            val text = readPhoneImage(context, uri, 384)
            if (text != null) save(k, text)
        }
    }
    DisposableEffect(frame) {
        frame?.atHome = true
        onDispose { frame?.atHome = false }
    }
    val icons = data.optJSONObject("icons")
    val widgets = data.optJSONObject("widgets")
    val ink = MaterialTheme.colorScheme.onBackground

    Column {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 24.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${name}的手机", color = ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("清空", color = MaterialTheme.colorScheme.error, fontSize = 17.sp, modifier = Modifier.clickable(onClick = onClear).padding(12.dp))
            Text("外观", color = MaterialTheme.colorScheme.primary, fontSize = 17.sp, modifier = Modifier.clickable { frame?.openLook?.invoke() }.padding(12.dp))
        }
        LazyVerticalGrid(
            GridCells.Fixed(3),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Widget(widgets?.optString("widget1").orEmpty(), Alignment.CenterStart) { frame?.openLook?.invoke() }
            }
            items(PhoneSection.entries.toList()) { a ->
                val bytes = rememberPhoneImage(icons?.optString(a.key).orEmpty())
                Column(
                    Modifier.combinedClickable(onLongClick = { menu = a }, onClick = { onOpen(a) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val shape = Modifier.size(66.dp).clip(RoundedCornerShape(17.dp))
                    if (bytes != null) AsyncImage(bytes, a.title, shape, contentScale = ContentScale.Crop)
                    else Box(shape.background(Color(a.color)), contentAlignment = Alignment.Center) { Text(a.icon, fontSize = 30.sp) }
                    Text(a.title, color = ink, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Widget(widgets?.optString("widget2").orEmpty(), Alignment.CenterEnd) { frame?.openLook?.invoke() }
            }
        }
    }

    menu?.let { a ->
        AppleDialog(
            title = a.title,
            actions = listOfNotNull(
                AppleAction("更换图标") {
                    menu = null
                    target = a.key
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                if (icons?.optString(a.key).isNullOrEmpty()) null else AppleAction("恢复默认", AppleAction.Style.Destructive) {
                    menu = null
                    save(a.key, "")
                },
                AppleAction("取消", AppleAction.Style.Bold) { menu = null },
            ),
            onDismiss = { menu = null },
        )
    }
}

/** 桌面上的方形图片小组件。 */
@Composable
private fun Widget(image: String, side: Alignment, onClick: () -> Unit) {
    val bytes = rememberPhoneImage(image)
    Box(Modifier.fillMaxWidth(), contentAlignment = side) {
        val shape = Modifier.size(110.dp).clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick)
        if (bytes != null) AsyncImage(bytes, null, shape, contentScale = ContentScale.Crop)
        else Box(shape.background(MaterialTheme.colorScheme.surfaceVariant))
    }
}
