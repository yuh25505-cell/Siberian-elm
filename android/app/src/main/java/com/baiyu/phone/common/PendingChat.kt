package com.baiyu.phone.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 别的页面想跳进某个聊天时，把角色编号放这里，页面跳转那边看到就跳过去。 */
object PendingChat {
    var id by mutableStateOf<String?>(null)
}

/** 聊天里点日记提醒卡片：要打开谁的情侣空间；dismiss 用来收起盖在聊天上的空间页。 */
object PendingLovers {
    var cid: String? = null
    var dismiss: (() -> Unit)? = null
}
