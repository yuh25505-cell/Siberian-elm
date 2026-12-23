package com.baiyu.phone.ui.weibo

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.settings.PasserbyStore
import com.baiyu.phone.ui.components.FramedAvatar
import com.baiyu.phone.ui.look.FramePickerDialog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 已经在某个角色主页里时，头像不再重复打开主页。 */
private val LocalInProfile = staticCompositionLocalOf { false }

/** 微博头像：角色的点一下进主页；长按换头像框。authorId 为 null 表示只能按名字认人（广场、热搜）。路人没有头像时从路人头像库按名字取。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WeiboAuthorAvatar(authorId: String?, name: String, path: String) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf<CharacterEntity?>(null) }
    var picking by remember { mutableStateOf(false) }
    val inside = LocalInProfile.current
    val store = remember { LookStore.get(app) }
    val looks by store.value.collectAsStateWithLifecycle()
    val passerbyLib by PasserbyStore.get(app).value.collectAsStateWithLifecycle()

    suspend fun find(): CharacterEntity? {
        val roles = app.weibo.value.value.roles
        return app.db.characterDao().all().first().firstOrNull {
            !it.isGroup && if (authorId != null) it.id == authorId
            else it.name == name || roles[it.id]?.nickname == name
        }
    }

    val owner by produceState(authorId, authorId, name) { value = authorId ?: find()?.id }
    val key = owner?.let { "weibo:$it" }
    val frame = key?.let { looks.picks[it] }.orEmpty()
    val shown = if (path.isBlank() && owner == null && name != "我") PasserbyStore.pick(passerbyLib, name) else path

    Box(
        Modifier.combinedClickable(
            onClick = {
                if (!inside && authorId != "user") scope.launch { target = find() }
            },
            onLongClick = { if (key != null) picking = true }
        )
    ) { FramedAvatar(shown, name, 42.dp, frame) }

    if (picking && key != null) {
        FramePickerDialog(
            avatar = path,
            name = name,
            current = frame,
            onDone = {
                store.pick(key, it)
                picking = false
            },
            onCancel = { picking = false }
        )
    }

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
