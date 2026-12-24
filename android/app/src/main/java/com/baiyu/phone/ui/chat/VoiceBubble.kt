package com.baiyu.phone.ui.chat

import android.content.Context
import android.media.MediaPlayer
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.ui.call.synth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

private val aside = Regex("""\(.*?\)|（.*?）|【.*?】""")

/** 现在展开着的一组对方语音条：ids 是这一组的消息编号，第一条负责念；text 是合起来要念的话；speaker 是说话的人。 */
internal data class VoiceGroup(
    val ids: List<String> = emptyList(),
    val text: String = "",
    val speaker: String = ""
) {
    val head: String? get() = ids.firstOrNull()
}

/** 对方语音条的展开和连续播放，同一时间只有一组。 */
internal object VoiceChain {
    val state = MutableStateFlow(VoiceGroup())

    private val hidden = setOf(MessageType.INNER_VOICE, MessageType.SUMMARY, MessageType.HINT)

    /**
     * 点对方的语音条：已经展开的就停掉并收起；否则从它开始，把后面连着的同一个人的语音条一起展开，
     * 设置过语音就合起来连着念。没设置语音时只展开点的这一条。
     */
    suspend fun toggle(ctx: Context, m: MessageEntity) {
        if (m.id in state.value.ids) {
            state.value = VoiceGroup()
            return
        }
        val speaker = m.sender.ifBlank { m.characterId }
        val cfg = KkStore.get(ctx).monitors.value["voice"]
        val ready = cfg != null && cfg.optString("apiKey").isNotBlank() &&
            cfg.optJSONObject("ids")?.optString(speaker).orEmpty().isNotBlank()
        val list = if (ready) {
            withContext(Dispatchers.IO) { following(ctx, m, speaker) }
        } else {
            listOf(m.id to m.content)
        }
        val text = list.joinToString("，") { it.second.replace(aside, "").trim() }
        state.value = VoiceGroup(list.map { it.first }, text, speaker)
    }

    /** 从点的这条开始，往后连着的同一个人的语音条（编号 对 内容）。遇到别人的话或别的类型就停。 */
    private fun following(ctx: Context, m: MessageEntity, speaker: String): List<Pair<String, String>> {
        val db = (ctx as BaiyuApp).db.openHelper.readableDatabase
        val out = ArrayList<Pair<String, String>>()
        var started = false
        db.query(
            "SELECT id, role, type, content, sender FROM message " +
                "WHERE characterId = ? AND createdAt >= ? AND status = 'done' ORDER BY createdAt, id",
            arrayOf<Any?>(m.characterId, m.createdAt)
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                if (!started) {
                    if (id != m.id) continue
                    started = true
                }
                val type = c.getString(2)
                if (type in hidden) continue
                val who = c.getString(4).orEmpty().ifBlank { m.characterId }
                if (c.getString(1) == "assistant" && type == MessageType.VOICE && who == speaker) {
                    out.add(id to c.getString(3))
                } else {
                    break
                }
            }
        }
        return if (out.isEmpty()) listOf(m.id to m.content) else out
    }
}

/** 展开着的一组语音条，由第一条用 MiniMax 合起来念；收起、换一组、滑出屏幕就停。没设置语音时只看文字。设置和通话里的“声音”是同一份。 */
@Composable
internal fun VoicePlayback(m: MessageEntity) {
    if (m.role == "user") return
    val g by VoiceChain.state.collectAsState()
    if (g.head != m.id) return
    val ctx = LocalContext.current.applicationContext
    DisposableEffect(g) {
        onDispose { if (VoiceChain.state.value == g) VoiceChain.state.value = VoiceGroup() }
    }
    LaunchedEffect(g) {
        val cfg = KkStore.get(ctx).monitors.value["voice"] ?: return@LaunchedEffect
        val voiceId = cfg.optJSONObject("ids")?.optString(g.speaker).orEmpty()
        if (voiceId.isBlank() || cfg.optString("apiKey").isBlank() || g.text.isEmpty()) return@LaunchedEffect
        val player = MediaPlayer()
        try {
            val file = withContext(Dispatchers.IO) { synth(ctx, cfg, g.speaker, voiceId, g.text, "voice_chat") }
            player.setDataSource(file.path)
            player.prepare()
            player.start()
            kotlinx.coroutines.awaitCancellation()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Toast.makeText(ctx, "语音播放失败：${e.message}", Toast.LENGTH_SHORT).show()
        } finally {
            player.release()
        }
    }
}
