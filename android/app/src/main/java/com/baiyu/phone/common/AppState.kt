package com.baiyu.phone.common

/** 记录“用户此刻正在看哪个对话”，正在看的对话回复完不用弹通知。 */
object AppState {
    @Volatile
    var openChatId: String? = null
}
