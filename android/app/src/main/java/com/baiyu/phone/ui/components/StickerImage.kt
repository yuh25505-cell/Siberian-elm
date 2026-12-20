package com.baiyu.phone.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import java.io.File

/** 显示一个表情的图片：网址直接加载，本地文件按路径加载。 */
@Composable
fun StickerImage(source: String, size: Dp, modifier: Modifier = Modifier) {
    val model: Any = if (source.startsWith("http")) source else File(source)
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}
