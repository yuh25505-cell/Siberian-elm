package com.baiyu.phone.ui.call

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import com.baiyu.phone.ui.components.ScreenTopBar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 所有通话记录：一张张卡片，新的在前。点开看文字稿，长按起名字。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CallRecordsScreen(onOpenRecord: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: CallRecordsViewModel = viewModel { CallRecordsViewModel(app) }
    val records by vm.records.collectAsStateWithLifecycle()
    val chats by app.characters.all().collectAsStateWithLifecycle(emptyList())
    val byId = remember(chats) { chats.associateBy { it.id } }
    var renaming by remember { mutableStateOf<CallRecordEntity?>(null) }
    var done by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()
    ) {
        ScreenTopBar(title = "所有通话记录")
        if (records.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("这里还没有通话记录哦~", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(records, key = { it.id }) { r ->
                    RecordCard(
                        r, byId,
                        modifier = Modifier.combinedClickable(
                            onClick = { onOpenRecord(r.id) },
                            onLongClick = { renaming = r }
                        )
                    )
                }
            }
        }
    }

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
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(callDateText(r.startedAt), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(CallCodec.durationText(r.duration), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (r.customName.isNotBlank()) {
            Text(r.customName, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                people.forEach { Avatar(byId[it.id]?.avatarPath.orEmpty(), it.name, 32.dp) }
            }
            Text("与 $chatName", fontSize = 16.sp, modifier = Modifier.padding(start = 16.dp))
        }
    }
}
