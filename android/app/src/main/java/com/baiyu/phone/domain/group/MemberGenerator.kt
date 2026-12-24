package com.baiyu.phone.domain.group

import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import org.json.JSONObject

/** 让 AI 按要求造几个群成员。造出来的和进群的 NPC 一样，只在本群里出现。 */
object MemberGenerator {

    suspend fun generate(cfg: ApiConfig, groupName: String, count: Int, wish: String): List<CharacterEntity> {
        val system = """
# 任务
你是一个群聊成员生成器。请根据用户的要求，为群聊“$groupName”创建${count}个新成员。

# 用户要求:
${wish.ifBlank { "无特殊要求，请自由发挥。" }}

# 核心规则
1.  你生成的每个成员都必须有独特的名字(name)和鲜明的性格人设(persona)。
2.  人设描述要生动、具体，能体现出角色的特点。
3.  【格式铁律】: 你的回复【必须且只能】是一个严格的JSON数组，直接以'['开头, 以']'结尾。数组中的每个元素都是一个代表成员的JSON对象。

# JSON输出格式示例:
[
  {"name": "林风", "persona": "一个阳光开朗的运动系少年，热爱篮球，性格直爽，是团队里的气氛担当。"},
  {"name": "陈雪", "persona": "文静内向的学霸少女，喜欢读书和画画，心思细腻，不善言辞但观察力敏锐。"}
]
"""
        val raw = ChatClient().complete(cfg, system, listOf("user" to "开始生成"))
        val start = raw.indexOf('[')
        val end = raw.lastIndexOf(']')
        require(start >= 0 && end > start) { "AI返回的数据不是有效的数组" }
        val a = JSONArray(raw.substring(start, end + 1))
        val now = System.currentTimeMillis()
        val out = (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name").trim()
            val persona = o.optString("persona").trim()
            if (name.isEmpty() || persona.isEmpty()) return@mapNotNull null
            val id = newId()
            CharacterEntity(
                id = id,
                name = name,
                aiPersona = persona,
                groupMeta = JSONObject().put("npcMember", "gen-$id").toString(),
                updatedAt = now,
                createdAt = now
            )
        }
        require(out.isNotEmpty()) { "AI返回的数据缺少名字或人设" }
        return out.take(count)
    }
}
