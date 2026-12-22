package com.baiyu.phone.domain.kk

import com.baiyu.phone.data.kk.KkGame
import com.baiyu.phone.data.kk.KkHouse
import com.baiyu.phone.data.kk.KkJson
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import org.json.JSONObject
import java.io.IOException

/** 生成房子时要给AI看的角色资料。 */
data class KkRole(val name: String, val persona: String, val worldBooks: String, val recentChat: String)

/** kk查岗的AI请求。照网页版 kk-checkin.js。 */
class KkRunner(private val client: ChatClient) {

    suspend fun generate(cfg: ApiConfig, role: KkRole, includeComputer: Boolean): KkHouse {
        val computerRules = if (includeComputer) """
4.  **【【【电脑生成双重铁律 (内容必须极其详细)】】】**:
    -   **指令一 (数据层 - 拒绝敷衍)**: JSON中**必须**包含 "computer" 对象，且内容必须丰富：
        -   "browser_history": 生成3-5条**非常具体**的搜索记录。不要只写关键词，要写完整的搜索语句或网页标题。必须反映角色最近的烦恼、兴趣或秘密（例如：“如何挽回前任”、“xx游戏全收集攻略”、“治疗失眠的方法”、“深夜emo文案”）。
        -   "movies": 虚构2-3个在电脑D盘里的视频文件名。**必须带后缀**（.mp4, .mkv, .avi）。文件名要符合角色口味（如：好莱坞大片、文艺片、偶像演唱会录屏）。
        -   "steam_games": 虚构3个Steam游戏。包含游戏名和游玩时长。时长要夸张一点，体现宅度或喜好。
        -   "local_files": 虚构2-4个本地文件。**必须包含 "content" 字段**。内容不能是简单的占位符，**必须是具体的**日记片段、未发送的信、工作草稿或代码片段，能体现角色当下的心理活动。
        -   "secret_folder": **必须包含**。这是角色的“潘多拉魔盒”。
            -   "fileName": 必须是一个伪装性很强的文件名（例如：“学习资料.zip”、“系统备份”、“新建文件夹(2)”）。
            -   "content": **核心重点**。根据角色人设（${role.persona}）生成具体的私密内容描述。
                -   如果角色是普通人：可能是羞耻的中二病日记、暗恋对象的偷拍照片、写了一半的玛丽苏小说。
                -   如果角色是反派/特工：可能是犯罪计划、目标档案、机密数据。
                -   **要求：必须具体！不要只写“一些私密文件”！要写出文件名和大致内容！**
    -   **指令二 (物理层)**: 为了让用户能找到这台电脑，你**必须**在【卧室】或【客厅】的 `items` 列表中，**显式添加**一个 `name` 为 **"电脑"** (或 "笔记本电脑") 的物品。
""".trimIndent() else "4. **【指令】**: 本次**不需要**生成电脑数据，JSON中不要包含 \"computer\" 字段。"

        val computerExample = if (includeComputer) """,
  "computer": {
    "browser_history": [ "搜索记录A", "搜索记录B" ],
    "local_files": [ {"fileName": "日记.txt", "content": "..."} ],
    "movies": ["电影A.mkv"],
    "secret_folder": { "fileName": "学习资料.zip", "content": "..." },
    "steam_games": [ {"name": "Elden Ring", "playtime": "300 h"} ]
  }""" else ""

        val prompt = """
# 任务
你是一个顶级的、充满想象力的场景设计师。请根据角色的人设和最近的聊天记录，为角色“${role.name}”设计一个充满细节、符合其身份的住所。你的任务是【一次性】生成所有数据。

# 角色信息
- 角色名: ${role.name}
- 角色人设: ${role.persona}
${role.worldBooks}
- 最近的聊天记录 (供你参考情景):
${role.recentChat}

# 核心规则 (必须严格遵守)
1.  **情景一致性**: 住所的设计、找到的物品都必须严格符合角色的人设、世界观和最近的聊天情景。例如，一个贫穷的角色不应住在豪宅，一个刚失恋的角色可能会找到相关物品。
2.  **区域划分**: 住所必须至少包含【客厅】和【卧室】。你可以根据人设添加其他有趣的区域（如书房、厨房、阳台、地下室等）。
3.  **可翻找物品 (最重要!)**:
    -   每个区域内必须包含3-5个符合该区域特点、且可以被“翻找”的具体地点。例如：客厅可以有“沙发底下”、“茶几抽屉”、“电视柜后面”、“垃圾桶”；卧室可以有“枕头底下”、“衣柜深处”、“床头柜抽屉”。
    -   你【必须】为【每一个】可翻找的物品预设好翻找后能找到的内容("content")。
    -   找到的内容必须充满细节和想象力，可以是普通的物品，也可以是触发剧情的关键线索。**不要总是“什么都没找到”**。
$computerRules
5.  **图片Prompt**: 你必须为住所的【整体外观】以及【每个独立区域】都生成一个用于文生图的、纯英文的、详细的【纯风景或静物】描述。**绝对不能包含人物**。图片风格必须是【唯美的动漫风格 (beautiful anime style art, cinematic lighting, masterpiece)】。

# JSON输出格式 (必须严格遵守，不要添加任何额外说明)
{
  "location": "【例如：市中心的高级公寓顶层】",
  "description": "【对这个住所的整体氛围和风格的简短描述】",
  "locationImagePrompt": "【整体住所外观的英文图片prompt】",
  "areas": {
    "客厅": {
      "description": "【对客厅的详细描述】",
      "imagePrompt": "【客厅的英文图片prompt】",
      "items": [
        {"name": "沙发底下", "content": "找到了一些零食碎屑和一枚遗落的硬币。"},
        {"name": "电脑", "content": "这是一台性能不错的笔记本电脑，屏幕还亮着。"}
      ]
    },
    "卧室": { ... }
  }$computerExample
}
""".trimIndent()
        val house = KkJson.house(ask(cfg.copy(temperature = 0.8f), prompt))
        if (house.areas.isEmpty()) throw IOException("AI返回的数据格式不正确。")
        return house
    }

