package com.baiyu.phone.ui.settings

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.data.settings.Nai
import com.baiyu.phone.data.settings.NaiSettings
import com.baiyu.phone.ui.components.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val models = listOf(
    "nai-diffusion-4-curated-preview" to "V4.5 Curated",
    "nai-diffusion-4-5-full" to "V4.5 Full",
    "nai-diffusion-3" to "V3 Anime",
)
private val sizes = listOf(
    "512x768" to "纵向 512x768", "768x512" to "横向 768x512", "640x640" to "正方形 640x640",
    "832x1216" to "竖图 832x1216", "1216x832" to "横图 1216x832", "1024x1024" to "方图 1024x1024",
    "1088x1920" to "纵向 1088x1920", "1920x1088" to "风景 1920x1088",
)
private val samplers = listOf(
    "k_euler" to "Euler", "k_euler_ancestral" to "Euler Ancestral",
    "k_dpmpp_2s_ancestral" to "DPM++ 2S Ancestral", "k_dpmpp_2m" to "DPM++ 2M",
    "k_dpmpp_sde" to "DPM++ SDE", "ddim" to "DDIM",
)
private val presets = listOf("0" to "Heavy", "1" to "Light", "2" to "Human Focus", "3" to "None")

private class Choice(val title: String, val items: List<Pair<String, String>>, val current: String, val pick: (String) -> Unit)

@Composable
internal fun NaiPage(onClose: () -> Unit) {
    val context = LocalContext.current
    var s by remember { mutableStateOf(Nai.load(context)) }
    var choice by remember { mutableStateOf<Choice?>(null) }
    var prompt by remember { mutableStateOf("") }
    var negative by remember { mutableStateOf(s.negative) }
    var busy by remember { mutableStateOf(false) }
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var imageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    val download = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val bytes = imageBytes
        if (uri != null && bytes != null) {
            problem = runCatching {
                context.contentResolver.openOutputStream(uri)!!.use { it.write(bytes) }
                "已保存"
            }.getOrDefault("保存失败")
        }
    }
    val scope = rememberCoroutineScope()
    val close = {
        Nai.save(context, s)
        onClose()
    }

    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.statusBarsPadding().imePadding()) {
                ScreenTopBar(
                    title = "NovelAI 生图",
                    trailing = { TextButton(onClick = close) { Text("完成", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) } },
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                    GroupedList {
                        GroupedRow("启用", s.enabled) { s = s.copy(enabled = !s.enabled) }
                        RowDivider()
                        FieldRow("密钥", s.key) { s = s.copy(key = it) }
                        RowDivider()
                        FieldRow("代理地址", s.proxy) { s = s.copy(proxy = it) }
                    }
                    GroupedList {
                        fun label(list: List<Pair<String, String>>, v: String) = list.firstOrNull { it.first == v }?.second ?: v
                        GroupedRow("模型：${label(models, s.model)}", false) {
                            choice = Choice("模型", models, s.model) { s = s.copy(model = it) }
                        }
                        RowDivider()
                        GroupedRow("尺寸：${label(sizes, s.resolution)}", false) {
                            choice = Choice("尺寸", sizes, s.resolution) { s = s.copy(resolution = it) }
                        }
                        RowDivider()
                        GroupedRow("采样器：${label(samplers, s.sampler)}", false) {
                            choice = Choice("采样器", samplers, s.sampler) { s = s.copy(sampler = it) }
                        }
                        RowDivider()
                        GroupedRow("负面预设：${label(presets, s.ucPreset.toString())}", false) {
                            choice = Choice("负面预设", presets, s.ucPreset.toString()) { s = s.copy(ucPreset = it.toInt()) }
                        }
                    }
                    GroupedList {
                        FieldRow("步数", s.steps, KeyboardType.Number) { s = s.copy(steps = it) }
                        RowDivider()
                        FieldRow("引导强度", s.scale, KeyboardType.Decimal) { s = s.copy(scale = it) }
                        RowDivider()
                        FieldRow("种子", s.seed) { s = s.copy(seed = it) }
                        RowDivider()
                        GroupedRow("质量增强", s.quality) { s = s.copy(quality = !s.quality) }
                        RowDivider()
                        GroupedRow("SMEA", s.smea) { s = s.copy(smea = !s.smea) }
                        RowDivider()
                        GroupedRow("SMEA DYN", s.smeaDyn) { s = s.copy(smeaDyn = !s.smeaDyn) }
                    }
                    GroupedList {
                        FieldBlock("默认正面提示词", s.positive, minLines = 3) { s = s.copy(positive = it) }
                        RowDivider()
                        FieldBlock("默认负面提示词", s.negative, minLines = 3) { s = s.copy(negative = it) }
                        RowDivider()
                        GroupedRow("恢复默认", false) {
                            s = NaiSettings(enabled = s.enabled, key = s.key, model = s.model)
                        }
                    }
                    GroupedList {
                        FieldBlock("测试提示词", prompt, minLines = 2) { prompt = it }
                        RowDivider()
                        FieldBlock("测试负面提示词", negative, minLines = 2) { negative = it }
                        RowDivider()
                        GroupedRow(if (busy) "生成中..." else "生成图片", false) {
                            if (busy) return@GroupedRow
                            if (s.key.isBlank()) problem = "请先填写密钥"
                            else if (prompt.isBlank()) problem = "请输入提示词"
                            else {
                                busy = true
                                image = null
                                imageBytes = null
                                Nai.save(context, s)
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val bytes = Nai.generate(s, prompt, negative)
                                            bytes to BitmapFactory.decodeByteArray(bytes, 0, bytes.size)!!.asImageBitmap()
                                        }
                                    }
                                    result.onSuccess { imageBytes = it.first; image = it.second }.onFailure { problem = it.message ?: "生成失败" }
                                    busy = false
                                }
                            }
                        }
                    }
                    image?.let {
                        Image(it, null, Modifier.fillMaxWidth().padding(16.dp), contentScale = ContentScale.FillWidth)
                        GroupedList {
                            GroupedRow("下载图像", false) { download.launch("nai_${System.currentTimeMillis()}.png") }
                        }
                    }
                }
            }
        }
    }

    choice?.let { c ->
        AppleDialog(
            title = c.title,
            actions = c.items.map { (value, name) ->
                AppleAction(name, if (value == c.current) AppleAction.Style.Bold else AppleAction.Style.Normal) {
                    c.pick(value)
                    choice = null
                }
            } + AppleAction("取消") { choice = null },
            onDismiss = { choice = null },
        )
    }
    problem?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好") { problem = null }), onDismiss = { problem = null })
    }
}
