package com.baiyu.phone.common

import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

/** 编辑页的“新建”暗号：页面收到它就当成要新建一条。 */
const val NEW_ID = "new"