    /** 继续翻找：只添加新东西，不改旧的。 */
    suspend fun more(cfg: ApiConfig, role: KkRole, house: KkHouse): KkHouse {
        val existing = house.areas.joinToString("\n") { a ->
            "## ${a.name}:\n" + a.items.joinToString("\n") { "- ${it.name}" }
        }
        val prompt = """
# 任务
你是一个场景补充设计师。用户正在对角色“${role.name}”的住所进行【补充翻找】。
你的任务是在【不改变现有结构】的基础上，为【指定的区域】或【电脑】添加2-3个全新的、有趣的、符合人设的可翻找物品或新发现。

# 角色信息
- 人设: ${role.persona}
- 已有房屋数据:
${KkJson.encode(house).toString(2)}
# 已有物品 (请生成与之不同的新物品或发现)
$existing

# 核心规则
1.  **只添加，不修改**: 你只能添加新物品/发现，绝对不能修改或删除已有的数据。
2.  **内容丰富**: 新发现的物品/文件/记录的 "content" 必须充满细节和想象力，不要总是“什么都没找到”。
3.  **格式铁律**: 你的回复【必须且只能】是一个JSON对象，其结构与下方示例完全一致。键是区域名或"computer"，值是一个包含新物品/发现的数组或对象。

# JSON输出格式示例 (只返回【新增】的物品/发现)
{
  "客厅": [ {"name": "书架顶层", "content": "发现一本被遗忘的旧相册。"} ],
  "computer": {
    "local_files": [{"fileName": "一封未发送的邮件.eml", "content": "邮件内容..."}],
    "browser_history": ["P站-插画欣赏"],
    "movies": ["经典电影C.rmvb"],
    "steam_games": [ {"name": "赛博朋克 2077", "playtime": "150 小时"} ]
  }
}
""".trimIndent()
        val o = ask(cfg.copy(temperature = 0.9f), prompt)
        val areas = house.areas.map { a -> a.copy(items = a.items + KkJson.items(o.optJSONArray(a.name))) }
        val add = o.optJSONObject("computer")?.let { KkJson.computer(it) }
        val old = house.computer
        val computer = if (old == null || add == null) old else old.copy(
            browser = old.browser + add.browser,
            movies = old.movies + add.movies,
            files = old.files + add.files,
            games = old.games + add.games,
        )
        return house.copy(areas = areas, computer = computer)
    }

    suspend fun games(cfg: ApiConfig, role: KkRole, existing: List<KkGame>): List<KkGame> {
        val names = existing.joinToString(", ") { it.name }.ifBlank { "无" }
        val prompt = """
# 任务
你是一个游戏数据生成器。请根据角色“${role.name}”的人设，为他/她的Steam游戏库生成2-3款【全新的】PC游戏记录。

# 角色人设
${role.persona}

# 已有游戏 (请不要重复生成以下游戏)
$names

# JSON输出格式 (必须严格遵守)
{
  "steam_games": [
    {"name": "【新游戏名1】", "playtime": "【游玩时长，例如：50 小时】"},
    {"name": "【新游戏名2】", "playtime": "【游玩时长】"}
  ]
}
""".trimIndent()
        val list = KkJson.games(ask(cfg.copy(temperature = 0.9f), prompt).optJSONArray("steam_games"))
        if (list.isEmpty()) throw IOException("AI返回的数据格式不正确。")
        return list
    }

    private suspend fun ask(cfg: ApiConfig, prompt: String): JSONObject {
        val raw = client.complete(cfg, "", listOf("user" to prompt))
        val s = raw.indexOf('{')
        val e = raw.lastIndexOf('}')
        if (s < 0 || e <= s) throw IOException("AI返回的数据格式不正确。")
        return runCatching { JSONObject(raw.substring(s, e + 1)) }
            .getOrElse { throw IOException("AI返回的数据格式不正确。") }
    }
}
