package com.baiyu.phone.ui.phone

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/** 角色手机的主屏幕。长按某个图标可以换图。onIcon 传空字符串表示恢复默认。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhoneHome(name: String, data: JSONObject, onOpen: (PhoneSection) -> Unit, onIcon: (String, String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf<PhoneSection?>(null) }
    var target by remember { mutableStateOf<String?>(null) }
    val save by rememberUpdatedState(onIcon)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val k = target
        if (uri != null && k != null) scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, size) }
                    var sample = 1
                    while (maxOf(size.outWidth, size.outHeight) / sample > 384) sample *= 2
                    val options = BitmapFactory.Options().apply { inSampleSize = sample }
                    val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                    val out = ByteArrayOutputStream()
                    bitmap!!.compress(Bitmap.CompressFormat.PNG, 100, out)
                    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                }.getOrNull()
            }
            if (text != null) save(k, text)
        }
    }
    val icons = data.optJSONObject("icons")
    val ink = MaterialTheme.colorScheme.onBackground

    Column {
        Text("${name}的手机", color = ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(24.dp))
        LazyVerticalGrid(GridCells.Fixed(3), contentPadding = PaddingValues(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            items(PhoneSection.entries.toList()) { a ->
                val custom = icons?.optString(a.key).orEmpty()
                val bytes = remember(custom) { if (custom.isEmpty()) null else Base64.decode(custom, Base64.NO_WRAP) }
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
