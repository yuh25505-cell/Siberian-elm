package com.baiyu.phone.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.baiyu.phone.ui.components.WebAlert
import com.baiyu.phone.ui.components.WebField
import com.baiyu.phone.ui.components.WebLabel
import com.baiyu.phone.ui.components.WebModal
import com.baiyu.phone.ui.components.WebModalAction
import com.baiyu.phone.ui.components.WebModalButton
import com.baiyu.phone.ui.components.isDarkLook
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
    var unnamed by remember { mutableStateOf(false) }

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

    fun act(action: String) {
        PetFlow.userAct(app, cid, action)
        cancel()
    }

    val dark = isDarkLook()
    WebModal(
        title = "我的宠物",
        onDismiss = { cancel() },
        dismissOnOutside = false,
        footer = {
            Box(
                Modifier.weight(1f)
                    .background(if (dark) Color(0xFF3A2224) else Color(0xFFFFDDE5), RoundedCornerShape(8.dp))
                    .border(1.dp, if (dark) Color(0xFF6B3238) else Color(0xFFFFC2D1), RoundedCornerShape(8.dp))
                    .clickable { confirming = true }
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("放生宠物", fontSize = 16.sp, color = Color(0xFFFF3B30), maxLines = 1)
            }
            WebModalButton("取消", false, Modifier.weight(1f)) { cancel() }
            WebModalButton("保存", true, Modifier.weight(1f)) { save() }
        }
    ) {
        val secondary = MaterialTheme.colorScheme.onSurfaceVariant
        Column(Modifier.verticalScroll(rememberScrollState()).padding(15.dp)) {
            Column(
                Modifier.fillMaxWidth().padding(bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PetImage(
                    image.ifBlank { Pet.EGG }, 76.dp,
                    Modifier.clickable { picker.launch("image/*") }
                )
                Text(
                    name.ifBlank { "(未命名)" },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 10.dp)
                )
                Text(type.ifBlank { "物种" }, fontSize = 14.sp, color = secondary)
            }
            if (pet.hasKind) {
                Column(
                    Modifier.fillMaxWidth()
                        .background(if (dark) Color(0xFF2C2C2E) else Color(0xFFF9F9F9), RoundedCornerShape(8.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatBar("饱食度", pet.hunger, Color(0xFFFD7E14), Color(0xFFFFC107))
                    StatBar("心情值", pet.happiness, Color(0xFF28A745), Color(0xFF20C997))
                    StatBar("对你的亲密度", pet.toUser, Color(0xFFFF8FAB), Color(0xFFFFC3A0))
                    StatBar("对Ta的亲密度", pet.toChar, Color(0xFFA1C4FD), Color(0xFFC2E9FB))
                }
                Column(
                    Modifier.align(Alignment.CenterHorizontally).padding(vertical = 15.dp).widthIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActButton("喂食", Modifier.weight(1f)) { act("feed") }
                        ActButton("玩耍", Modifier.weight(1f)) { act("play") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActButton("抚摸", Modifier.weight(1f)) { act("touch") }
                        ActButton("对话", Modifier.weight(1f)) {
                            if (name.isBlank() || type.isBlank()) unnamed = true else chatting = true
                        }
                    }
                }
                HorizontalDivider(
                    Modifier.padding(bottom = 20.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
            WebLabel("种类 (自由填写)")
            WebField(type, { type = it }, "例如: 小猫, 仓鼠, 太阳花...")
            WebLabel("昵称", Modifier.padding(top = 20.dp))
            WebField(name, { name = it }, "给它起个名字吧")
            WebLabel("初始样子 (Emoji 或 图片URL)", Modifier.padding(top = 20.dp))
            WebField(
                if (image.startsWith("/")) "" else image,
                { image = it },
                "输入一个 Emoji 比如 🐈 或图片链接"
            )
            WebLabel("宠物人设与背景", Modifier.padding(top = 20.dp))
            WebField(persona, { persona = it }, "描述一下它的性格和故事，AI会根据这个来扮演它。", lines = 3)
            Row(
                Modifier.fillMaxWidth().padding(top = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("在聊天界面显示", fontSize = 16.sp, color = secondary, modifier = Modifier.weight(1f))
                Switch(
                    checked = show,
                    onCheckedChange = { show = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF34C759), checkedThumbColor = Color.White)
                )
            }
            if (show) {
                WebLabel("大小: ${size.roundToInt()}px", Modifier.padding(top = 20.dp))
                Slider(value = size, onValueChange = { size = it }, valueRange = 30f..200f)
            }
        }
    }

    if (chatting) PetChat(cid, pet) { chatting = false }

    if (unnamed) {
        WebAlert("先给你的宠物起个名字和种类吧！") { unnamed = false }
    }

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
private fun StatBar(label: String, value: Int, from: Color, to: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 13.sp, modifier = Modifier.width(88.dp))
        Box(
            Modifier
                .weight(1f)
                .height(16.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                Modifier
                    .fillMaxWidth(value.coerceIn(0, 100) / 100f)
                    .fillMaxHeight()
                    .background(Brush.linearGradient(listOf(from, to)))
            )
            Text(
                "$value%",
                fontSize = 10.sp,
                lineHeight = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ActButton(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** 和宠物说话的弹窗。 */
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
    val dark = isDarkLook()

    WebModal(
        title = "和${pet.name.ifBlank { pet.type }}的对话",
        onDismiss = onClose,
        heightFraction = 0.8f,
        action = { WebModalAction("关闭", onClose) }
    ) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth()
                .background(if (dark) Color.Black else Color(0xFFF0F2F5))
                .padding(vertical = 10.dp),
            reverseLayout = true
        ) {
            items(pet.history.asReversed()) { line ->
                PetBubble(line, pet, myAvatar, character.first, character.second)
            }
        }
        Row(
            Modifier.fillMaxWidth()
                .background(if (dark) Color(0xFF1C1C1E) else Color(0xFFF7F7F7))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = input,
                onValueChange = { input = it },
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                maxLines = 4,
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box(
                        Modifier
                            .background(if (dark) Color(0xFF2C2C2E) else Color.White, RoundedCornerShape(18.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                            .padding(horizontal = 15.dp, vertical = 8.dp)
                    ) {
                        if (input.isEmpty()) {
                            Text("和它说点什么...", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        inner()
                    }
                }
            )
            Box(
                Modifier.padding(start = 8.dp).height(38.dp).clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF007AFF))
                    .clickable(enabled = !busy && input.isNotBlank()) {
                        val cfg = app.apiSettings.config.value
                        if (cfg.apiKeys.isBlank() || cfg.model.isBlank()) {
                            needApi = true
                        } else {
                            PetFlow.talk(app, cid, input.trim())
                            input = ""
                        }
                    }
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("发送", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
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
    val dark = isDarkLook()
    val shape = if (mine) RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp) else RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
    val back = when {
        mine -> Color(0xFF007AFF)
        dark -> Color(0xFF2C2C2E)
        else -> Color.White
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 7.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!mine) {
            if (line.sender == "char") {
                Avatar(path = charAvatar, name = charName, size = 34.dp)
            } else {
                PetImage(pet.image, 34.dp)
            }
            Box(Modifier.width(10.dp))
        }
        Text(
            line.content,
            fontSize = 16.sp,
            color = if (mine) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(shape)
                .background(back)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        )
        if (mine) {
            Box(Modifier.width(10.dp))
            Avatar(path = myAvatar, name = "我", size = 34.dp)
        }
    }
}
