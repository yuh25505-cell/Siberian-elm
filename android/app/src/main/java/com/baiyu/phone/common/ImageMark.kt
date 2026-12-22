package com.baiyu.phone.common

/** 聊天记录里夹带图片路径的记号；发给AI前换成真正的图片。 */
object ImageMark {
    private val pattern = Regex("\u0001([^\u0002]*)\u0002")

    fun wrap(path: String): String = "\u0001$path\u0002"

    fun strip(text: String): String = pattern.replace(text, "")

    fun paths(text: String): List<String> = pattern.findAll(text).map { it.groupValues[1] }.toList()
}
