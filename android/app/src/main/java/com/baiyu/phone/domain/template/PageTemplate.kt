package com.baiyu.phone.domain.template

/** 日间、夜间两个颜色（ARGB）。模板里只写一个时两边一样。 */
data class TplColor(val day: Long, val night: Long) {
    fun pick(dark: Boolean): Long = if (dark) night else day
}

data class BubbleStyle(
    val fill: TplColor? = null,
    val text: TplColor? = null,
    val radius: Int? = null,
    val borderColor: TplColor? = null,
    val borderWidth: Int? = null
)

data class AvatarStyle(val size: Int? = null, val radius: Int? = null)

/** 能单独换样子的卡片种类。 */
enum class CardKind { TRANSFER, RED_PACKET, POLL, INVITE, WAIMAI, LINK, LOCATION, SHARE }

/** 卡片的样子。doneFill 是已收款、已领完、已结束、已回应之后的底色。 */
data class CardStyle(
    val fill: TplColor? = null,
    val doneFill: TplColor? = null,
    val text: TplColor? = null,
    val radius: Int? = null,
    val borderColor: TplColor? = null,
    val borderWidth: Int? = null
)

/**
 * 一边（对方或我）的消息样子。
 * showAvatar：这一边显示不显示头像；avatarOuter：头像是不是贴在屏幕边上（false 就挪到气泡靠中间那一侧）。
 */
data class SideStyle(
    val bubble: BubbleStyle = BubbleStyle(),
    val avatar: AvatarStyle = AvatarStyle(),
    val showAvatar: Boolean = true,
    val avatarOuter: Boolean = true
)

/** 聊天页从上到下的三大块。 */
enum class TplSection { TOP, LIST, INPUT }

/** 顶部栏里能放的部件。 */
enum class TopPart { BACK, AVATAR, TITLE, MENU }

/** 输入栏里能放的部件。 */
enum class InputPart { PLUS, FIELD, QUICK, EMOJI, WAIT, SEND }

enum class DecorKind { TEXT, SHAPE, IMAGE }

enum class DecorShape { CIRCLE, RECT }

enum class DecorAnim { NONE, FADE, BOUNCE, BREATHE, SPIN, FLOAT }

/**
 * 一个装饰。x、y 是左上角在消息区域里的位置（百分比），w、h 是图形和图片的宽高，
 * scale 和 alpha 也是百分比，above 为 true 表示盖在消息上面。图片装饰的 text 是图片素材的名字。
 */
data class TplDecor(
    val kind: DecorKind = DecorKind.TEXT,
    val text: String = "",
    val shape: DecorShape = DecorShape.CIRCLE,
    val x: Int = 0,
    val y: Int = 0,
    val w: Int = 40,
    val h: Int = 40,
    val rotate: Int = 0,
    val scale: Int = 100,
    val alpha: Int = 100,
    val color: TplColor? = null,
    val fontSize: Int = 28,
    val above: Boolean = false,
    val anim: DecorAnim = DecorAnim.NONE
)

val DEFAULT_SECTIONS = listOf(TplSection.TOP, TplSection.LIST, TplSection.INPUT)
val DEFAULT_TOP = listOf(TopPart.TITLE, TopPart.MENU)
val DEFAULT_INPUT = listOf(
    InputPart.PLUS, InputPart.FIELD, InputPart.QUICK, InputPart.EMOJI, InputPart.WAIT, InputPart.SEND
)

/** 没写的项目都是 null，界面上用原来的样子。 */
data class PageTemplate(
    val page: TplColor? = null,
    val other: SideStyle = SideStyle(),
    val mine: SideStyle = SideStyle(),
    val sections: List<TplSection> = DEFAULT_SECTIONS,
    val top: List<TopPart> = DEFAULT_TOP,
    val topAvatar: AvatarStyle = AvatarStyle(),
    val input: List<InputPart> = DEFAULT_INPUT,
    val decors: List<TplDecor> = emptyList(),
    /** 键为 null 的是所有卡片通用的样子。 */
    val cards: Map<CardKind?, CardStyle> = emptyMap()
) {
    /** 某种卡片的样子：单独写的项优先，没写的用通用的。 */
    fun card(kind: CardKind): CardStyle {
        val all = cards[null] ?: CardStyle()
        val one = cards[kind] ?: return all
        return CardStyle(
            one.fill ?: all.fill,
            one.doneFill ?: all.doneFill,
            one.text ?: all.text,
            one.radius ?: all.radius,
            one.borderColor ?: all.borderColor,
            one.borderWidth ?: all.borderWidth
        )
    }
}

