package com.baiyu.phone.domain.taobao

import android.net.Uri
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.data.taobao.Product
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import java.io.IOException
import java.util.UUID

/** AI 生成商品。照网页版 handleGenerateProductsAI、handleSearchProductsAI。 */
object TaobaoAi {
    suspend fun products(keyword: String, cfg: ApiConfig): List<Product> {
        val task = if (keyword.isBlank()) {
            "请你创作一个包含5-8件商品的列表。商品必须有趣、多样，可以包含服装、零食、家居用品、虚拟物品等。"
        } else {
            "用户搜索了“$keyword”。请你创作一个包含5-8件与它高度相关的商品列表。"
        }
        val prompt = """
# 任务
你是一个虚拟购物App“桃宝”的商品策划师。$task

# 核心规则
1. 为每件商品设置一个合理的分类。
2. 你的回复【必须且只能】是一个严格的JSON数组，每个对象【必须】包含 "name"（字符串）、"price"（数字）、"category"（字符串）、"imagePrompt"（用于文生图的详细英文提示词，描述商品展示图，风格 clean, minimalist, solid color background）。

# JSON输出格式示例:
[{"name": "会发光的蘑菇小夜灯", "price": 49.9, "category": "家居", "imagePrompt": "A glowing mushroom night light, product shot, minimalist, simple gradient background"}]
""".trimIndent()
        val raw = ChatClient().complete(cfg, "", listOf("user" to prompt))
        val s = raw.indexOf('[')
        val e = raw.lastIndexOf(']')
        val a = (if (s >= 0 && e > s) runCatching { JSONArray(raw.substring(s, e + 1)) }.getOrNull() else null)
            ?: throw IOException("AI返回的数据格式不正确，请重试")
        val list = List(a.length()) { a.optJSONObject(it) }.filterNotNull().mapNotNull { o ->
            val name = o.optString("name").trim()
            val price = o.optDouble("price")
            if (name.isEmpty() || !price.isFinite() || price <= 0) null
            else Product(UUID.randomUUID().toString(), name, price, imageUrl(o.optString("imagePrompt").ifBlank { name }), o.optString("category").trim())
        }
        if (list.isEmpty()) throw IOException("AI没有生成有效的商品")
        return list
    }

    private fun imageUrl(prompt: String) =
        "https://image.pollinations.ai/prompt/${Uri.encode(prompt)}?nologo=true&width=1024&height=1024"
}
