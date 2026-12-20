package com.baiyu.phone.domain.group

import androidx.room.withTransaction
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType

/**
 * 群管理的业务流程：用户在界面上操作、AI在回复里下指令，走的是同一套权限规则（照网页版）：
 * 设管理员/转让群主只有群主；踢人：AI只有群主，用户是群主或管理员（管理员不能踢管理员和群主）；
 * 禁言：群主可以禁言除自己外的所有人，管理员只能禁言普通成员；解禁、头衔、改公告：群主或管理员。
 * 每次成功操作，聊天里多一条居中的系统提示（同时也会写进发给AI的历史，让AI知道发生了什么）。
 */
class GroupAdminFlow(private val db: AppDatabase) {

    private class Ctx(val group: CharacterEntity, val members: List<CharacterEntity>, val meta: GroupMeta) {
        val me: String get() = group.myName.ifBlank { "我" }

        fun show(id: String): String =
            if (id == GroupMeta.USER) {
                me
            } else {
                members.firstOrNull { it.id == id }?.let { meta.nick(it.id, it.name) } ?: "成员"
            }

        /** 按名字找人：认我的名字、成员的群昵称、成员的本名（不分大小写）。 */
        fun resolve(name: String): String? {
            val n = name.trim()
            if (n.isEmpty()) return null
            if (n == me) return GroupMeta.USER
            return members.firstOrNull { meta.nick(it.id, it.name) == n }?.id
                ?: members.firstOrNull { it.name == n }?.id
                ?: members.firstOrNull { it.name.equals(n, ignoreCase = true) }?.id
        }
    }

    private suspend fun load(cid: String): Ctx? {
        val g = db.characterDao().get(cid) ?: return null
        if (!g.isGroup) return null
        val ms = g.members.split(',').filter { it.isNotBlank() }.mapNotNull { db.characterDao().get(it) }
        return Ctx(g, ms, GroupMeta.decode(g.groupMeta))
    }

    /** 处理AI回复里的群管理指令，返回成功了几条。下指令的人找不到、权限不够、目标找不到的都跳过。 */
    suspend fun applyAi(cid: String, ops: List<GroupOp>, at: Long): Int {
        var done = 0
        ops.forEachIndexed { i, op ->
            val c = load(cid) ?: return done
            val actor = c.members.firstOrNull { it.name == op.actor }
                ?: c.members.firstOrNull { it.name.equals(op.actor, ignoreCase = true) }
            if (actor != null && op.kind in GroupOpKind.AI_KINDS) {
                val target = if (op.kind == GroupOpKind.NOTICE) null else c.resolve(op.target)
                if (act(c, actor.id, op.kind, target, op.on, op.text, at + i)) done++
            }
        }
        return done
    }

    /** 用户在界面上的操作。target 是被操作人的 id（我自己是 "user"）。成功返回 true。 */
    suspend fun byUser(cid: String, kind: String, target: String?, on: Boolean = false, text: String = ""): Boolean {
        val c = load(cid) ?: return false
        return act(c, GroupMeta.USER, kind, target, on, text, System.currentTimeMillis())
    }

    /** 用户给成员改群昵称（不能是空的）。 */
    suspend fun setNick(cid: String, target: String, nick: String): Boolean {
        val c = load(cid) ?: return false
        if (nick.isBlank() || c.members.none { it.id == target }) return false
        db.characterDao().save(c.group.copy(groupMeta = c.meta.withNick(target, nick).encode()))
        return true
    }

    /** 用户改自己的群昵称（就是群里的“我的名字”），聊天里多一条提示。 */
    suspend fun setMyName(cid: String, name: String): Boolean {
        val c = load(cid) ?: return false
        val next = name.trim()
        if (next.isEmpty() || next == c.me) return false
        commit(
            c,
            c.group.copy(myName = next),
            "“${c.me}”将群昵称修改为“$next”",
            GroupMeta.USER,
            System.currentTimeMillis()
        )
        return true
    }

