package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.domain.template.CardKind

/** 情侣空间邀请卡片。对方邀请我时，卡片上直接有“残忍拒绝”和“立即开启”。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InviteCard(m: MessageEntity, onTap: () -> Unit, onLongPress: () -> Unit) {
    val mine = m.role == "user"
    val name = rememberCharName(m.characterId)
    val dark = webDark()
    val web = webCardColors()
    val style = LocalPageTemplate.current.card(CardKind.INVITE)
    val shape = style.corner(12)
    val answered = m.extra == "accepted" || m.extra == "rejected"
    val fill = (if (answered) style.doneFill?.current() ?: style.fill?.current() else style.fill?.current()) ?: web.card
    val templateText = style.text?.current()
    Column(
        Modifier
            .width(240.dp)
            .cardFrame(style, shape, SolidColor(fill), web.line)
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("💌", fontSize = 20.sp)
            Text("情侣空间邀请", color = templateText ?: web.sub, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(web.line))
        when {
            m.extra == "accepted" -> Body(
                if (dark) Color(0xFF173825) else Color(0xFFE6FFED),
                "✅ 邀请已同意",
                if (dark) Color(0xFF75D99B) else Color(0xFF198754),
                "你们的情侣空间已成功开启！"
            )
            m.extra == "rejected" -> Body(
                if (dark) Color(0xFF45222A) else Color(0xFFF8D7DA),
                "❌ 邀请被拒绝",
                if (dark) Color(0xFFF1A7AF) else Color(0xFF842029),
                ""
            )
            mine -> Body(
                if (dark) Color(0xFF1C2D3D) else Color(0xFFF0F8FF),
                "已向 $name 发出邀请",
                web.title,
                "等待对方同意..."
            )
            else -> {
                Body(
                    if (dark) Color(0xFF3D2231) else Color(0xFFFFF0F5),
                    "$name 邀请你开启情侣空间",
                    if (dark) Color(0xFFFF8CC0) else Color(0xFFD63384),
                    "开启后可以记录你们的专属回忆哦~"
                )
                Answer(m)
            }
        }
    }
}

@Composable
private fun Body(fill: Color, title: String, titleColor: Color, text: String) {
    val web = webCardColors()
    Column(
        Modifier.fillMaxWidth().background(fill).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = titleColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        if (text.isNotEmpty()) {
            Text(
                text,
                color = web.sub,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun Answer(m: MessageEntity) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: ChatViewModel = viewModel(key = "chat-${m.characterId}") { ChatViewModel(app, m.characterId) }
    val web = webCardColors()
    val dark = webDark()
    val shape = RoundedCornerShape(8.dp)
    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier
                .weight(1f)
                .clip(shape)
                .background(if (dark) Color(0xFF3A3A3C) else Color(0xFFF8F9FA))
                .border(1.5.dp, if (dark) Color(0xFF545458) else Color(0xFFCED4DA), shape)
                .clickable { vm.respondInvite(m, false) }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) { Text("残忍拒绝", color = web.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
        Box(
            Modifier
                .weight(1f)
                .clip(shape)
                .background(Color(0xFFD63384))
                .border(1.5.dp, Color(0xFFB02A6E), shape)
                .clickable { vm.respondInvite(m, true) }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) { Text("立即开启", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
    }
}
