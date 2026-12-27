package com.baiyu.phone.domain.call

/** 通话页开着真实摄像头时放一个“截一张当前画面”的方法；返回图片路径。 */
object CameraShot {
    @Volatile
    var take: (suspend () -> String?)? = null
}
