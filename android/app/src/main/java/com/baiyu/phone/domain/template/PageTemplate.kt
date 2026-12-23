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

data class SideStyle(val bubble: BubbleStyle = BubbleStyle(), val avatar: AvatarStyle = AvatarStyle())

/** 没写的项目都是 null，界面上用原来的样子。 */
data class PageTemplate(
    val page: TplColor? = null,
    val other: SideStyle = SideStyle(),
    val mine: SideStyle = SideStyle()
)

class TemplateError(line: Int, reason: String) : Exception("第 $line 行：$reason")

/** 默认模板：就是现在的样子。 */
val DEFAULT_TEMPLATE = """
<页面 背景="默认">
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
</页面>
""".trim()

private const val MAX_LENGTH = 20000

private class Node(val name: String, val line: Int, val attrs: Map<String, String>) {
    val children = ArrayList<Node>()
}

private val CHILDREN = mapOf(
    "页面" to setOf("消息列表"),
    "消息列表" to setOf("对方消息", "我的消息"),
    "对方消息" to setOf("头像", "气泡"),
    "我的消息" to setOf("头像", "气泡")
)

private val ATTRS = mapOf(
    "页面" to setOf("背景"),
    "气泡" to setOf("底色", "字色", "圆角", "边框色", "边框宽"),
    "头像" to setOf("大小", "圆角")
)

fun parseTemplate(source: String): PageTemplate {
    if (source.isBlank()) return PageTemplate()
    if (source.length > MAX_LENGTH) throw TemplateError(1, "模板太长了")
    val root = readTree(normalize(source))
    var other = SideStyle()
    var mine = SideStyle()
    root.children.firstOrNull()?.children?.forEach { side ->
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
        if (side.name == "我的消息") mine = SideStyle(bubble, avatar) else other = SideStyle(bubble, avatar)
    }
    return PageTemplate(color(root, "背景"), other, mine)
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
            if (parent.children.any { it.name == tag }) throw TemplateError(at, "<$tag> 写了两次")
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
