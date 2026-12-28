package com.baiyu.phone.ui.chat

import android.animation.ObjectAnimator
import android.view.View

/** 拍一拍时整个屏幕左右抖一下（和网页版一样：0.4 秒，左右各 3）。 */
internal fun shakeScreen(view: View) {
    val d = view.resources.displayMetrics.density * 3f
    ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0f, -d, d, -d, d, -d, d, -d, d, -d, 0f)
        .setDuration(400)
        .start()
}
