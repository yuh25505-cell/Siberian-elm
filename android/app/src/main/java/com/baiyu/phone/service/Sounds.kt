package com.baiyu.phone.service

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import com.baiyu.phone.data.settings.SoundStore

/** 播放来电铃声和消息提示音。手机静音时由系统决定不出声。 */
object Sounds {
    private var messagePlayer: MediaPlayer? = null

    @Synchronized
    fun message(ctx: Context) {
        messagePlayer?.release()
        messagePlayer = play(
            SoundStore.get(ctx).message, AudioAttributes.USAGE_NOTIFICATION, false
        ) {}
        messagePlayer?.setVolume(0.7f, 0.7f)
    }

    /** 开始响铃，返回“停止”的方法。网址放不出来就改用手机默认铃声。 */
    fun ring(ctx: Context): () -> Unit {
        var fallback: Ringtone? = null
        val useSystem = {
            if (fallback == null) {
                fallback = RingtoneManager.getRingtone(
                    ctx, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) fallback?.isLooping = true
                fallback?.play()
            }
        }
        val player = play(
            SoundStore.get(ctx).ringtone, AudioAttributes.USAGE_NOTIFICATION_RINGTONE, true, useSystem
        )
        if (player == null) useSystem()
        return {
            player?.release()
            fallback?.stop()
        }
    }

    private fun play(url: String, usage: Int, loop: Boolean, onFail: () -> Unit): MediaPlayer? {
        val p = MediaPlayer()
        return try {
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(usage).build())
            p.setDataSource(url)
            p.isLooping = loop
            p.setOnPreparedListener { it.start() }
            p.setOnErrorListener { _, _, _ ->
                onFail()
                true
            }
            p.prepareAsync()
            p
        } catch (e: Exception) {
            p.release()
            null
        }
    }
}
