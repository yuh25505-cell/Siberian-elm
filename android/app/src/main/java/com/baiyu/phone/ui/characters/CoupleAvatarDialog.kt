package com.baiyu.phone.ui.characters

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.Couple
import com.baiyu.phone.data.settings.CouplePair
import com.baiyu.phone.data.settings.CoupleStore
import com.baiyu.phone.domain.CoupleAvatar
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.FieldBlock
import com.baiyu.phone.ui.components.FieldRow
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedSwitchRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

/** 情侣头像：模式开关、当前情头描述、情头库（应用、删除、添加）。 */
@Composable
fun CoupleAvatarDialog(cid: String, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Page(cid, onClose)
        }
    }
}

@Composable
private fun Page(cid: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { CoupleStore.get(app) }
    val all by store.value.collectAsStateWithLifecycle()
    val couple = all[cid] ?: Couple()
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<CouplePair?>(null) }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenTopBar(
            title = "情侣头像",
            trailing = {
                TextButton(onClick = onClose) { Text("完成", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
            }
        )
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            GroupedList {
                GroupedSwitchRow("情侣头像模式", couple.enabled) { store.setMode(cid, it, couple.description) }
                if (couple.enabled) {
                    RowDivider()
                    FieldRow("当前情头描述", couple.description) { store.setMode(cid, true, it) }
                }
            }
            GroupedList {
                GroupedActionRow("添加情侣头像") { adding = true }
            }
            couple.pairs.forEach { pair ->
                GroupedList {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(path = pair.userAvatar, name = "我", size = 56.dp)
                        Text("❤️", fontSize = 22.sp, modifier = Modifier.padding(horizontal = 16.dp))
                        Avatar(path = pair.charAvatar, name = "Ta", size = 56.dp)
                    }
                    RowDivider()
                    Text(pair.description, fontSize = 15.sp, modifier = Modifier.fillMaxWidth().padding(14.dp))
                    RowDivider()
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = {
                            scope.launch(Dispatchers.IO) { CoupleAvatar.use(app, cid, pair) }
                        }) { Text("应用", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                        TextButton(onClick = { removing = pair }) {
                            Text("删除", fontSize = 16.sp, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (adding) AddPair(cid) { adding = false }

    removing?.let { pair ->
        AppleDialog(
            title = "删除情头",
            message = "确定要删除这对情头吗？",
            onDismiss = { removing = null },
            actions = listOf(
                AppleAction("取消") { removing = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.removePair(cid, pair.id)
                    removing = null
                }
            )
        )
    }
}

/** 添加一对情头：点左右两个头像各选一张（本地或网址），再写描述。 */
@Composable
private fun AddPair(cid: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { CoupleStore.get(app) }
    val scope = rememberCoroutineScope()
    var mine by remember { mutableStateOf("") }
    var theirs by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var slot by remember { mutableStateOf(0) }
    var choosing by remember { mutableStateOf(false) }
    var typingUrl by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var incomplete by remember { mutableStateOf(false) }

    fun put(path: String?) {
        if (path == null) {
            failed = true
            return
        }
        if (slot == 0) {
            if (mine.isNotBlank()) File(mine).delete()
            mine = path
        } else {
            if (theirs.isNotBlank()) File(theirs).delete()
            theirs = path
        }
    }

    fun discard() {
        if (mine.isNotBlank()) File(mine).delete()
        if (theirs.isNotBlank()) File(theirs).delete()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch { put(withContext(Dispatchers.IO) { app.avatars.saveFromUri(uri) }) }
    }

    Dialog(
        onDismissRequest = { discard(); onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().imePadding()) {
                ScreenTopBar(
                    title = "添加情侣头像",
                    leading = { TextButton(onClick = { discard(); onClose() }) { Text("取消", fontSize = 17.sp) } },
                    trailing = {
                        TextButton(onClick = {
                            if (mine.isBlank() || theirs.isBlank() || desc.isBlank()) {
                                incomplete = true
                            } else {
                                store.addPair(
                                    cid,
                                    CouplePair("couple_${System.currentTimeMillis()}", mine, theirs, desc.trim())
                                )
                                onClose()
                            }
                        }) { Text("保存", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                    }
                )
                Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(
                            Modifier.clickable { slot = 0; choosing = true },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Avatar(path = mine, name = "＋", size = 88.dp)
                            Text("我的头像", fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                        Column(
                            Modifier.clickable { slot = 1; choosing = true },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Avatar(path = theirs, name = "＋", size = 88.dp)
                            Text("对方头像", fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                    GroupedList {
                        FieldBlock("情头描述", desc, minLines = 3) { desc = it }
                    }
                }
            }
        }
    }

    if (choosing) {
        AppleChoiceDialog(
            title = "图片来源",
            options = listOf("local" to "本地上传", "url" to "网址上传"),
            selected = setOf("local"),
            multi = false,
            emptyText = "",
            onConfirm = { picked ->
                choosing = false
                if (picked.firstOrNull() == "url") typingUrl = true else picker.launch("image/*")
            },
            onDismiss = { choosing = false }
        )
    }

    if (typingUrl) {
        AppleInputDialog(
            title = "图片网址",
            initial = "",
            confirmText = "添加",
            onConfirm = { url ->
                typingUrl = false
                scope.launch {
                    put(
                        withContext(Dispatchers.IO) {
                            runCatching {
                                val tmp = File.createTempFile("couple", ".img", app.cacheDir)
                                URL(url.trim()).openStream().use { input ->
                                    tmp.outputStream().use { input.copyTo(it) }
                                }
                                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                BitmapFactory.decodeFile(tmp.path, bounds)
                                val saved = if (bounds.outWidth > 0) app.avatars.saveFromUri(Uri.fromFile(tmp)) else null
                                tmp.delete()
                                saved
                            }.getOrNull()
                        }
                    )
                }
            },
            onDismiss = { typingUrl = false }
        )
    }

    if (incomplete) {
        AppleDialog(
            title = "还没填完",
            message = "两张头像和描述都要填",
            onDismiss = { incomplete = false },
            actions = listOf(AppleAction("好") { incomplete = false })
        )
    }

    if (failed) {
        AppleDialog(
            title = "添加失败",
            message = "图片读取不了",
            onDismiss = { failed = false },
            actions = listOf(AppleAction("好") { failed = false })
        )
    }
}
