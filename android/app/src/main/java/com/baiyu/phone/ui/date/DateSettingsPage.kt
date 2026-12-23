package com.baiyu.phone.ui.date

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.date.DateStore
import com.baiyu.phone.ui.components.AppleChoiceDialog

/** 约会设置：专属提示词和额外挂载的世界书。 */
@Composable
internal fun DateSettingsPage(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { DateStore.get(app) }
    var prompt by remember { mutableStateOf(store.value.value.prompt) }
    var picked by remember { mutableStateOf(store.value.value.bookIds.toSet()) }
    var choosing by remember { mutableStateOf(false) }
    val books by remember { app.db.worldBookDao().all() }.collectAsState(emptyList())
    BackHandler { onClose() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().imePadding()) {
        DateHeader("约会设置", left = "返回", onLeft = onClose, right = listOf("保存" to {
            store.setSettings(prompt.trim(), picked.toList())
            onClose()
        }))
        Text("专属提示词", color = Rose, fontSize = 15.sp, modifier = Modifier.padding(start = 24.dp, top = 8.dp, bottom = 8.dp))
        BasicTextField(
            value = prompt,
            onValueChange = { prompt = it },
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp),
            cursorBrush = SolidColor(Rose),
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(240.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(18.dp),
        )
        Row(
            Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .clickable { choosing = true }.padding(18.dp),
        ) {
            Text("额外世界书", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, modifier = Modifier.weight(1f))
            Text("${books.count { it.id in picked }} 本 ›", color = Rose, fontSize = 17.sp)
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
