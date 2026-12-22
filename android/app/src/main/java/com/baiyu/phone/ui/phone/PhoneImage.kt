package com.baiyu.phone.ui.phone

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** 把相册图片缩小后转成文字存起来。读不出来返回 null。 */
internal suspend fun readPhoneImage(context: Context, uri: Uri, maxSide: Int): String? = withContext(Dispatchers.IO) {
    runCatching {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, size) }
        var sample = 1
        while (maxOf(size.outWidth, size.outHeight) / sample > maxSide) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        val out = ByteArrayOutputStream()
        bitmap!!.compress(Bitmap.CompressFormat.JPEG, 85, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()
}

@Composable
internal fun rememberPhoneImage(text: String): ByteArray? = remember(text) {
    if (text.isEmpty()) null else runCatching { Base64.decode(text, Base64.NO_WRAP) }.getOrNull()
}
