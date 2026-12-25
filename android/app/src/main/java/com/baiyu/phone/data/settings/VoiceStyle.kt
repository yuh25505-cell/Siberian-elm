package com.baiyu.phone.data.settings

import org.json.JSONObject

/** 心声里的一项：显示的标题、给AI的指令、标题颜色。 */
data class VoiceItem(val label: String, val prompt: String, val color: String)

/** 一个聊天的心声样式。四项顺序固定：服装、行为、心声、坏心思。card 为空 = 跟随日间/夜间。 */
data class VoiceStyle(
    val items: List<VoiceItem> = DEFAULTS,
    val card: String = "",
    val alpha: Float = 0.7f,
    /** 领养人那一行的文字，{{user}} 换成我的昵称。 */
    val adopter: String = ADOPTER,
    val hideLine: Boolean = false
) {
    fun encode(): String {
        val o = JSONObject().put("card", card).put("alpha", alpha.toDouble())
            .put("adopter", adopter).put("hideLine", hideLine)
        items.forEachIndexed { i, v -> o.put("l$i", v.label).put("p$i", v.prompt).put("c$i", v.color) }
        return o.toString()
    }

    /** 留空的标题和指令用默认值兜底。 */
    fun filled() = copy(adopter = adopter.trim().ifEmpty { ADOPTER }, items = items.mapIndexed { i, v ->
        v.copy(
            label = v.label.trim().ifEmpty { DEFAULTS[i].label },
            prompt = v.prompt.trim().ifEmpty { DEFAULTS[i].prompt }
        )
    })

    companion object {
        const val ADOPTER = "领养人: {{user}}"

        val DEFAULTS = listOf(
            VoiceItem("服装", "详细描述你当前从头到脚的全身服装。", "#E57373"),
            VoiceItem("行为", "描述你当前符合聊天情景的细微动作或表情。", "#81C784"),
            VoiceItem("心声", "描述你此刻丰富、细腻的内心真实想法（50字左右）。", "#64B5F6"),
            VoiceItem("坏心思", "描述你此刻与情境相关的腹黑或色色的坏心思，必须符合人设。", "#BA68C8")
        )

        fun decode(raw: String): VoiceStyle {
            val o = runCatching { JSONObject(raw) }.getOrNull() ?: return VoiceStyle()
            return VoiceStyle(
                DEFAULTS.mapIndexed { i, d ->
                    VoiceItem(o.optString("l$i", d.label), o.optString("p$i", d.prompt), o.optString("c$i", d.color))
                },
                o.optString("card"),
                o.optDouble("alpha", 0.7).toFloat().coerceIn(0f, 1f),
                o.optString("adopter", ADOPTER),
                o.optBoolean("hideLine")
            )
        }
    }
}
