package com.baiyu.phone.ui.weibo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.data.weibo.WeiboProfile
import java.io.File

/** 顶部个人名片。 */
@Composable
internal fun WeiboHeader(
    profile: WeiboProfile,
    name: String,
    onEdit: () -> Unit,
    onAvatar: () -> Unit,
    onCover: () -> Unit,
    onFollowing: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val state by app.weibo.value.collectAsStateWithLifecycle()
    val followingCount = weiboFollowing().size
    val postCount = state.posts.count { it.authorId == "user" }
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(190.dp)) {
            Box(
                Modifier.fillMaxWidth().height(150.dp)
                    .background(Brush.linearGradient(listOf(Color(0xFFFFB340), WeiboAccent, Color(0xFFFF453A))))
                    .clickable { onCover() }
            ) {
                if (profile.background.isNotBlank()) {
                    AsyncImage(
                        model = File(profile.background),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            WeiboBigAvatar(
                "user", profile.avatar, name, 74.dp,
                Modifier.align(Alignment.BottomStart).padding(start = 16.dp)
                    .background(MaterialTheme.colorScheme.background, CircleShape)
                    .padding(3.dp),
                onClick = onAvatar,
            )
            Text(
                "编辑资料",
                color = WeiboAccent,
                fontSize = 14.sp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp)
                    .border(1.dp, WeiboAccent, RoundedCornerShape(50)).clickable { onEdit() }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(name, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            if (profile.profession.isNotBlank()) {
                Text(profile.profession, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val color = MaterialTheme.colorScheme.onBackground
                Text("$followingCount 关注", color = color, fontSize = 15.sp, modifier = Modifier.clickable { onFollowing() })
                Text("$postCount 微博", color = color, fontSize = 15.sp)
                Text("${profile.fansCount.ifBlank { "0" }} 粉丝", color = color, fontSize = 15.sp)
            }
            WeiboPersonaEntry()
        }
        HorizontalDivider(thickness = 6.dp, color = MaterialTheme.colorScheme.surfaceVariant)
    }
}
