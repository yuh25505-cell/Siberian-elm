package com.baiyu.phone.ui.kk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.ui.components.Avatar

/** 选查谁的岗：每个角色是一扇拱门，头像在猫眼的位置。 */
@Composable
internal fun KkSelectPage(characters: List<CharacterEntity>, onPick: (CharacterEntity) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        KkHeader("要查谁的岗？")
        if (characters.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("还没有可以查岗的角色", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(characters, key = { it.id }) { c ->
                val door = RoundedCornerShape(topStart = 80.dp, topEnd = 80.dp, bottomStart = 14.dp, bottomEnd = 14.dp)
                Box(
                    Modifier.height(210.dp).clip(door)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(3.dp, KkPink.copy(alpha = 0.55f), door)
                        .clickable { onPick(c) },
                ) {
                    Column(Modifier.fillMaxSize().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Avatar(c.avatarPath, c.name, 72.dp)
                        Text(
                            c.name,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 24.dp, start = 12.dp, end = 12.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(KkPink.copy(alpha = 0.16f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                    Box(
                        Modifier.align(Alignment.CenterEnd).padding(end = 14.dp).offset(y = 36.dp)
                            .size(12.dp).clip(CircleShape).background(KkPink),
                    )
                }
            }
        }
    }
}
