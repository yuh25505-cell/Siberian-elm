package com.baiyu.phone.data.tukey

/** 账户大类里的一个类型（现金、储蓄卡…），带一张图标。 */
data class TukeyType(val name: String, val iconUrl: String)

/**
 * 账户大类（普通账户、信用账户…）。isAsset：true 算资产，false 算负债，null 表示要看类型（借出算资产、借入算负债）。
 */
data class TukeyKind(val name: String, val isAsset: Boolean?, val types: List<TukeyType>)

/** 收支分类（餐饮、工资…），带一张图标。 */
data class TukeyCategory(val name: String, val icon: String)

/** 可自定义的配置：支出分类、收入分类、账户大类和类型。 */
data class TukeyConfig(
    val expense: List<TukeyCategory>,
    val income: List<TukeyCategory>,
    val kinds: List<TukeyKind>
)

data class TukeyAccount(
    val id: String,
    val category: String,
    val type: String,
    val name: String,
    val balance: Double,
    val remarks: String
)

/** type：expense（支出）或 income（收入）。accountName 是记账那一刻的账户名字。 */
data class TukeyRecord(
    val id: String,
    val timestamp: Long,
    val type: String,
    val amount: Double,
    val category: String,
    val remarks: String,
    val accountId: String,
    val accountName: String,
    val isRepliedTo: Boolean = false
)

/** 群里的一个角色成员（头像是记账自己存的一份。） */
data class TukeyMember(val id: String, val name: String, val avatar: String, val persona: String)

/** AI 回复设置：每记几笔回一次、谁来回（all 全部 / random 随机 / specific 指定）。 */
data class ReplySettings(
    val threshold: Int = 1,
    val mode: String = "all",
    val randomCount: Int = 1,
    val specificMemberIds: List<String> = emptyList()
)

data class TukeyGroup(
    val name: String,
    val members: List<TukeyMember>,
    val reply: ReplySettings = ReplySettings()
)

/** 群里某个成员对某笔记账的回复。 */
data class TukeyReply(val id: String, val recordId: String, val charId: String, val content: String)

data class TukeySettings(
    val avatar: String = "",
    val username: String = "我",
    val profession: String = "",
    val syncWithTaobao: Boolean = false
)

data class TukeyState(
    val accounts: List<TukeyAccount> = emptyList(),
    val records: List<TukeyRecord> = emptyList(),
    val replies: List<TukeyReply> = emptyList(),
    val group: TukeyGroup? = null,
    val settings: TukeySettings = TukeySettings(),
    val config: TukeyConfig = TukeyCatalog.defaultConfig()
)
