package com.baiyu.phone.ui.memory

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.baiyu.phone.ui.chat.ChatDatePicker

/** 新建约定：标题、日期、时间在同一个居中弹窗里。时间交给外面检查。 */
@Composable
internal fun CountdownDialog(onSave: (title: String, date: String, time: String) -> Unit, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var hour by remember { mutableStateOf("") }
    var minute by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val box = Modifier.clip(RoundedCornerShape(10.dp)).background(colors.background).padding(horizontal = 12.dp, vertical = 10.dp)

    @Composable
    fun field(value: String, hint: String, modifier: Modifier, number: Boolean, onChange: (String) -> Unit) {
        Box(modifier.then(box)) {
            if (value.isEmpty()) Text(hint, color = colors.onSurfaceVariant, fontSize = 16.sp)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
                textStyle = TextStyle(color = colors.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(14.dp), color = colors.surface) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "新建约定", color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 18.dp, bottom = 10.dp)
                )
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    field(title, "约定标题", Modifier.fillMaxWidth(), false) { title = it }
                    Box(Modifier.fillMaxWidth().then(box).clickable { picking = true }) {
                        Text(date.ifEmpty { "日期" }, color = if (date.isEmpty()) colors.onSurfaceVariant else colors.onSurface, fontSize = 16.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        field(hour, "时", Modifier.weight(1f), true) { v -> hour = v.filter { it.isDigit() }.take(2) }
                        field(minute, "分", Modifier.weight(1f), true) { v -> minute = v.filter { it.isDigit() }.take(2) }
                    }
                }
                HorizontalDivider(Modifier.padding(top = 14.dp))
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(Modifier.weight(1f).clickable(onClick = onDismiss).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text("取消", color = colors.primary, fontSize = 17.sp)
                    }
                    VerticalDivider()
                    Box(
                        Modifier.weight(1f).clickable {
                            val time = if (hour.isEmpty() || minute.isEmpty()) "" else "$hour:$minute"
                            onSave(title.trim(), date, time)
                        }.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("保存", color = colors.primary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (picking) {
        ChatDatePicker(selected = date, onPick = { date = it; picking = false }, onDismiss = { picking = false })
    }
}
