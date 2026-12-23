package com.baiyu.phone.ui.chat

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.paging.compose.LazyPagingItems
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/** 查找聊天记录里点了哪一条，聊天页据此跳过去。 */
object ChatJump {
    val target = MutableStateFlow<MessageEntity?>(null)
}

/** 跳到目标消息，返回正在闪一下的那条消息编号。 */
@Composable
internal fun rememberChatJump(cid: String, listState: LazyListState, items: LazyPagingItems<MessageEntity>): String? {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val target by ChatJump.target.collectAsState()
    var flash by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(target) {
        val m = target ?: return@LaunchedEffect
        if (m.characterId != cid) return@LaunchedEffect
        // 比它新的消息有几条，它在列表里就排第几（和聊天列表用同一套过滤和排序）
        val index = withContext(Dispatchers.IO) {
            app.db.query(
                "SELECT COUNT(*) FROM message WHERE characterId = ? " +
                    "AND type NOT IN ('inner_voice', 'summary', 'hidden_hint') " +
                    "AND (createdAt > ? OR (createdAt = ? AND id > ?))",
                arrayOf<Any?>(cid, m.createdAt, m.createdAt, m.id)
            ).use { c -> if (c.moveToFirst()) c.getInt(0) else -1 }
        }
        // 更早的消息还没读出来时，一页一页往前读
        var tries = 0
        while (index >= items.itemCount && tries < 500) {
            val n = items.itemCount
            if (n > 0) items[n - 1]
            delay(40)
            tries++
        }
        if (index >= 0 && index < items.itemCount) {
            items[index]
            delay(80)
            listState.scrollToItem(index, -(listState.layoutInfo.viewportSize.height / 3))
            flash = m.id
            delay(1500)
            flash = null
        }
        ChatJump.target.value = null
    }
    return flash
}
