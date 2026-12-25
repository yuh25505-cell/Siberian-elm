package com.baiyu.phone.domain

/**
 * 单聊里对方的状态文字。AI更新的状态记在消息里；我手动改的记在 LookStore 的 picks 里（跟着备份走），
 * 同时记下改的时候AI那边的状态是什么：之后AI又换了状态，就以AI的为准。
 * AI说自己在忙时，也在 picks 里记下是哪条状态在忙（顶部圆点变灰用）。
 */
object StatusText {
    const val DEFAULT = "在线"

    fun key(cid: String) = "status:$cid"

    fun awayKey(cid: String) = "statusAway:$cid"

    /** 要保存的值。开头的 @ 是为了备份时不会被当成图片路径。 */
    fun edited(latest: String?, text: String): String =
        "@${latest.orEmpty()}\t${text.trim().ifEmpty { DEFAULT }}"

    /** AI更新状态时要记的忙碌标记；不忙就是空的。截取长度要和回复解析里存状态文字的一致。 */
    fun awayValue(text: String, away: Boolean): String = if (away) "@${text.trim().take(30)}" else ""

    /** 现在该显示的状态。 */
    fun of(pick: String?, latest: String?): String =
        manual(pick, latest) ?: latest?.takeIf { it.isNotBlank() } ?: DEFAULT

    /** 对方现在是不是忙碌。手动改过的状态一律不算忙碌（和网页版一样）。 */
    fun away(picks: Map<String, String>, cid: String, latest: String?): Boolean =
        manual(picks[key(cid)], latest) == null && latest != null && picks[awayKey(cid)] == "@$latest"

    private fun manual(pick: String?, latest: String?): String? {
        val parts = pick.orEmpty().split('\t', limit = 2)
        return if (parts.size == 2 && parts[0] == "@${latest.orEmpty()}") parts[1] else null
    }
}
