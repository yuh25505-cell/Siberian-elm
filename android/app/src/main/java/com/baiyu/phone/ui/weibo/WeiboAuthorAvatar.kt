package com.baiyu.phone.ui.weibo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 已经在某个角色主页里时，头像不再重复打开主页。 */
private val LocalInProfile = staticCompositionLocalOf { false }

/** 微博头像：发帖的是角色时，点一下进他的主页。authorId 为 null 表示只能按名字认人（广场、热搜）。 */
@Composable
internal fun WeiboAuthorAvatar(authorId: String?, name: String, path: String) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf<CharacterEntity?>(null) }
    val inside = LocalInProfile.current

    Box(
        Modifier.clickable(enabled = !inside && authorId != "user") {
            scope.launch {
                val roles = app.weibo.value.value.roles
                target = app.db.characterDao().all().first().firstOrNull {
                    !it.isGroup && if (authorId != null) it.id == authorId
                    else it.name == name || roles[it.id]?.nickname == name
                }
            }
        }
    ) { Avatar(path, name, 42.dp) }

    target?.let { c ->
        Dialog(onDismissRequest = { target = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                CompositionLocalProvider(LocalInProfile provides true) {
                    WeiboRoleHome(c.id, c.name, c.avatarPath) { target = null }
                }
            }
        }
    }
}
