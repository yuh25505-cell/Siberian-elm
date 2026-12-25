package com.baiyu.phone.domain.taobao

import android.net.Uri
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.data.taobao.Food
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import java.io.IOException
import java.util.UUID

/** AI 生成和搜索外卖。照网页版 handleGenerateFoodsAI、handleSearchFoodsAI。 */
object FoodAi {
    suspend fun foods(keyword: String, cfg: ApiConfig): List<Food> {
        val task = if (keyword.isBlank()) {
            "请你随机推荐5-8款外卖商品。商品类型必须多样化，可以包含美食、零食、饮料、药品、日用品等。"
        } else {
            "用户搜索了“$keyword”。请你创作一个包含5-8件与它紧密相关的外卖商品列表。"
        }
        val prompt = """
# 任务
你是一个外卖App“饿了么”的编辑。$task

# 核心规则
1. 商品名称要听起来就很好。
2. 你的回复【必须且只能】是一个严格的JSON数组，每个对象包含 "name"（字符串）、"price"（数字）、"restaurant"（虚拟店铺名）、"imagePrompt"（用于文生图的详细英文提示词，诱人的产品图）。

# JSON输出格式示例:
[{"name": "多肉葡萄奶盖茶", "price": 22.0, "restaurant": "奈雪的茶", "imagePrompt": "A cup of grape cheese foam tea, product shot, commercial photography"}]
""".trimIndent()
        val raw = ChatClient().complete(cfg, "", listOf("user" to prompt))
        val s = raw.indexOf('[')
        val e = raw.lastIndexOf(']')
        val a = (if (s >= 0 && e > s) runCatching { JSONArray(raw.substring(s, e + 1)) }.getOrNull() else null)
            ?: throw IOException("AI返回的数据格式不正确，请重试")
        val list = List(a.length()) { a.optJSONObject(it) }.filterNotNull().mapNotNull { o ->
            val name = o.optString("name").trim()
            val price = o.optDouble("price")
            val image = "https://image.pollinations.ai/prompt/${Uri.encode(o.optString("imagePrompt").ifBlank { name })}?nologo=true&width=1024&height=1024"
            if (name.isEmpty() || !price.isFinite() || price <= 0) null
            else Food(UUID.randomUUID().toString(), name, price, image, o.optString("restaurant").trim().ifBlank { "私房小厨" })
        }
        if (list.isEmpty()) throw IOException("AI没有生成有效的商品")
        return list
    }
}