class TemplateError(line: Int, reason: String) : Exception("第 $line 行：$reason")

/** 默认模板：就是现在的样子。 */
val DEFAULT_TEMPLATE = """
<页面 背景="默认">
  <顶部栏>
    <文字/>
    <菜单/>
  </顶部栏>
  <消息列表>
    <对方消息>
      <头像 大小="36" 圆角="18"/>
      <气泡 底色="默认" 字色="默认" 圆角="18"/>
    </对方消息>
    <我的消息>
      <头像 大小="36" 圆角="18"/>
      <气泡 底色="默认" 字色="默认" 圆角="18"/>
    </我的消息>
  </消息列表>
  <输入栏>
    <加号/>
    <输入框/>
    <快捷回复/>
    <表情/>
    <等待回复/>
    <发送/>
  </输入栏>
</页面>
""".trim()

private const val MAX_LENGTH = 20000
private const val MAX_DECORS = 30

private class Node(val name: String, val line: Int, val attrs: Map<String, String>) {
    val children = ArrayList<Node>()
}

private val CHILDREN = mapOf(
    "页面" to setOf("顶部栏", "消息列表", "输入栏", "装饰", "卡片"),
    "顶部栏" to setOf("返回", "头像", "文字", "菜单"),
    "消息列表" to setOf("对方消息", "我的消息", "卡片"),
    "对方消息" to setOf("头像", "气泡"),
    "我的消息" to setOf("头像", "气泡"),
    "输入栏" to setOf("加号", "输入框", "快捷回复", "表情", "等待回复", "发送")
)

/** 可以写很多个的标签。 */
private val REPEATABLE = setOf("装饰", "卡片")

private val ATTRS = mapOf(
    "页面" to setOf("背景"),
    "气泡" to setOf("底色", "字色", "圆角", "边框色", "边框宽"),
    "头像" to setOf("大小", "圆角"),
    "卡片" to setOf("种类", "底色", "结束底色", "字色", "圆角", "边框色", "边框宽"),
    "装饰" to setOf(
        "类型", "内容", "形状", "x", "y", "宽", "高", "旋转", "缩放", "透明度", "颜色", "字号", "层", "动画"
    )
)

private val CARD_NAMES = mapOf(
    "转账" to CardKind.TRANSFER,
    "红包" to CardKind.RED_PACKET,
    "投票" to CardKind.POLL,
    "邀请" to CardKind.INVITE,
    "外卖" to CardKind.WAIMAI,
    "链接" to CardKind.LINK,
    "定位" to CardKind.LOCATION,
    "分享" to CardKind.SHARE
)

private val SECTION_NAMES = mapOf(
    "顶部栏" to TplSection.TOP,
    "消息列表" to TplSection.LIST,
    "输入栏" to TplSection.INPUT
)

private val TOP_NAMES = mapOf(
    "返回" to TopPart.BACK,
    "头像" to TopPart.AVATAR,
    "文字" to TopPart.TITLE,
    "菜单" to TopPart.MENU
)

private val INPUT_NAMES = mapOf(
    "加号" to InputPart.PLUS,
    "输入框" to InputPart.FIELD,
    "快捷回复" to InputPart.QUICK,
    "表情" to InputPart.EMOJI,
    "等待回复" to InputPart.WAIT,
    "发送" to InputPart.SEND
)

