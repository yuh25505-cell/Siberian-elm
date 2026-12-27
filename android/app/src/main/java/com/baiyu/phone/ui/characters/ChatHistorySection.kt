package com.baiyu.phone.ui.characters

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.room.withTransaction
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.domain.reply.BubblePreview
import com.baiyu.phone.service.ReplyService
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** 设定页里的“导出 / 导入聊天记录”两行，单聊和群聊共用。导入会覆盖这个聊天现有的记录。 */
@Composable
internal fun ChatHistorySection(cid: String, name: String, extras: Boolean = true) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    var incoming by remember { mutableStateOf<List<MessageEntity>?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            notice = try {
                export(app, cid, name, uri)
                "导出成功"
            } catch (e: Exception) {
                "导出失败：${e.message}"
            }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            try {
                incoming = read(app, cid, uri)
            } catch (e: Exception) {
                notice = "导入失败：${e.message}"
            }
        }
    }

    if (extras) {
        ChatContextSection(cid)
        SparkRow(cid)
    }

    GroupedList {
        GroupedValueRow("导入聊天记录", "") { importer.launch("*/*") }
        RowDivider()
        GroupedValueRow("导出聊天记录", "") {
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            exporter.launch("[$name]-聊天记录-$date.json")
        }
    }

    GroupedList {
        GroupedActionRow("清空聊天记录", destructive = true) { confirmClear = true }
    }

    if (confirmClear) {
        AppleDialog(
            title = "清空记录",
            message = "确定要清空此聊天的消息和心声吗？（聊天总结将被保留）",
            onDismiss = { confirmClear = false },
            actions = listOf(
                AppleAction("取消") { confirmClear = false },
                AppleAction("清空", AppleAction.Style.Destructive) {
                    confirmClear = false
                    scope.launch {
                        notice = try {
                            clear(app, cid)
                            "聊天消息和心声已清空"
                        } catch (e: Exception) {
                            "清空失败：${e.message}"
                        }
                    }
                }
            )
        )
    }

    incoming?.let { list ->
        AppleDialog(
            title = "确认导入",
            message = "将覆盖与“$name”的全部聊天记录，无法撤销。",
            onDismiss = { incoming = null },
            actions = listOf(
                AppleAction("取消") { incoming = null },
                AppleAction("覆盖", AppleAction.Style.Destructive) {
                    incoming = null
                    scope.launch {
                        notice = try {
                            replace(app, cid, list)
                            "导入成功"
                        } catch (e: Exception) {
                            "导入失败：${e.message}"
                        }
                    }
                }
            )
        )
    }
    notice?.let {
        AppleDialog(title = it, onDismiss = { notice = null }, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null }))
    }
}

private suspend fun export(app: BaiyuApp, cid: String, name: String, uri: Uri) = withContext(Dispatchers.IO) {
    val dao = app.db.messageDao()
    val all = (dao.recentAll(cid, Int.MAX_VALUE) + dao.summaryList(cid)).sortedBy { it.createdAt }
    val history = JSONArray()
    all.forEach {
        history.put(
            JSONObject().put("role", it.role).put("content", it.content).put("status", it.status)
                .put("createdAt", it.createdAt).put("type", it.type).put("extra", it.extra).put("sender", it.sender)
        )
    }
    val out = app.contentResolver.openOutputStream(uri, "wt") ?: error("无法写入文件")
    out.use { it.write(JSONObject().put("characterName", name).put("history", history).toString(2).toByteArray()) }
}

/** 只读文件、不写入。每条都换新编号，避免把别的聊天里的消息挪过来。 */
private suspend fun read(app: BaiyuApp, cid: String, uri: Uri): List<MessageEntity> = withContext(Dispatchers.IO) {
    val input = app.contentResolver.openInputStream(uri) ?: error("无法读取文件")
    val text = input.use { it.readBytes().decodeToString() }.removePrefix("\uFEFF")
    val history = JSONObject(text).optJSONArray("history") ?: error("文件里没有聊天记录")
    (0 until history.length()).map { i ->
        val o = history.getJSONObject(i)
        MessageEntity(
            newId(), cid, o.getString("role"), o.optString("content"),
            o.optString("status", MessageStatus.DONE), o.getLong("createdAt"),
            o.optString("type", MessageType.TEXT), o.optString("extra"), o.optString("sender")
        )
    }
}

private suspend fun clear(app: BaiyuApp, cid: String) {
    ReplyService.stop(app, cid)
    app.db.withTransaction {
        app.db.messageDao().clearChat(cid)
        app.db.characterDao().touch(cid, "", System.currentTimeMillis())
    }
}

private suspend fun replace(app: BaiyuApp, cid: String, list: List<MessageEntity>) {
    ReplyService.stop(app, cid)
    app.db.withTransaction {
        val dao = app.db.messageDao()
        dao.deleteIn(cid)
        dao.saveAll(list)
        val last = list.lastOrNull {
            it.type != MessageType.INNER_VOICE && it.type != MessageType.HINT && it.type != MessageType.SUMMARY
        }
        app.db.characterDao().touch(
            cid,
            last?.let { BubblePreview.of(it.type, it.content).take(60) }.orEmpty(),
            last?.createdAt ?: System.currentTimeMillis()
        )
    }
}
