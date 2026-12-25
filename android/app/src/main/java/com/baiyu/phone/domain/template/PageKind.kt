package com.baiyu.phone.domain.template

/** 聊天页以外能套模板的页面。template 是默认写法，guide 是告诉 AI 这一页能写什么。 */
enum class TemplatePage(val key: String, val title: String, val template: String, val guide: String) {
    DESKTOP(
        "desktop",
        "桌面模板",
        """
<页面 背景="默认">
</页面>
        """.trim(),
        "这是桌面的模板，只能用 <页面 背景> 和里面的 <装饰/>。设了壁纸时壁纸盖住背景色。"
    ),
    SPACE(
        "space",
        "动态模板",
        """
<页面 背景="默认">
  <卡片 底色="默认" 字色="默认" 圆角="16"/>
</页面>
        """.trim(),
        "这是好友动态页的模板，只能用 <页面 背景>、里面的 <装饰/> 和一个 <卡片/>（不写种类，管每条动态的卡片）。"
    )
}
