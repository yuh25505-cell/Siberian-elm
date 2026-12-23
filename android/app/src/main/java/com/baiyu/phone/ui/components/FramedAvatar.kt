package com.baiyu.phone.ui.components

import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import java.io.File

private var gifLoader: ImageLoader? = null

/** 能放动图的图片加载器，头像框大多是动图。 */
private fun loader(ctx: Context): ImageLoader = gifLoader ?: ImageLoader.Builder(ctx.applicationContext)
    .components {
        if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
    }
    .build()
    .also { gifLoader = it }

/** 带头像框的头像。框比头像略大并稍微上移，比例同网页版。 */
@Composable
fun FramedAvatar(
    path: String,
    name: String,
    size: Dp,
    frame: String,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape
) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Avatar(path, name, size, shape = shape)
        FrameOverlay(frame, size)
    }
}

/** 只画头像框，盖在别的头像上面用；frame 为空时什么都不画。 */
@Composable
fun FrameOverlay(frame: String, size: Dp) {
    if (frame.isBlank()) return
    val ctx = LocalContext.current
    AsyncImage(
        model = if (frame.startsWith("http")) frame else File(frame),
        contentDescription = null,
        imageLoader = loader(ctx),
        contentScale = ContentScale.FillBounds,
        modifier = Modifier
            .offset(y = -(size * 0.069f))
            .requiredSize(size * 1.1f, size * 1.15f)
    )
}
