package com.baiyu.phone.ui.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.data.studio.StudioScript
import com.baiyu.phone.data.studio.StudioScriptFile
import com.baiyu.phone.data.studio.StudioStore
import com.baiyu.phone.domain.studio.PlaySetup
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.launch

/** lrq小剧场：剧本列表 → 选角色 → 演绎；另有剧本编辑和故事记录。页面在这里切换。 */
@Composable
fun StudioScreen() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val ctx = LocalContext.current
    val store = remember { StudioStore.get(app) }
    val state by store.value.collectAsStateWithLifecycle()
    val spaceStore = remember { SpaceStore.get(app) }
    val space by spaceStore.value.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf("list") }
    var editId by rememberSaveable { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf<StudioScript?>(null) }
    var chars by remember { mutableStateOf<List<CharacterEntity>>(emptyList()) }
    var setup by remember { mutableStateOf<PlaySetup?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            message = runCatching {
                val text = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                val s = StudioScriptFile.read(text)
                store.saveScript(s)
                "剧本《${s.name}》导入成功！"
            }.getOrElse { "导入失败：${it.message}" }
        }
    }

    val playing = setup
    if (playing != null) {
        StudioPlayPage(playing) { setup = null }
    } else when (page) {
        "edit" -> StudioEditorPage(
            state.scripts.firstOrNull { it.id == editId },
            onDone = {
                message = it
                page = "list"
            },
        ) { page = "list" }
        "history" -> StudioHistoryPage(
            state.records,
            onDelete = {
                store.deleteRecord(it)
                message = "故事记录已删除。"
            },
        ) { page = "list" }
        else -> StudioListPage(
            scripts = state.scripts,
            onPlay = { s ->
                scope.launch {
                    chars = app.db.characterDao().list().filter { !it.isGroup }
                    picking = s
                }
            },
            onEdit = {
                editId = it.id
                page = "edit"
            },
            onNew = {
                editId = null
                page = "edit"
            },
            onImport = { importLauncher.launch(arrayOf("*/*")) },
            onHistory = { page = "history" },
        )
    }

    picking?.let { s ->
        StudioRoleDialog(
            script = s,
            chars = chars,
            userName = space.nickname.ifBlank { "我" },
            userAvatar = space.avatar,
            onStart = {
                picking = null
                setup = it
            },
            onError = { message = it },
            onDismiss = { picking = null },
        )
    }
    message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }), onDismiss = { message = null })
    }
}
