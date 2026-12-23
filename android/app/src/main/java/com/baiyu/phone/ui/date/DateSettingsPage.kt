package com.baiyu.phone.ui.date

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import com.baiyu.phone.data.date.DateStore

/** 约会设置：专属提示词（和网页版一样接在角色人设后面）。 */
@Composable
internal fun DateSettingsPage(onClose: () -> Unit) {
    val context = LocalContext.current
    val store = remember { DateStore.get(context) }
    var prompt by remember { mutableStateOf(store.value.value.prompt) }
    BackHandler { onClose() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().imePadding()) {
        DateHeader("约会设置", left = "返回", onLeft = onClose, right = listOf("保存" to {
            store.setPrompt(prompt.trim())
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
    }
}