fun parseTemplate(source: String): PageTemplate {
    if (source.isBlank()) return PageTemplate()
    if (source.length > MAX_LENGTH) throw TemplateError(1, "模板太长了")
    val root = readTree(normalize(source))
    fun child(name: String): Node? = root.children.firstOrNull { it.name == name }
    var other = SideStyle()
    var mine = SideStyle()
    val cards = LinkedHashMap<CardKind?, CardStyle>()
    child("消息列表")?.children?.forEach { n ->
        when (n.name) {
            "我的消息" -> mine = readSide(n)
            "对方消息" -> other = readSide(n)
            else -> readCard(n, cards)
        }
    }
    // 桌面、动态这些页面没有消息列表，卡片直接写在 <页面> 里
    root.children.filter { it.name == "卡片" }.forEach { readCard(it, cards) }
    val topNode = child("顶部栏")
    val topAvatar = topNode?.children?.firstOrNull { it.name == "头像" }?.let {
        AvatarStyle(number(it, "大小", 20..40), number(it, "圆角", 0..20))
    } ?: AvatarStyle()
    val decorNodes = root.children.filter { it.name == "装饰" }
    if (decorNodes.size > MAX_DECORS) throw TemplateError(decorNodes[MAX_DECORS].line, "装饰最多写 $MAX_DECORS 个")
    return PageTemplate(
        page = color(root, "背景"),
        other = other,
        mine = mine,
        sections = readSections(root),
        top = readTop(topNode),
        topAvatar = topAvatar,
        input = readInput(child("输入栏")),
        decors = decorNodes.map { readDecor(it) },
        cards = cards
    )
}

/** 一个 <卡片>：不写“种类”就是所有卡片通用；同一种只能写一次。 */
private fun readCard(n: Node, into: MutableMap<CardKind?, CardStyle>) {
    val kind: CardKind? = pick<CardKind?>(n, "种类", CARD_NAMES, null)
    if (into.containsKey(kind)) throw TemplateError(n.line, "同一种卡片写了两次")
    into[kind] = CardStyle(
        color(n, "底色"), color(n, "结束底色"), color(n, "字色"), number(n, "圆角", 0..40),
        color(n, "边框色"), number(n, "边框宽", 0..6)
    )
}

/** 一个 <装饰>：类型“文字”（表情符号也算文字）、“图形”或“图片”，没写的项用默认值。 */
private fun readDecor(n: Node): TplDecor {
    val kind = pick(
        n, "类型",
        mapOf("文字" to DecorKind.TEXT, "图形" to DecorKind.SHAPE, "图片" to DecorKind.IMAGE),
        DecorKind.TEXT
    )
    val text = n.attrs["内容"].orEmpty()
    if (text.length > 40) throw TemplateError(n.line, "“内容”最多 40 个字")
    if (kind == DecorKind.TEXT && text.isBlank()) throw TemplateError(n.line, "文字装饰要写“内容”")
    if (kind == DecorKind.IMAGE && text.isBlank()) throw TemplateError(n.line, "图片装饰要在“内容”里写图片名字")
    return TplDecor(
        kind = kind,
        text = text,
        shape = pick(n, "形状", mapOf("圆" to DecorShape.CIRCLE, "方" to DecorShape.RECT), DecorShape.CIRCLE),
        x = number(n, "x", 0..100) ?: 0,
        y = number(n, "y", 0..100) ?: 0,
        w = number(n, "宽", 4..400) ?: 40,
        h = number(n, "高", 4..400) ?: 40,
        rotate = number(n, "旋转", -360..360) ?: 0,
        scale = number(n, "缩放", 10..300) ?: 100,
        alpha = number(n, "透明度", 0..100) ?: 100,
        color = color(n, "颜色"),
        fontSize = number(n, "字号", 8..96) ?: 28,
        above = pick(n, "层", mapOf("上" to true, "下" to false), false),
        anim = pick(
            n, "动画",
            mapOf(
                "无" to DecorAnim.NONE, "淡入" to DecorAnim.FADE, "弹跳" to DecorAnim.BOUNCE,
                "呼吸" to DecorAnim.BREATHE, "旋转" to DecorAnim.SPIN, "飘动" to DecorAnim.FLOAT
            ),
            DecorAnim.NONE
        )
    )
}

