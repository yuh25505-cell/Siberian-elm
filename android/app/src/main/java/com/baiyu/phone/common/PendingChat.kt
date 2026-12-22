package com.baiyu.phone.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 别的页面想跳进某个聊天时，把角色编号放这里，页面跳转那边看到就跳过去。 */
object PendingChat {
    var id by mutableStateOf<String?>(null)
}
