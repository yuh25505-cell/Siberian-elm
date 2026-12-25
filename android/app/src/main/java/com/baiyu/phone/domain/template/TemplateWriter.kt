package com.baiyu.phone.domain.template

import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val GUIDE = """
你在帮用户写聊天页的页面模板。只能用下面列出的标签和项目，别的一律不支持。
只输出模板本身，从 <页面 开始到 </页面> 结束，不要解释。

结构：
<页面 背景>里面可放 <顶部栏> <消息列表> <输入栏> <装饰/>
<顶部栏>：<返回/> <头像 大小(20~40) 圆角(0~20)/> <文字/> <菜单/>
<消息列表>：<对方消息> <我的消息> <卡片/>
<对方消息> 和 <我的消息>：<头像 大小(24~64) 圆角(0~32)/> <气泡 底色 字色 圆角(0~40) 边框色 边框宽(0~6)/>
<卡片 种类(转账、红包、投票、邀请、外卖、链接、定位、分享，可不写) 底色 结束底色 字色 圆角 边框色 边框宽/>
<输入栏>：<加号/> <输入框/> <快捷回复/> <表情/> <等待回复/> <发送/>
<装饰 类型(文字、图形、图片) 内容(文字装饰必填；图片装饰填图片名字) 形状(圆、方) x(0~100) y(0~100) 宽(4~400) 高(4~400) 旋转(-360~360) 缩放(10~300) 透明度(0~100) 颜色 字号(8~96) 层(上、下) 动画(无、淡入、弹跳、呼吸、旋转、飘动)/>，最多 30 个
图片装饰只能保留现在模板里已经有的图片名字，或用户明确说出的图片名字，不要自己编。

写法规则：
每个值都用英文双引号。颜色写成 #RRGGBB，要同时给夜间色就写 "#FFFFFF | 深色:#1C1C1E"，请尽量都给夜间色。
除 <装饰> 和不同种类的 <卡片> 外，同一个标签在同一层只能写一次。
""".trim()

private fun extract(reply: String): String {
    val start = reply.indexOf("<页面")
    val end = reply.lastIndexOf("</页面>")
    return if (start >= 0 && end > start) reply.substring(start, end + "</页面>".length) else reply.trim()
}

/**
 * 按用户的大白话要求，在现有模板上改出一套新模板。AI 写错了会把错误告诉它再写一次，
 * 还是错就抛出 TemplateError。接口出错也会抛出异常。
 */
suspend fun writeTemplate(cfg: ApiConfig, current: String, wish: String, scope: String = ""): String = withContext(Dispatchers.IO) {
    val client = ChatClient()
    val prompt = "$GUIDE\n$scope\n\n现在的模板：\n$current\n\n用户想要：$wish"
    var result = extract(client.complete(cfg, "", listOf("user" to prompt)))
    try {
        parseTemplate(result)
    } catch (e: TemplateError) {
        val fix = "$prompt\n\n你上次写的是：\n$result\n\n它有错：${e.message}。请改好后重新输出完整模板。"
        result = extract(client.complete(cfg, "", listOf("user" to fix)))
        parseTemplate(result)
    }
    result
}
