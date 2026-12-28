package com.baiyu.phone.ui.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.isDarkLook
import com.baiyu.phone.ui.components.webHeaderBg

/** “选择联系人”整页：建群和添加成员共用。左上“取消”，右上“完成(人数)”，每行左边一个圆圈。 */
@Composable
internal fun ContactPickerPage(
    people: List<CharacterEntity>,
    picked: Collection<String>,
    emptyText: String,
    onToggle: (String) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = isDarkLook()
    Column(Modifier.fillMaxSize().background(colors.surface)) {
        Column(Modifier.fillMaxWidth().background(webHeaderBg()).statusBarsPadding()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 8.dp).height(40.dp)) {
                Text(
                    "取消",
                    fontSize = 17.sp,
                    color = colors.primary,
                    modifier = Modifier.align(Alignment.CenterStart).clickable(onClick = onCancel)
                )
                Text("选择联系人", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.Center))
                Text(
                    "完成(${picked.size})",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                    modifier = Modifier.align(Alignment.CenterEnd).clickable(onClick = onDone)
                )
            }
            HorizontalDivider(color = colors.outlineVariant)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding()) {
            if (people.isEmpty()) {
                item {
                    Text(
                        emptyText,
                        fontSize = 15.sp,
                        color = Color(0xFF8A8A8A),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 50.dp)
                    )
                }
            }
            items(people, key = { it.id }) { c ->
                val on = c.id in picked
                Column(Modifier.fillMaxWidth().clickable { onToggle(c.id) }) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(if (on) colors.primary else Color.Transparent)
                                .border(2.dp, if (on) colors.primary else if (dark) Color(0xFF555555) else Color(0xFFCCCCCC), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (on) Text("✔", fontSize = 12.sp, color = Color.White)
                        }
                        Avatar(c.avatarPath, c.name, 40.dp, Modifier.padding(start = 15.dp))
                        val name = c.name.removeSuffix("（NPC）")
                        Text(
                            buildAnnotatedString {
                                append(name)
                                if (name != c.name) {
                                    withStyle(SpanStyle(color = Color(0xFF888888), fontSize = 12.sp)) { append(" (NPC)") }
                                }
                            },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = 12.dp)
                        )
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }
        }
    }
}
