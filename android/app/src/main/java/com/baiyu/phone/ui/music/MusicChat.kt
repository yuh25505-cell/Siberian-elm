package com.baiyu.phone.ui.music

import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.music.MusicStore
import com.baiyu.phone.ui.aurora.AuroraSession
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 一起听时告诉角色在放什么，并执行角色的切歌指令。 */
internal object MusicChat {
    private val scope = MainScope()

    /** 发给角色的实时情景：一起听的歌，加上漫游共赏正在看的内容。 */
    fun prompt(app: BaiyuApp, cid: String): String = music(app, cid) + AuroraSession.context()

    private fun music(app: BaiyuApp, cid: String): String {
        if (ListenSession.chatId != cid) return ""
        val tracks = MusicStore.get(app).value.value.tracks
        val now = tracks.firstOrNull { it.id == ListenSession.currentId } ?: return ""
        return "\n# 当前音乐情景\n" +
            "- **当前状态**: 你正在和用户一起听歌。\n" +
            "- **正在播放**: 《${now.name}》 - ${now.artist}\n" +
            "- **可用播放列表**: [${tracks.joinToString { it.name }}]\n" +
            "- **你的任务**: 可以根据对话内容和氛围切换到播放列表中的任何一首歌，放进 chatResponse 数组: " +
            "`{\"type\": \"change_music\", \"song_name\": \"歌曲名\"}`\n" +
            lyricContext(now)
    }

    /** 切成功返回 1。 */
    fun apply(app: BaiyuApp, cid: String, name: String, items: List<JSONObject>): Int {
        if (ListenSession.chatId != cid) return 0
        val want = items.lastOrNull { it.optString("type") == "change_music" }?.optString("song_name") ?: return 0
        val track = MusicStore.get(app).value.value.tracks.firstOrNull { it.name.equals(want, ignoreCase = true) } ?: return 0
        scope.launch {
            ListenSession.play(track)
            app.db.messageDao().save(
                MessageEntity(
                    newId(), cid, "assistant", "♪ $name 为你切歌: 《${track.name}》 - ${track.artist}",
                    MessageStatus.DONE, System.currentTimeMillis(), MessageType.PAT
                )
            )
        }
        return 1
    }
}
