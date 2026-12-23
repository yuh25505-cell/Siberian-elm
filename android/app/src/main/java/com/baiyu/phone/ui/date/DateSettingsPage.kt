package com.baiyu.phone.ui.date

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
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.date.DateStore
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.phone.readPhoneImage
import com.baiyu.phone.ui.phone.rememberPhoneImage
import kotlinx.coroutines.launch

/** 约会设置：专属提示词、额外世界书、约会背景图。 */
@Composable
internal fun DateSettingsPage(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { DateStore.get(app) }
    var prompt by remember { mutableStateOf(store.value.value.prompt) }
    var picked by remember { mutableStateOf(store.value.value.bookIds.toSet()) }
    var background by remember { mutableStateOf(store.value.value.background) }
    var choosing by remember { mutableStateOf(false) }
    val books by remember { app.db.worldBookDao().all() }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch { readPhoneImage(app, uri, 1600)?.let { background = it } }
    }
    val image = rememberPhoneImage(background)
    val card = MaterialTheme.colorScheme.surface
    val ink = MaterialTheme.colorScheme.onSurface
    BackHandler { onClose() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().imePadding()) {
        DateHeader("约会设置", left = "返回", onLeft = onClose, right = listOf("保存" to {
            store.setSettings(prompt.trim(), picked.toList(), background)
            onClose()
        }))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Box(
                Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(22.dp)).background(card)
                    .clickable { picker.launch("image/*") },
                contentAlignment = Alignment.Center,
            ) {
                if (image != null) AsyncImage(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Text("选择约会背景", color = Rose, fontSize = 17.sp)
            }
            if (image != null) {
                Text("恢复默认背景", color = Rose, fontSize = 15.sp, modifier = Modifier.clickable { background = "" }.padding(8.dp))
            }
            Text("专属提示词", color = Rose, fontSize = 15.sp, modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 8.dp))
            BasicTextField(
                value = prompt,
                onValueChange = { prompt = it },
                textStyle = TextStyle(color = ink, fontSize = 17.sp),
                cursorBrush = SolidColor(Rose),
                modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(22.dp)).background(card).padding(18.dp),
            )
            Row(
                Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(card)
                    .clickable { choosing = true }.padding(18.dp),
            ) {
                Text("额外世界书", color = ink, fontSize = 17.sp, modifier = Modifier.weight(1f))
                Text("${books.count { it.id in picked }} 本 ›", color = Rose, fontSize = 17.sp)
            }
        }
    }
    if (choosing) AppleChoiceDialog(
        title = "额外世界书",
        options = books.map { it.id to it.name },
        selected = picked,
        multi = true,
        emptyText = "还没有世界书",
        onConfirm = {
            picked = it
            choosing = false
        },
        onDismiss = { choosing = false },
    )
}
