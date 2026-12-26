package com.baiyu.phone.ui.taobao

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.taobao.Product
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleDialogFrame
import java.util.UUID

/** 居中弹窗：粘贴分享文案，取「」里的商品名添加商品。图片链接留空就用 AI 生图。 */
@Composable
internal fun LinkAddDialog(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val store = remember { TaobaoStore.get(app) }
    var text by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var image by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var added by remember { mutableStateOf(false) }
    val name = Regex("「(.+?)」").find(text)?.groupValues?.get(1)?.trim().orEmpty()

    message?.let {
        val ok = {
            message = null
            if (added) onClose()
        }
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold, ok)), onDismiss = ok)
        return
    }
    AppleDialogFrame(
        onDismiss = onClose,
        actions = listOf(
            AppleAction("取消", onClick = onClose),
            AppleAction("添加", AppleAction.Style.Bold) {
                val v = price.trim().toDoubleOrNull()
                if (name.isBlank()) {
                    message = "无法识别商品名称！请确保粘贴了包含「商品名」的完整分享文案。"
                } else if (v == null || !v.isFinite() || v <= 0) {
                    message = "请输入有效的价格！"
                } else {
                    val picture = image.trim().ifBlank {
                        "https://image.pollinations.ai/prompt/${Uri.encode("$name, product photo, white background")}?width=1024&height=1024&nologo=true&model=flux"
                    }
                    store.saveProduct(Product(UUID.randomUUID().toString(), name, v, picture, category.trim()))
                    added = true
                    message = "商品已通过链接添加成功！"
                }
            },
        ),
    ) {
        Text(name.ifBlank { "识别链接" }, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        LinkField("粘贴分享文案", text, lines = 4) { text = it }
        LinkField("价格", price, type = KeyboardType.Decimal) { price = it }
        LinkField("图片链接", image, type = KeyboardType.Uri) { image = it }
        LinkField("分类", category) { category = it }
    }
}

@Composable
private fun LinkField(
    hint: String,
    value: String,
    lines: Int = 1,
    type: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit,
) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = lines == 1,
        minLines = lines,
        maxLines = lines,
        keyboardOptions = KeyboardOptions(keyboardType = type),
        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp),
        cursorBrush = SolidColor(Orange),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(10.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(hint, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                inner()
            }
        },
    )
}
