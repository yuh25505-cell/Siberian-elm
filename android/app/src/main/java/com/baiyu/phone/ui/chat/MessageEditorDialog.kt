package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 编辑与拆分消息（和网页版一样）：一条消息可以改成多条，点“添加下一条消息”加一段，点 × 删一段，
 * 空的段保存时会被忽略。保存后第一段留在原消息上，其它段变成紧跟着的新消息。
 */
@Composable
internal fun MessageEditorDialog(m: MessageEntity, onDone: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val blocks = remember { mutableStateListOf(m.content) }
    var tooFew by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.imePadding()) {
                ScreenTopBar(
                    title = "编辑与拆分消息",
                    leading = { TextButton(onClick = onDone) { Text("取消", fontSize = 17.sp) } },
                    trailing = {
                        TextButton(onClick = {
                            val texts = blocks.map { it.trim() }.filter { it.isNotEmpty() }
                            if (texts.isNotEmpty()) {
                                CoroutineScope(Dispatchers.IO).launch {
                                    app.repository.editMany(m.characterId, m, texts)
                                }
                            }
                            onDone()
                        }) { Text("保存", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                    }
                )
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    blocks.forEachIndexed { i, text ->
                        Box(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(12.dp)
                        ) {
                            BasicTextField(
                                value = text,
                                onValueChange = { blocks[i] = it },
                                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp).padding(end = 28.dp)
                            )
                            Text(
                                "×",
                                fontSize = 22.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.TopEnd).clickable {
                                    if (blocks.size > 1) blocks.removeAt(i) else tooFew = true
                                }
                            )
                        }
                    }
                    TextButton(onClick = { blocks.add("") }) {
                        Text("[+] 添加下一条消息", fontSize = 17.sp)
                    }
                }
            }
        }
    }

    if (tooFew) {
        AppleDialog(
            title = "提示",
            message = "至少需要保留一条消息。",
            onDismiss = { tooFew = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { tooFew = false })
        )
    }
}
