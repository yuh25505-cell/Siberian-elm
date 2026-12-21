package com.baiyu.phone.ui.weibo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.weibo.WeiboRole
import com.baiyu.phone.ui.components.Avatar

/** 角色页：每个角色一张卡片，点开进它的微博主页。 */
@Composable
internal fun WeiboRolesTab() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by app.db.characterDao().all().collectAsStateWithLifecycle(emptyList())
    val state by app.weibo.value.collectAsStateWithLifecycle()
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    val chars = all.filter { !it.isGroup }
    val main = MaterialTheme.colorScheme.onSurface
    val sub = MaterialTheme.colorScheme.onSurfaceVariant

    val current = chars.firstOrNull { it.id == opened }
    if (current != null) {
        BackHandler { opened = null }
        WeiboRoleHome(current.id, current.name, current.avatarPath) { opened = null }
        return
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Text(
            "角色",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(16.dp),
        )
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(chars, key = { it.id }) { c ->
                val role = state.roles[c.id] ?: WeiboRole()
                val name = role.nickname.ifBlank { c.name }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { opened = c.id }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(role.avatar.ifBlank { c.avatarPath }, name, 52.dp)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(name, color = main, fontWeight = FontWeight.SemiBold)
                        if (role.profession.isNotBlank()) Text(role.profession, color = sub, fontSize = 13.sp)
                    }
                    Text("›", color = sub, fontSize = 22.sp)
                }
            }
        }
    }
}
