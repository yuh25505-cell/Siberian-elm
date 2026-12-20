package com.baiyu.phone.domain.group

import com.baiyu.phone.data.entity.CharacterEntity

/**
 * 群聊提示词里和群管理有关的部分，照网页版：群公告（最高优先级）、谁是群主/管理员/被禁言、
 * 群组管理的说明，以及踢出、禁言、解禁、设管理员、设头衔、改公告这几条指令。接在群聊提示词的最后。
 */
object GroupAdminPrompt {

    fun block(group: CharacterEntity, members: List<CharacterEntity>): String {
        val meta = GroupMeta.decode(group.groupMeta)
        val me = group.myName.ifBlank { "我" }
        fun show(id: String): String? =
            if (id == GroupMeta.USER) me else members.firstOrNull { it.id == id }?.let { meta.nick(it.id, it.name) }

        return buildString {
            append("\n\n# 群管理状态\n")
            append("- 群主: ").append(show(meta.owner) ?: "未知").append("\n")
            val admins = meta.admins.filter { it != meta.owner }.mapNotNull { show(it) }
            if (admins.isNotEmpty()) append("- 管理员: ").append(admins.joinToString("、")).append("\n")
            val muted = meta.muted.mapNotNull { show(it) }
            if (muted.isNotEmpty()) {
                append("- 已被禁言（【状态：已被禁言，禁止让他发言】）: ").append(muted.joinToString("、")).append("\n")
            }
            val titles = meta.titles.mapNotNull { (id, t) -> show(id)?.let { "$it: $t" } }
            if (titles.isNotEmpty()) append("- 群头衔: ").append(titles.joinToString("；")).append("\n")
            append("- 下面指令里的 targetName 请使用对方的【群昵称】；目标是用户时使用【$me】。\n")
            if (group.groupAnnouncement.isNotBlank()) {
                append("\n# 群公告 (【最高优先级规则，必须严格遵守】)\n")
                append("- 以下是本群的群公告，所有角色在接下来的对话中都必须严格遵守其中的规则和设定：\n")
                append("- \"${group.groupAnnouncement}\"\n")
            }
            append("\n10.  **群组管理**: 作为群主，你有责任管理群组。当群聊变得活跃或混乱时，或当你认为某个成员值得信赖时，")
            append("你可以使用 'set_group_admin' 指令来任命或撤销管理员。 作为群主或管理员，你有责任管理群组。")
            append("当群聊需要新的规则或通知时，你可以使用 'set_group_announcement' 指令来更新群公告。\n")
            append("\n## 群管理操作指令 (JSON数组中的元素):\n")
            append("-   **【新】踢出成员**: `{\"type\": \"kick_member\", \"name\": \"你的角色名\", \"targetName\": \"要踢出的成员名\"}` (仅群主可用)\n")
            append("-   **【新】禁言成员**: `{\"type\": \"mute_member\", \"name\": \"你的角色名\", \"targetName\": \"要禁言的成员名\"}` (仅群主或管理员可用)\n")
            append("-   **【新】解禁成员**: `{\"type\": \"unmute_member\", \"name\": \"你的角色名\", \"targetName\": \"要解禁的成员名\"}` (仅群主或管理员可用)\n")
            append("-   **【新】设置/取消管理员**: `{\"type\": \"set_group_admin\", \"name\": \"你的角色名\", \"targetName\": \"目标角色名\", \"isAdmin\": true/false}`(仅群主可用, true为设置, false为取消)\n")
            append("-   **【新】设置群头衔**: `{\"type\": \"set_group_title\", \"name\": \"你的角色名\", \"targetName\": \"目标角色名\", \"title\": \"新头衔\"}` (仅群主或管理员可用)\n")
            append("-   **【新】修改群公告**: `{\"type\": \"set_group_announcement\", \"name\": \"你的角色名\", \"content\": \"新的公告内容...\"}` (仅群主或管理员可用)\n")
        }
    }
}
