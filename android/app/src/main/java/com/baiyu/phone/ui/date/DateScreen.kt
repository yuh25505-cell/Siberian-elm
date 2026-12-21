package com.baiyu.phone.ui.date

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.date.DateScene
import com.baiyu.phone.data.date.DateStore
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.domain.date.DateRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 约会大作战：场景列表 → 选约会对象 → 付款 → 约会；另有约会记录。页面在这里切换。 */
@Composable
fun DateScreen() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { DateStore.get(app) }
    val state by store.value.collectAsStateWithLifecycle()
    val balance by app.wallet.balance.collectAsStateWithLifecycle()
    val characters by remember { app.db.characterDao().all() }.collectAsState(emptyList())
    val singles = characters.filter { !it.isGroup }
    val scope = rememberCoroutineScope()
    val runner = remember { DateRunner(ChatClient()) }

    var page by rememberSaveable { mutableStateOf("list") }
    var picking by remember { mutableStateOf<DateScene?>(null) }
    var paying by remember { mutableStateOf<Pair<DateScene, CharacterEntity>?>(null) }
    var playing by remember { mutableStateOf<Pair<String, CharacterEntity>?>(null) }
    var generating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<DateScene?>(null) }
    var customName by remember { mutableStateOf<String?>(null) }
    var askName by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun generate() {
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) {
            message = "请先配置接口"
            return
        }
        generating = true
        scope.launch {
            try {
                val list = runner.scenes(cfg).map { (n, c, p) -> DateScene(newId(), n, c, p) }
                store.addScenes(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "生成失败：${e.message}"
            } finally {
                generating = false
            }
        }
    }

    val play = playing
    val scene = picking
    if (play != null) {
        DateGamePage(play.first, play.second) { playing = null }
    } else if (scene != null) {
        BackHandler { picking = null }
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
            DateHeader("和谁去「${scene.name}」", left = "返回", onLeft = { picking = null })
            if (singles.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(top = 60.dp), contentAlignment = Alignment.TopCenter) {
                    Text("你还没有任何可以约会的角色哦，先去创建一个吧！", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(singles, key = { it.id }) { c ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { paying = scene to c }.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(c.avatarPath, c.name, 48.dp)
                            Text(c.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, modifier = Modifier.padding(start = 14.dp))
                        }
                    }
                }
            }
        }
    } else if (page == "history") {
        DateHistoryPage(
            records = state.records,
            avatarOf = { id -> characters.firstOrNull { it.id == id }?.avatarPath.orEmpty() },
            onDelete = { store.deleteRecord(it) },
            onClose = { page = "list" },
        )
    } else {
        DateListPage(
            scenes = state.scenes,
            balance = balance,
            generating = generating,
            onPick = { picking = it },
            onDelete = { deleting = it },
            onGenerate = { generate() },
            onCustom = { askName = true },
            onHistory = { page = "history" },
        )
    }

    paying?.let { (s, c) ->
        AppleDialog(
            title = "邀请“${c.name}”去「${s.name}」",
            message = "预计花费 ¥${s.cost}，由你来付全款",
            actions = listOf(
                AppleAction("取消") { paying = null },
                AppleAction("我来付全款", AppleAction.Style.Bold) {
                    paying = null
                    if (!app.wallet.spend(s.cost.toDouble())) {
                        message = "你的钱包空空如也，无法支付这次约会的花费！"
                    } else {
                        picking = null
                        playing = s.name to c
                    }
                },
            ),
            onDismiss = { paying = null },
        )
    }
    deleting?.let { s ->
        AppleDialog(
            title = "删除场景“${s.name}”？",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.deleteScene(s.id)
                    deleting = null
                },
            ),
            onDismiss = { deleting = null },
        )
    }
    if (askName) {
        AppleInputDialog(
            title = "场景名称",
            initial = "",
            confirmText = "下一步",
            onConfirm = {
                askName = false
                if (it.isNotBlank()) customName = it.trim()
            },
            onDismiss = { askName = false },
        )
    }
    customName?.let { n ->
        AppleInputDialog(
            title = "预计花费（元）",
            initial = "520",
            confirmText = "添加",
            onConfirm = {
                store.addScenes(listOf(DateScene(newId(), n, it.trim().toIntOrNull()?.coerceAtLeast(0) ?: 520, "")))
                customName = null
            },
            onDismiss = { customName = null },
        )
    }
    if (generating) AppleProgressDialog("AI正在构思新的约会方案...")
    message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }), onDismiss = { message = null })
    }
}
