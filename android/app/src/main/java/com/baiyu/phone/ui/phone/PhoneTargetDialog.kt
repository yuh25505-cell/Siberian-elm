package com.baiyu.phone.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.ui.components.Avatar

/** 挑聊天对象：一个都不勾就是随机。 */
@Composable
internal fun PhoneTargetDialog(
    options: List<CharacterEntity>,
    onDismiss: () -> Unit,
    onStart: (List<CharacterEntity>) -> Unit,
) {
    var picked by remember { mutableStateOf(setOf<CharacterEntity>()) }
    val ink = MaterialTheme.colorScheme.onSurface
    val blue = Color(0xFF007AFF)
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface)) {
            Text("选择聊天对象", color = ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.CenterHorizontally).padding(16.dp))
            Row(Modifier.fillMaxWidth().clickable { picked = emptySet() }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("随机生成", color = ink, fontSize = 16.sp, modifier = Modifier.weight(1f))
                if (picked.isEmpty()) Text("✓", color = blue, fontSize = 17.sp)
            }
            HorizontalDivider()
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(options) { c ->
                    Row(
                        Modifier.fillMaxWidth().clickable { picked = if (c in picked) picked - c else picked + c }.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(c.avatarPath, c.name, 36.dp)
                        Text(c.name, color = ink, fontSize = 16.sp, modifier = Modifier.weight(1f).padding(start = 12.dp))
                        if (c in picked) Text("✓", color = blue, fontSize = 17.sp)
                    }
                }
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth()) {
                Box(Modifier.weight(1f).clickable(onClick = onDismiss).padding(12.dp), contentAlignment = Alignment.Center) {
                    Text("取消", color = blue, fontSize = 17.sp)
                }
                Box(Modifier.weight(1f).clickable { onStart(picked.toList()) }.padding(12.dp), contentAlignment = Alignment.Center) {
                    Text("开始生成", color = blue, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
