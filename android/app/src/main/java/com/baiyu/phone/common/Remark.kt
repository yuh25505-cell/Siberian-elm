package com.baiyu.phone.common

import com.baiyu.phone.data.entity.CharacterEntity

/** 备注名：只改显示，AI 不知道。存在 LookStore 的 picks 里，跟着备份走。 */
object Remark {
    fun key(cid: String) = "remark:$cid"

    fun of(picks: Map<String, String>, c: CharacterEntity): String =
        if (c.isGroup) c.name else picks[key(c.id)].orEmpty().ifBlank { c.name }
}