private fun <T> pick(n: Node, key: String, options: Map<String, T>, default: T): T {
    val v = n.attrs[key]?.trim() ?: return default
    if (v == "默认") return default
    return options[v] ?: throw TemplateError(n.line, "“$key”只能写：${options.keys.joinToString("、")}")
}

/** 对方、我的消息块：头像写不写决定显示不显示；头像写在气泡前面就贴屏幕边，写在后面就挪到气泡靠中间那一侧。 */
private fun readSide(side: Node): SideStyle {
    var avatar = AvatarStyle()
    var bubble = BubbleStyle()
    side.children.forEach { n ->
        if (n.name == "头像") {
            avatar = AvatarStyle(number(n, "大小", 24..64), number(n, "圆角", 0..32))
        } else {
            bubble = BubbleStyle(
                color(n, "底色"), color(n, "字色"), number(n, "圆角", 0..40),
                color(n, "边框色"), number(n, "边框宽", 0..6)
            )
        }
    }
    val names = side.children.map { it.name }
    val avatarAt = names.indexOf("头像")
    val bubbleAt = names.indexOf("气泡")
    return SideStyle(
        bubble = bubble,
        avatar = avatar,
        showAvatar = avatarAt >= 0,
        avatarOuter = avatarAt < 0 || bubbleAt < 0 || avatarAt < bubbleAt
    )
}

/** 三大块按写的顺序从上到下排；没写的补回默认位置：顶部栏在最上、输入栏在最下、消息列表跟在顶部栏后面。 */
private fun readSections(root: Node): List<TplSection> {
    val list = root.children.mapNotNull { SECTION_NAMES[it.name] }.toMutableList()
    if (TplSection.TOP !in list) list.add(0, TplSection.TOP)
    if (TplSection.INPUT !in list) list.add(TplSection.INPUT)
    if (TplSection.LIST !in list) list.add(list.indexOf(TplSection.TOP) + 1, TplSection.LIST)
    return list
}

/** 顶部栏部件从左到右排；漏写“菜单”（进设定的入口）会自动补在最右边。 */
private fun readTop(node: Node?): List<TopPart> {
    if (node == null) return DEFAULT_TOP
    val parts = node.children.mapNotNull { TOP_NAMES[it.name] }.toMutableList()
    if (TopPart.MENU !in parts) parts.add(TopPart.MENU)
    return parts
}

/** 输入栏部件从左到右排；漏写加号、输入框、等待回复、发送会自动补回默认位置。 */
private fun readInput(node: Node?): List<InputPart> {
    if (node == null) return DEFAULT_INPUT
    val parts = node.children.mapNotNull { INPUT_NAMES[it.name] }.toMutableList()
    if (InputPart.PLUS !in parts) parts.add(0, InputPart.PLUS)
    if (InputPart.FIELD !in parts) parts.add(parts.indexOf(InputPart.PLUS) + 1, InputPart.FIELD)
    if (InputPart.WAIT !in parts) parts.add(InputPart.WAIT)
    if (InputPart.SEND !in parts) parts.add(InputPart.SEND)
    return parts
}

/** 手机中文输入法打出来的引号、尖括号、等号也认。 */
private fun normalize(s: String): String {
    val from = "“”＂‘’＜＞／＝"
    val to = "\"\"\"''<>/="
    return buildString(s.length) {
        for (c in s) {
            val i = from.indexOf(c)
            append(if (i < 0) c else to[i])
        }
    }
}

