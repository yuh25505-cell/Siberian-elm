package com.baiyu.phone.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.settings.Pet
import com.baiyu.phone.data.settings.PetLine
import com.baiyu.phone.data.settings.PetStore
import com.baiyu.phone.domain.PetFlow
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.FieldBlock
import com.baiyu.phone.ui.components.FieldRow
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedSwitchRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/** 宠物的样子：图片或者表情。 */
@Composable
private fun PetImage(image: String, size: Dp, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        if (image.startsWith("/") || image.startsWith("http")) {
            val model: Any = if (image.startsWith("/")) File(image) else image
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val font = with(density) { (size * 0.7f).toSp() }
            val line = with(density) { (size * 0.9f).toSp() }
            Text(image, fontSize = font, lineHeight = line, maxLines = 1)
        }
    }
}

/** 聊天界面上可以拖动的宠物。 */
@Composable
fun FloatingPet(cid: String) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { PetStore.get(app) }
    val all by store.value.collectAsStateWithLifecycle()
    val pet = all[cid] ?: return
    if (!pet.show) return
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val side = with(density) { pet.size.dp.toPx() }
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val maxX = (width - side).coerceAtLeast(0f)
        val maxY = (height - side).coerceAtLeast(0f)
        var x by remember(cid, pet.posX) { mutableStateOf(pet.posX) }
        var y by remember(cid, pet.posY) { mutableStateOf(pet.posY) }
        PetImage(
            pet.image,
            pet.size.dp,
            Modifier
                .offset {
                    IntOffset(
                        (x * width).coerceIn(0f, maxX).roundToInt(),
                        (y * height).coerceIn(0f, maxY).roundToInt()
                    )
                }
                .pointerInput(cid, maxX, maxY, pet.posX, pet.posY) {
                    detectDragGestures(
                        onDragEnd = { store.update(cid) { it.copy(posX = x, posY = y) } }
                    ) { change, drag ->
                        change.consume()
                        x = ((x * width).coerceIn(0f, maxX) + drag.x).coerceIn(0f, maxX) / width
                        y = ((y * height).coerceIn(0f, maxY) + drag.y).coerceIn(0f, maxY) / height
                    }
                }
        )
    }
}

/** 聊天“加号”里的“我的宠物”。没领养先问要不要领养。 */
@Composable
fun PetPage(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val cid = remember { AppState.openChatId.orEmpty() }
    val store = remember { PetStore.get(app) }
    val all by store.value.collectAsStateWithLifecycle()
    var tick by remember { mutableStateOf(0) }
    var welcome by remember { mutableStateOf(false) }
    var released by remember { mutableStateOf(false) }
    val name by produceState("") { value = app.db.characterDao().get(cid)?.name.orEmpty() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            tick++
        }
    }
    val pet = remember(all, tick) { store.of(cid) }

    if (released) {
        AppleDialog(
            title = "宠物已放生，江湖再见！",
            onDismiss = onClose,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold, onClose))
        )
        return
    }
    if (pet == null) {
        AppleDialog(
            title = "领养新宠物",
            message = "你还没有为“$name”领养宠物，要现在开启宠物系统吗？",
            onDismiss = onClose,
            actions = listOf(
                AppleAction("取消", onClick = onClose),
                AppleAction("现在领养", AppleAction.Style.Bold) {
                    store.adopt(cid)
                    welcome = true
                }
            )
        )
        return
    }

    PetEditor(cid, pet, onClose) { released = true }

    if (welcome) {
        AppleDialog(
            title = "领养成功",
            message = "已为“$name”开启宠物系统",
            onDismiss = { welcome = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { welcome = false })
        )
    }
}

