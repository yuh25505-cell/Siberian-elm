package com.baiyu.phone.data.backup

import com.baiyu.phone.data.entity.CallRecordEntity
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.entity.StickerCategoryEntity
import com.baiyu.phone.data.entity.StickerEntity
import com.baiyu.phone.data.entity.WorldBookCategoryEntity
import com.baiyu.phone.data.entity.WorldBookEntity
import com.baiyu.phone.data.entity.DEFAULT_SUMMARY_PROMPT
import com.baiyu.phone.domain.NpcCodec
import org.json.JSONObject

/** 每种数据和备份文件里的 JSON 互相转换。缺的项按默认值补，所以旧备份也能导入。 */
object BackupCodec {

    fun character(c: CharacterEntity, refs: FileRefs) = JSONObject()
        .put("id", c.id).put("name", c.name).put("avatarPath", refs.ref(c.avatarPath))
        .put("aiPersona", c.aiPersona).put("myName", c.myName).put("myPersona", c.myPersona)
        .put("maxMemory", c.maxMemory).put("linkedWorldBookIds", c.linkedWorldBookIds)
        .put("isPinned", c.isPinned).put("unreadCount", c.unreadCount)
        .put("lastPreview", c.lastPreview).put("updatedAt", c.updatedAt).put("createdAt", c.createdAt)
        .put("offlineEnabled", c.offlineEnabled).put("offlinePrompt", c.offlinePrompt)
        .put("offlineStyle", c.offlineStyle).put("offlineWordCount", c.offlineWordCount)
        .put("summaryEnabled", c.summaryEnabled).put("summaryAuto", c.summaryAuto)
        .put("summaryCount", c.summaryCount).put("summaryPrompt", c.summaryPrompt)
        .put("summaryLastAt", c.summaryLastAt).put("summaryDue", c.summaryDue)
        .put("isGroup", c.isGroup).put("members", c.members)
        .put("groupAnnouncement", c.groupAnnouncement)
        .put("groupMeta", NpcCodec.mapAvatars(c.groupMeta) { refs.ref(it) })
        .put("visualCall", c.visualCall)
        .put("charCallImage", refs.ref(c.charCallImage)).put("userCallImage", refs.ref(c.userCallImage))
        .put("replyMin", c.replyMin).put("replyMax", c.replyMax)

    fun callRecord(r: CallRecordEntity) = JSONObject()
        .put("id", r.id).put("chatId", r.chatId).put("startedAt", r.startedAt)
        .put("duration", r.duration).put("participants", r.participants)
        .put("transcript", r.transcript).put("customName", r.customName)

    fun callRecord(o: JSONObject) = CallRecordEntity(
        id = o.getString("id"),
        chatId = o.optString("chatId"),
        startedAt = o.optLong("startedAt"),
        duration = o.optInt("duration", 0),
        participants = o.optString("participants"),
        transcript = o.optString("transcript"),
        customName = o.optString("customName")
    )

    fun character(o: JSONObject, file: (String) -> String) = CharacterEntity(
        id = o.getString("id"),
        name = o.optString("name"),
        avatarPath = file(o.optString("avatarPath")),
        aiPersona = o.optString("aiPersona"),
        myName = o.optString("myName"),
        myPersona = o.optString("myPersona"),
        maxMemory = o.optInt("maxMemory", 20),
        linkedWorldBookIds = o.optString("linkedWorldBookIds"),
        isPinned = o.optBoolean("isPinned", false),
        unreadCount = o.optInt("unreadCount", 0),
        lastPreview = o.optString("lastPreview"),
        updatedAt = o.optLong("updatedAt"),
        createdAt = o.optLong("createdAt"),
        offlineEnabled = o.optBoolean("offlineEnabled", false),
        offlinePrompt = o.optString("offlinePrompt"),
        offlineStyle = o.optString("offlineStyle"),
        offlineWordCount = o.optInt("offlineWordCount", 300),
        summaryEnabled = o.optBoolean("summaryEnabled", false),
        summaryAuto = o.optBoolean("summaryAuto", true),
        summaryCount = o.optInt("summaryCount", 20),
        summaryPrompt = o.optString("summaryPrompt", DEFAULT_SUMMARY_PROMPT),
        summaryLastAt = o.optLong("summaryLastAt", 0),
        summaryDue = o.optBoolean("summaryDue", false),
        isGroup = o.optBoolean("isGroup", false),
        members = o.optString("members"),
        groupAnnouncement = o.optString("groupAnnouncement"),
        groupMeta = NpcCodec.mapAvatars(o.optString("groupMeta"), file),
        visualCall = o.optBoolean("visualCall", false),
        charCallImage = file(o.optString("charCallImage")),
        userCallImage = file(o.optString("userCallImage")),
        replyMin = o.optInt("replyMin", 2),
        replyMax = o.optInt("replyMax", 5)
    )