private fun readTree(s: String): Node {
    var i = 0
    var line = 1
    fun peek(): Char? = s.getOrNull(i)
    fun next(): Char {
        val c = s[i++]
        if (c == '\n') line++
        return c
    }
    fun skipSpace() {
        while (peek()?.isWhitespace() == true) next()
    }
    fun name(): String {
        val start = i
        while (peek()?.let { !it.isWhitespace() && it !in "<>/=\"'" } == true) next()
        return s.substring(start, i)
    }

    val stack = ArrayList<Node>()
    var root: Node? = null
    while (true) {
        skipSpace()
        if (i >= s.length) break
        if (s.startsWith("<!--", i)) {
            val end = s.indexOf("-->", i + 4)
            if (end < 0) throw TemplateError(line, "注释少了结尾 -->")
            while (i < end + 3) next()
            continue
        }
        val at = line
        if (next() != '<') throw TemplateError(at, "这里应该是 < 开头")
        if (peek() == '/') {
            next()
            val closing = name()
            skipSpace()
            if (peek() != '>') throw TemplateError(line, "</$closing 后面少了 >")
            next()
            val open = stack.removeLastOrNull() ?: throw TemplateError(at, "多了一个 </$closing>")
            if (open.name != closing) throw TemplateError(at, "这里应该是 </${open.name}>")
            continue
        }
        val tag = name()
        if (tag.isEmpty()) throw TemplateError(at, "< 后面少了名字")
        val attrs = LinkedHashMap<String, String>()
        var selfClosed = false
        while (true) {
            skipSpace()
            val c = peek() ?: throw TemplateError(at, "<$tag 没有写完")
            if (c == '>') {
                next()
                break
            }
            if (c == '/') {
                next()
                if (peek() != '>') throw TemplateError(line, "/ 后面应该是 >")
                next()
                selfClosed = true
                break
            }
            val key = name()
            if (key.isEmpty()) throw TemplateError(line, "<$tag 里有看不懂的符号")
            skipSpace()
            if (peek() != '=') throw TemplateError(line, "“$key”后面少了 =")
            next()
            skipSpace()
            val quote = peek()
            if (quote != '"' && quote != '\'') throw TemplateError(line, "“$key”的值要用引号括起来")
            next()
            val start = i
            while (peek() != quote) {
                if (peek() == null || peek() == '\n') throw TemplateError(line, "“$key”少了后面的引号")
                next()
            }
            val value = s.substring(start, i)
            next()
            if (key !in ATTRS[tag].orEmpty()) throw TemplateError(line, "<$tag> 不支持“$key”")
            if (attrs.put(key, value) != null) throw TemplateError(line, "“$key”写了两次")
        }
        val node = Node(tag, at, attrs)
        val parent = stack.lastOrNull()
        if (parent == null) {
            if (root != null) throw TemplateError(at, "</页面> 后面不能再写东西")
            if (tag != "页面") throw TemplateError(at, "最外面必须是 <页面>")
            root = node
        } else {
            if (tag !in CHILDREN[parent.name].orEmpty()) {
                throw TemplateError(at, "<${parent.name}> 里面不能放 <$tag>")
            }
            if (tag !in REPEATABLE && parent.children.any { it.name == tag }) throw TemplateError(at, "<$tag> 写了两次")
            parent.children.add(node)
        }
        if (!selfClosed) stack.add(node)
    }
    stack.lastOrNull()?.let { throw TemplateError(it.line, "<${it.name}> 少了结尾 </${it.name}>") }
    return root ?: throw TemplateError(1, "最外面必须是 <页面>")
}

private fun number(n: Node, key: String, range: IntRange): Int? {
    val v = n.attrs[key]?.trim() ?: return null
    if (v == "默认") return null
    val number = v.toIntOrNull()
    if (number == null || number !in range) {
        throw TemplateError(n.line, "“$key”要填 ${range.first} 到 ${range.last} 的整数")
    }
    return number
}

private fun color(n: Node, key: String): TplColor? {
    val v = n.attrs[key]?.trim() ?: return null
    if (v == "默认") return null
    val parts = v.split('|').map { it.trim() }
    fun bad(): Nothing = throw TemplateError(n.line, "“$key”的颜色要写成 #FF8800，夜间色写成 | 深色:#333333")
    fun hex(t: String): Long {
        val h = t.removePrefix("#")
        if (!t.startsWith("#") || (h.length != 6 && h.length != 8) || h.any { Character.digit(it, 16) < 0 }) bad()
        return if (h.length == 6) 0xFF000000L or h.toLong(16) else h.toLong(16)
    }
    if (parts.size > 2) bad()
    val day = hex(parts[0])
    if (parts.size == 1) return TplColor(day, day)
    val night = parts[1]
    if (!night.startsWith("深色:") && !night.startsWith("深色：")) bad()
    return TplColor(day, hex(night.substring(3).trim()))
}