    /** 用户拉新成员进群，聊天里多一条“我邀请 某某 加入了群聊”。 */
    suspend fun addMembers(cid: String, ids: List<String>): Boolean {
        val c = load(cid) ?: return false
        val fresh = ids.distinct().filter { id -> c.members.none { it.id == id } }
        val added = fresh.mapNotNull { db.characterDao().get(it) }.filter { !it.isGroup }
        if (added.isEmpty()) return false
        val all = c.group.members.split(',').filter { it.isNotBlank() } + added.map { it.id }
        val names = added.joinToString("、") { "“${it.name}”" }
        commit(
            c,
            c.group.copy(members = all.joinToString(",")),
            "“${c.me}”邀请 $names 加入了群聊。",
            GroupMeta.USER,
            System.currentTimeMillis()
        )
        return true
    }

    private suspend fun act(
        c: Ctx,
        actor: String,
        kind: String,
        target: String?,
        on: Boolean,
        text: String,
        at: Long
    ): Boolean {
        val meta = c.meta
        val isOwner = meta.isOwner(actor)
        val isAdmin = meta.isAdmin(actor)
        val who = c.show(actor)
        val to = target?.let { c.show(it) }.orEmpty()
        when (kind) {
            GroupOpKind.ADMIN -> {
                if (!isOwner || target == null || meta.isOwner(target)) return false
                val note = "“$who”将“$to”" + if (on) "设为管理员。" else "取消了管理员身份。"
                commit(c, c.group.copy(groupMeta = meta.withAdmin(target, on).encode()), note, actor, at)
            }
            GroupOpKind.KICK -> {
                if (target == null || target == GroupMeta.USER || meta.isOwner(target)) return false
                if (c.members.none { it.id == target }) return false
                val allowed = isOwner || (actor == GroupMeta.USER && isAdmin && !meta.isAdmin(target))
                if (!allowed) return false
                val rest = c.group.members.split(',').filter { it.isNotBlank() && it != target }
                val next = c.group.copy(members = rest.joinToString(","), groupMeta = meta.without(target).encode())
                commit(c, next, "“$who”将“$to”移出了群聊。", actor, at)
            }
            GroupOpKind.MUTE -> {
                if (target == null || meta.isOwner(target)) return false
                val allowed = isOwner || (isAdmin && !meta.isAdmin(target))
                if (!allowed) return false
                commit(c, c.group.copy(groupMeta = meta.withMuted(target, true).encode()), "“$who”将“$to”禁言。", actor, at)
            }
            GroupOpKind.UNMUTE -> {
                if (target == null) return false
                val self = actor == GroupMeta.USER && target == GroupMeta.USER
                if (!isOwner && !isAdmin && !self) return false
                val note = if (self) "“$who”为自己解除了禁言。" else "“$who”解除了“$to”的禁言。"
                commit(c, c.group.copy(groupMeta = meta.withMuted(target, false).encode()), note, actor, at)
            }
            GroupOpKind.TITLE -> {
                if (target == null || (!isOwner && !isAdmin)) return false
                val t = text.trim()
                val note = if (t.isEmpty()) "$who 取消了“$to”的群头衔" else "$who 将“$to”的群头衔修改为“$t”"
                commit(c, c.group.copy(groupMeta = meta.withTitle(target, t).encode()), note, actor, at)
            }
            GroupOpKind.NOTICE -> {
                if (!isOwner && !isAdmin) return false
                commit(c, c.group.copy(groupAnnouncement = text.trim()), "“$who”修改了群公告。", actor, at)
            }
            GroupOpKind.OWNER -> {
                if (!isOwner || target == null || target == actor) return false
                commit(c, c.group.copy(groupMeta = meta.withOwner(target).encode()), "“$who”已将群主转让给“$to”", actor, at)
            }
            else -> return false
        }
        return true
    }

    /** 保存群的新状态，并在聊天里加一条居中的系统提示（和网页版一样复用“拍一拍”那种居中小字）。 */
    private suspend fun commit(c: Ctx, next: CharacterEntity, note: String, actor: String, at: Long) {
        val role = if (actor == GroupMeta.USER) "user" else "assistant"
        db.withTransaction {
            db.characterDao().save(next)
            db.messageDao().save(
                MessageEntity(newId(), c.group.id, role, note, MessageStatus.DONE, at, MessageType.PAT, "", "")
            )
        }
        db.characterDao().touch(c.group.id, note.take(60), at)
    }
}
