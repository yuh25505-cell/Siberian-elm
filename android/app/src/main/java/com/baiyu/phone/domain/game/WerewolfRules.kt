package com.baiyu.phone.domain.game

/** 狼人杀的身份、人数配置和胜负判定。照网页版 game-hall.js。 */
enum class WolfRole(val label: String, val icon: String) {
    WOLF("狼人", "🐺"),
    VILLAGER("平民", "🌾"),
    SEER("预言家", "🔮"),
    WITCH("女巫", "🧪"),
    HUNTER("猎人", "🏹"),
    GUARD("守卫", "🛡️"),
    IDIOT("白痴", "🤪"),
}

val wolfConfigs: Map<Int, Map<WolfRole, Int>> = mapOf(
    6 to mapOf(WolfRole.WOLF to 2, WolfRole.VILLAGER to 2, WolfRole.SEER to 1, WolfRole.GUARD to 1),
    9 to mapOf(WolfRole.WOLF to 3, WolfRole.VILLAGER to 3, WolfRole.SEER to 1, WolfRole.WITCH to 1, WolfRole.HUNTER to 1),
    12 to mapOf(
        WolfRole.WOLF to 4, WolfRole.VILLAGER to 4, WolfRole.SEER to 1,
        WolfRole.WITCH to 1, WolfRole.HUNTER to 1, WolfRole.IDIOT to 1,
    ),
)

/** 返回胜利阵营；还没分出胜负返回 null。参数是还活着的人的身份。 */
fun wolfWinner(alive: List<WolfRole>): String? {
    val wolves = alive.count { it == WolfRole.WOLF }
    return when {
        wolves == 0 -> "好人阵营"
        wolves >= alive.size - wolves -> "狼人阵营"
        else -> null
    }
}
