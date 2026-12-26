package com.baiyu.phone.ui.date

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.date.DateScene
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleDialogFrame

/** 没填图片链接时，按场景名字拼 AI 配图的描述。规则照网页版 getSceneTypeKeywords。 */
private fun sceneImagePrompt(name: String): String {
    val n = name.lowercase()
    fun has(vararg keys: String) = keys.any { it in n }
    val (scene, style) = when {
        has("情趣", "love hotel", "主题酒店", "lovers hotel", "成人旅馆") ->
            "an empty luxurious romantic hotel room interior, with a heart-shaped bed or a round bed, mirrors on the ceiling, neon mood lighting, Jacuzzi in room, sensual and intimate atmosphere" to
                "romantic, luxurious, intimate, playful"
        has("公园", "海滩", "山", "森林", "湖", "花园", "夜市", "路边", "街头", "park", "beach", "mountain", "forest", "lake", "garden", "street") ->
            name to "natural lighting, golden hour, beautiful scenery, serene atmosphere, epic sky, wide angle"
        has("咖啡", "书店", "博物馆", "美术馆", "水族馆", "影院", "酒吧", "cafe", "bookstore", "museum", "gallery", "aquarium", "cinema", "bar") ->
            name to "cozy interior, ambient lighting, warm and inviting, charming decor, detailed background"
        else -> name to "modern aesthetic, elegant decor, luxurious interior, clean, bright"
    }
    val universal = "photorealistic, 4k, hyperrealistic, cinematic lighting, masterpiece, best quality, ultra detailed, no dark elements, romantic, (no humans:1.5), no people, no characters, empty room, no one"
    return "$scene, $style, $universal"
}

/** 创建约会场景：名称、图片链接（可不填）、花费。网址直接存在配图描述这一项里。 */
@Composable
internal fun DateSceneDialog(onCreate: (DateScene) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun create() {
        val n = name.trim()
        val u = url.trim()
        val c = cost.trim().toIntOrNull()
        if (n.isEmpty() || cost.isBlank()) {
            error = "场景名称和花费为必填项！"
        } else if (c == null || c < 0) {
            error = "请输入有效的花费金额！"
        } else if (u.isNotEmpty() && !u.startsWith("http") && !u.startsWith("data:image")) {
            error = "请输入一个有效的网络图片URL！"
        } else {
            onCreate(DateScene(newId(), n, c, u.ifEmpty { sceneImagePrompt(n) }))
        }
    }

    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(AppleAction("取消", onClick = onDismiss), AppleAction("创建", AppleAction.Style.Bold) { create() }),
    ) {
        Text("创建约会场景", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        SceneField(name, "场景名称") { name = it }
        SceneField(url, "图片 URL (可选)", KeyboardType.Uri) { url = it }
        SceneField(cost, "花费 (金币)", KeyboardType.Number) { cost = it }
    }
    error?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }), onDismiss = { error = null })
    }
}

@Composable
private fun SceneField(value: String, hint: String, keyboard: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    Box(
        Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp),
    ) {
        if (value.isEmpty()) Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
            cursorBrush = SolidColor(Rose),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
