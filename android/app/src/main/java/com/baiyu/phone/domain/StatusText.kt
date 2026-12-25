package com.baiyu.phone.domain

/**
 * 单聊里对方的状态文字。AI更新的状态记在消息里；我手动改的记在 LookStore 的 picks 里（跟着备份走），
 * 同时记下改的时候AI那边的状态是什么：之后AI又换了状态，就以AI的为准。
 */
object StatusText {
    const val DEFAULT = "在线"

    fun key(cid: String) = "status:$cid"

    /** 要保存的值。开头的 @ 是为了备份时不会被当成图片路径。 */
    fun edited(latest: String?, text: String): String =
        "@${latest.orEmpty()}\t${text.trim().ifEmpty { DEFAULT }}"

    /** 现在该显示的状态。 */
    fun of(pick: String?, latest: String?): String {
        val parts = pick.orEmpty().split('\t', limit = 2)
        val manual = if (parts.size == 2 && parts[0] == "@${latest.orEmpty()}") parts[1] else null
        return manual ?: latest?.takeIf { it.isNotBlank() } ?: DEFAULT
    }
}