    fun worldBook(b: WorldBookEntity) = JSONObject()
        .put("id", b.id).put("name", b.name).put("content", b.content)
        .put("categoryId", b.categoryId).put("createdAt", b.createdAt)

    fun worldBook(o: JSONObject) = WorldBookEntity(
        o.getString("id"), o.optString("name"), o.optString("content"),
        o.optString("categoryId"), o.optLong("createdAt")
    )

    fun worldBookCategory(c: WorldBookCategoryEntity) =
        JSONObject().put("id", c.id).put("name", c.name).put("createdAt", c.createdAt)

    fun worldBookCategory(o: JSONObject) =
        WorldBookCategoryEntity(o.getString("id"), o.optString("name"), o.optLong("createdAt"))

    fun sticker(s: StickerEntity, refs: FileRefs) = JSONObject()
        .put("id", s.id).put("name", s.name).put("source", refs.ref(s.source))
        .put("kind", s.kind).put("ownerCid", s.ownerCid)
        .put("categoryId", s.categoryId).put("createdAt", s.createdAt)

    fun sticker(o: JSONObject, file: (String) -> String) = StickerEntity(
        id = o.getString("id"),
        name = o.optString("name"),
        source = file(o.optString("source")),
        kind = o.optString("kind"),
        ownerCid = o.optString("ownerCid"),
        categoryId = o.optString("categoryId"),
        createdAt = o.optLong("createdAt")
    )

    fun stickerCategory(c: StickerCategoryEntity) =
        JSONObject().put("id", c.id).put("name", c.name).put("createdAt", c.createdAt)

    fun stickerCategory(o: JSONObject) =
        StickerCategoryEntity(o.getString("id"), o.optString("name"), o.optLong("createdAt"))

    /** 表情和照片消息的“补充内容”里存的是图片路径，要跟着一起带走；别的种类的补充内容原样保存。 */
    fun message(m: MessageEntity, refs: FileRefs) = JSONObject()
        .put("id", m.id).put("characterId", m.characterId).put("role", m.role)
        .put("content", m.content).put("status", m.status).put("createdAt", m.createdAt)
        .put("type", m.type)
        .put("extra", if (hasFile(m.type, m.role, m.extra)) refs.ref(m.extra) else m.extra)
        .put("sender", m.sender)

    private fun hasFile(type: String, role: String, extra: String) =
        type == MessageType.STICKER || (type == MessageType.IMAGE && role == "user" && extra.isNotEmpty()) ||
            (type == MessageType.NAI_IMAGE && extra.isNotEmpty())

    fun message(o: JSONObject, file: (String) -> String): MessageEntity {
        val type = o.optString("type", MessageType.TEXT)
        val extra = o.optString("extra")
        val role = o.optString("role")
        return MessageEntity(
            id = o.getString("id"),
            characterId = o.getString("characterId"),
            role = role,
            content = o.optString("content"),
            status = o.optString("status", "done"),
            createdAt = o.optLong("createdAt"),
            type = type,
            extra = if (hasFile(type, role, extra)) file(extra) else extra,
            sender = o.optString("sender")
        )
    }
}