@Composable
private fun PetEditor(cid: String, pet: Pet, onClose: () -> Unit, onReleased: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { PetStore.get(app) }
    val scope = rememberCoroutineScope()
    var type by remember { mutableStateOf(if (pet.type == Pet.NONE) "" else pet.type) }
    var name by remember { mutableStateOf(pet.name) }
    var image by remember { mutableStateOf(pet.image) }
    var persona by remember { mutableStateOf(pet.persona) }
    var show by remember { mutableStateOf(pet.show) }
    var size by remember { mutableStateOf(pet.size.toFloat()) }
    val picked = remember { ArrayList<String>() }
    var chatting by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val path = withContext(Dispatchers.IO) { app.avatars.saveFromUri(uri) } ?: return@launch
            picked.add(path)
            image = path
        }
    }

    fun cancel() {
        picked.forEach { app.avatars.delete(it) }
        onClose()
    }

    fun save() {
        val final = image.trim().ifBlank { Pet.EGG }
        picked.filter { it != final }.forEach { app.avatars.delete(it) }
        if (pet.image.startsWith("/") && pet.image != final) app.avatars.delete(pet.image)
        picked.clear()
        store.update(cid) {
            it.copy(
                type = type.trim().ifBlank { Pet.NONE },
                name = name.trim(),
                image = final,
                persona = persona.trim(),
                show = show,
                size = size.roundToInt()
            )
        }
        saved = true
    }

    Dialog(onDismissRequest = { cancel() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().imePadding()) {
                ScreenTopBar(
                    title = "我的宠物",
                    leading = { TextButton(onClick = { cancel() }) { Text("取消", fontSize = 17.sp) } },
                    trailing = {
                        TextButton(onClick = { save() }) {
                            Text("保存", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
                Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .size(132.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { picker.launch("image/*") },
                            contentAlignment = Alignment.Center
                        ) { PetImage(image.ifBlank { Pet.EGG }, 88.dp) }
                        Text(
                            name.ifBlank { "(未命名)" },
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        Text(
                            type.ifBlank { "物种" },
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (pet.hasKind) {
                        GroupedList {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                StatBar("饱食度", pet.hunger)
                                StatBar("心情值", pet.happiness)
                                StatBar("对你的亲密度", pet.toUser)
                                StatBar("对Ta的亲密度", pet.toChar)
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            fun act(action: String) {
                                PetFlow.userAct(app, cid, action)
                                cancel()
                            }
                            ActButton("🍖", "喂食") { act("feed") }
                            ActButton("🎾", "玩耍") { act("play") }
                            ActButton("🤚", "抚摸") { act("touch") }
                            ActButton("💬", "对话") { chatting = true }
                        }
                    }
                    GroupedList {
                        FieldRow("种类", type) { type = it }
                        RowDivider()
                        FieldRow("昵称", name) { name = it }
                        RowDivider()
                        FieldRow("样子", if (image.startsWith("/")) "" else image) { image = it }
                        RowDivider()
                        GroupedActionRow("从相册选图片") { picker.launch("image/*") }
                    }
                    GroupedList {
                        FieldBlock("宠物人设与背景", persona, minLines = 3) { persona = it }
                    }
                    GroupedList {
                        GroupedSwitchRow("在聊天界面显示", show) { show = it }
                        if (show) {
                            RowDivider()
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                Text("大小 ${size.roundToInt()}", fontSize = 17.sp)
                                Slider(value = size, onValueChange = { size = it }, valueRange = 30f..200f)
                            }
                        }
                    }
                    GroupedList {
                        GroupedActionRow("放生宠物", destructive = true) { confirming = true }
                    }
                }
            }
        }
    }

    if (chatting) PetChat(cid, pet) { chatting = false }

    if (confirming) {
        AppleDialog(
            title = "确认放生",
            message = "确定要关闭宠物系统吗？宠物的数值、聊天记录等会全部清掉，以后可以重新领养。",
            onDismiss = { confirming = false },
            actions = listOf(
                AppleAction("取消") { confirming = false },
                AppleAction("放生", AppleAction.Style.Destructive) {
                    confirming = false
                    picked.forEach { app.avatars.delete(it) }
                    onReleased()
                    store.abandon(cid)
                }
            )
        )
    }

    if (saved) {
        AppleDialog(
            title = "宠物信息已保存！",
            onDismiss = onClose,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold, onClose))
        )
    }
}

@Composable
private fun StatBar(label: String, value: Int) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 15.sp)
            Text("$value%", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(
            Modifier
                .padding(top = 4.dp)
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(value.coerceIn(0, 100) / 100f)
                    .height(8.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun ActButton(icon: String, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(
            Modifier.size(58.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) { Text(icon, fontSize = 26.sp) }
        Text(label, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** 和宠物说话的页面。 */
@Composable
private fun PetChat(cid: String, pet: Pet, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val looks by LookStore.get(app).value.collectAsStateWithLifecycle()
    val waiting by PetFlow.waiting.collectAsStateWithLifecycle()
    val character by produceState("" to "") {
        app.db.characterDao().get(cid)?.let { value = it.name to it.avatarPath }
    }
    var input by remember { mutableStateOf("") }
    var needApi by remember { mutableStateOf(false) }
    val myAvatar = looks.picks[LookStore.myAvatar(cid)].orEmpty()
    val busy = cid in waiting

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().imePadding()) {
                ScreenTopBar(
                    title = pet.name.ifBlank { pet.type },
                    trailing = {
                        TextButton(onClick = onClose) {
                            Text("完成", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), reverseLayout = true) {
                    items(pet.history.asReversed()) { line ->
                        PetBubble(line, pet, myAvatar, character.first, character.second)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        maxLines = 4,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                    TextButton(
                        enabled = !busy && input.isNotBlank(),
                        onClick = {
                            val cfg = app.apiSettings.config.value
                            if (cfg.apiKeys.isBlank() || cfg.model.isBlank()) {
                                needApi = true
                            } else {
                                PetFlow.talk(app, cid, input.trim())
                                input = ""
                            }
                        }
                    ) { Text("发送", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }

    if (needApi) {
        AppleDialog(
            title = "请先配置API！",
            onDismiss = { needApi = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { needApi = false })
        )
    }
}

@Composable
private fun PetBubble(line: PetLine, pet: Pet, myAvatar: String, charName: String, charAvatar: String) {
    val mine = line.sender == "user"
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!mine) {
            if (line.sender == "char") {
                Avatar(path = charAvatar, name = charName, size = 36.dp)
            } else {
                PetImage(pet.image, 36.dp)
            }
            Box(Modifier.width(8.dp))
        }
        Text(
            line.content,
            fontSize = 16.sp,
            color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(RoundedCornerShape(18.dp))
                .background(if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                .padding(horizontal = 14.dp, vertical = 9.dp)
        )
        if (mine) {
            Box(Modifier.width(8.dp))
            Avatar(path = myAvatar, name = "我", size = 36.dp)
        }
    }
}
