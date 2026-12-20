package com.baiyu.phone.domain.group

/** 群管理指令的种类。名字和网页版AI指令里的 type 完全一样（转让群主只有用户能做，不给AI）。 */
object GroupOpKind {
    const val ADMIN = "set_group_admin"
    const val KICK = "kick_member"
    const val MUTE = "mute_member"
    const val UNMUTE = "unmute_member"
    const val TITLE = "set_group_title"
    const val NOTICE = "set_group_announcement"
    const val OWNER = "transfer_owner"

    val AI_KINDS = setOf(ADMIN, KICK, MUTE, UNMUTE, TITLE, NOTICE)
}

/**
 * AI回复里的一条群管理指令。actor 是下指令的成员本名，target 是被操作人的群昵称（或我的名字），
 * on 是“设为管理员/取消管理员”，text 是新头衔或新公告。不产生气泡，只改群里的管理信息。
 */
data class GroupOp(
    val kind: String,
    val actor: String,
    val target: String = "",
    val on: Boolean = false,
    val text: String = ""
)
