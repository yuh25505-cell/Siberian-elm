package com.baiyu.phone.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.settings.PasserbyStore
import kotlinx.coroutines.flow.first

/** 按名字认人的头像：角色用角色自己的头像，我显示名字第一个字，其余的人从路人头像库里按名字取。 */
@Composable
fun NameAvatar(name: String, size: Dp, modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val lib by PasserbyStore.get(app).value.collectAsStateWithLifecycle()
    val lookup by produceState<Pair<Boolean, CharacterEntity?>>(false to null, name) {
        value = true to app.db.characterDao().all().first().firstOrNull { !it.isGroup && it.name == name }
    }
    val role = lookup.second
    val path = when {
        !lookup.first -> ""
        role != null -> role.avatarPath
        name == "我" -> ""
        else -> PasserbyStore.pick(lib, name)
    }
    Avatar(path = path, name = name, size = size, modifier = modifier)
}
