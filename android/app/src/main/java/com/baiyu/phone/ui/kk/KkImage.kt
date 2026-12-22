package com.baiyu.phone.ui.kk

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage

/** 和网页版一样用 pollinations 生图；同一段描述永远是同一张图，所以只用备份描述。 */
internal fun kkImageUrl(prompt: String) =
    "https://image.pollinations.ai/prompt/${Uri.encode(prompt)}?width=512&height=512&nologo=true&seed=${(prompt.hashCode() and 0x7fffffff) % 10000}"

/** 图还没出来或加载失败时，露出底下的替代内容。 */
@Composable
internal fun KkImage(prompt: String, modifier: Modifier, fallback: @Composable () -> Unit = {}) {
    Box(modifier, contentAlignment = Alignment.Center) {
        fallback()
        if (prompt.isNotBlank()) {
            AsyncImage(kkImageUrl(prompt), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        }
    }
}
