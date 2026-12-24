package com.baiyu.phone.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.service.ReplyNotifier
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.RowDivider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 超过 10 分钟还停在“生成中”的消息，当作卡住了。 */
private const val STUCK_MS = 10 * 60 * 1000L

/**
 * 一键修复：清掉已删除角色留下的聊天、卡住的“生成中”消息、群里已经不存在的成员，返回修了几处。
 * 不会动正常的聊天记录。
 */
private suspend fun repairData(app: BaiyuApp): Int {
    var fixed = 0
    withContext(Dispatchers.IO) {
        app.db.runInTransaction(Runnable {
            val db = app.db.openHelper.writableDatabase
            fixed += db.delete("message", "characterId NOT IN (SELECT id FROM characters)", null)
            fixed += db.delete(
                "message",
                "status = 'pending' AND createdAt < ?",
                arrayOf((System.currentTimeMillis() - STUCK_MS).toString())
            )
            val ids = HashSet<String>()
            db.query("SELECT id FROM characters").use { c ->
                while (c.moveToNext()) ids.add(c.getString(0))
            }
            val groups = ArrayList<Pair<String, String>>()
            db.query("SELECT id, members FROM characters WHERE isGroup = 1").use { c ->
                while (c.moveToNext()) groups.add(c.getString(0) to (c.getString(1) ?: ""))
            }
            for ((gid, members) in groups) {
                val all = members.split(",").filter { it.isNotBlank() }
                val kept = all.filter { it in ids }
                if (kept.size != all.size) {
                    db.execSQL("UPDATE characters SET members = ? WHERE id = ?", arrayOf(kept.joinToString(","), gid))
                    fixed += all.size - kept.size
                }
            }
        })
        app.stickers.cleanOrphans()
    }
    return fixed
}

/** 设置页里的“一键修复”和“通知测试”。 */
@Composable
fun MaintenanceSection() {
    val ctx = LocalContext.current
    val app = ctx.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    var askRepair by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun sendTest() {
        val ok = NotificationManagerCompat.from(app).areNotificationsEnabled() && ReplyNotifier(app).test()
        message = if (ok) "已发出一条测试通知，请看通知栏" else "通知被关了，请到系统设置里打开白榆的通知"
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { sendTest() }

    GroupedList {
        GroupedRow("一键修复") { askRepair = true }
        RowDivider()
        GroupedRow("通知测试") {
            val needAsk = Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            if (needAsk) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else sendTest()
        }
    }

    if (askRepair) {
        AppleDialog(
            title = "检查并修复数据？",
            actions = listOf(
                AppleAction("取消") { askRepair = false },
                AppleAction("修复", AppleAction.Style.Bold) {
                    askRepair = false
                    working = true
                    scope.launch {
                        val result = runCatching { repairData(app) }
                        working = false
                        message = result.fold(
                            { if (it > 0) "已修复 $it 处" else "没发现需要修复的问题" },
                            { "修复失败" }
                        )
                    }
                }
            ),
            onDismiss = { askRepair = false }
        )
    }

    if (working) AppleProgressDialog("正在修复")

    message?.let { text ->
        AppleDialog(
            title = text,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }),
            onDismiss = { message = null }
        )
    }
}
