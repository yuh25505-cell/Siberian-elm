package com.baiyu.phone.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.ui.components.Avatar

/** 查手机的选人页：左右滑动挑一部手机，点一下打开。 */
@Composable
internal fun PhoneSelectPage(characters: List<CharacterEntity>, onPick: (CharacterEntity) -> Unit) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(Modifier.fillMaxSize()) {
        Text(
            "查手机",
            color = ink,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 24.dp, top = 16.dp),
        )
        if (characters.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("还没有角色", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            val pager = rememberPagerState { characters.size }
            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 64.dp),
                pageSpacing = 20.dp,
            ) { i ->
                val c = characters[i]
                val body = RoundedCornerShape(46.dp)
                Box(Modifier.fillMaxSize().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(0.5f).clip(body)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(7.dp, Color(0xFF2C2C2E), body)
                            .clickable { onPick(c) },
                    ) {
                        Box(
                            Modifier.align(Alignment.TopCenter).padding(top = 18.dp)
                                .size(width = 82.dp, height = 24.dp)
                                .clip(RoundedCornerShape(50)).background(Color.Black),
                        )
                        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                            Avatar(c.avatarPath, c.name, 96.dp)
                            Text(
                                c.name,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 16.dp, start = 16.dp, end = 16.dp),
                            )
                        }
                        Box(
                            Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp)
                                .size(width = 100.dp, height = 5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)),
                        )
                    }
                }
            }
        }
    }
}
