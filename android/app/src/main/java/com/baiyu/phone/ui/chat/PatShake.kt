package com.baiyu.phone.ui.chat

import android.animation.ObjectAnimator
import android.view.View
import com.baiyu.phone.data.entity.MessageEntity

/** 拍一拍时整个屏幕左右抖一下（和网页版一样：0.4 秒，左右各 3）。 */
internal fun shakeScreen(view: View) {
    val d = view.resources.displayMetrics.density * 3f
    ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0f, -d, d, -d, d, -d, d, -d, d, -d, 0f)
        .setDuration(400)
        .start()
}

/**
 * 认出“我看着的时候刚回过来”的消息，翻旧记录不算。
 * 回复的时间记的是开始等的那一刻，所以不能拿它和现在比：看到“正在等回复”时先记下来，之后来的才算新的。
 * 每条只算一次。
 */
internal object FreshReply {
    private const val WINDOW_MS = 3 * 60 * 1000L
    private val waiting = HashMap<String, Long>()
    private val done = HashSet<String>()

    fun expect(m: MessageEntity) {
        waiting[m.characterId] = m.createdAt
    }

    fun take(m: MessageEntity): Boolean {
        val since = waiting[m.characterId] ?: return false
        return m.role != "user" && m.createdAt >= since &&
            System.currentTimeMillis() - since < WINDOW_MS && done.add(m.id)
    }
}
