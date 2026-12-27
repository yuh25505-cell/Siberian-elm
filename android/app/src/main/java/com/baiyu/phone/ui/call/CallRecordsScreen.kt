package com.baiyu.phone.ui.call

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CallRecordEntity
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.domain.call.CallCodec
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.WebPageHeader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 所有通话记录：一张张卡片，新的在前。点开弹出文字稿，长按起名字。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CallRecordsScreen(@Suppress("UNUSED_PARAMETER") onOpenRecord: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: CallRecordsViewModel = viewModel { CallRecordsViewModel(app) }
    val records by vm.records.collectAsStateWithLifecycle()
    val chats by app.characters.everyone().collectAsStateWithLifecycle(emptyList())
    val byId = remember(chats) { chats.associateBy { it.id } }
    var renaming by remember { mutableStateOf<CallRecordEntity?>(null) }
    var opened by remember { mutableStateOf<String?>(null) }
    val back = LocalOnBackPressedDispatcherOwner.current

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        WebPageHeader("所有通话记录", onBack = { back?.onBackPressedDispatcher?.onBackPressed() }) {}
        if (records.isEmpty()) {
            Text(
                "这里还没有通话记录哦~",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 50.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().navigationBarsPadding(),
                contentPadding = PaddingValues(15.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp)
            ) {
                items(records, key = { it.id }) { r ->
                    RecordCard(
                        r, byId,
                        modifier = Modifier.combinedClickable(
                            onClick = { opened = r.id },
                            onLongClick = { renaming = r }
                        )
                    )
                }
            }
        }
    }

    opened?.let { id -> CallRecordDetailScreen(id) { opened = null } }

    renaming?.let { r ->
        AppleInputDialog(
            title = "自定义通话名称",
            initial = r.customName,
            confirmText = "保存",
            onConfirm = { vm.rename(r, it); renaming = null },
            onDismiss = { renaming = null }
        )
    }
}

internal fun callDateText(ms: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(ms))

@Composable
private fun RecordCard(r: CallRecordEntity, byId: Map<String, CharacterEntity>, modifier: Modifier) {
    val people = remember(r.participants) { CallCodec.decodePeople(r.participants) }
    val chatName = byId[r.chatId]?.name ?: "未知会话"
    val accent = MaterialTheme.colorScheme.primary
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .drawBehind { drawRect(accent, size = Size(5.dp.toPx(), size.height)) }
            .then(modifier)
            .padding(start = 20.dp, top = 15.dp, end = 15.dp, bottom = 15.dp)
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(callDateText(r.startedAt), fontSize = 13.sp, color = sub)
            Spacer(Modifier.weight(1f))
            Text(
                CallCodec.durationText(r.duration), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        HorizontalDivider(Modifier.padding(top = 8.dp, bottom = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
        if (r.customName.isNotBlank()) {
            Text(r.customName, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy((-12).dp)) {
                people.forEach {
                    Box(Modifier.border(2.dp, Color.White, CircleShape).padding(2.dp)) {
                        Avatar(byId[it.id]?.avatarPath.orEmpty(), it.name, 32.dp)
                    }
                }
            }
            Text("与 $chatName", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = sub, modifier = Modifier.padding(start = 12.dp))
        }
    }
}
