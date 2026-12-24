package com.baiyu.phone.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.ui.components.FieldBlock
import com.baiyu.phone.ui.components.FieldRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar

@Composable
fun ApiSettingsScreen(onDone: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val saved = remember { app.apiSettings.config.value }
    var url by remember { mutableStateOf(saved.baseUrl) }
    var keys by remember { mutableStateOf(saved.apiKeys) }
    var model by remember { mutableStateOf(saved.model) }
    var temperature by remember { mutableStateOf(saved.temperature.toString()) }
    var imageKey by remember { mutableStateOf(saved.imageKey) }
    var nai by remember { mutableStateOf(false) }
    var naiRole by remember { mutableStateOf(false) }
    val gemini = url.trim().trimEnd('/') == ApiConfig.GEMINI_URL

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        ScreenTopBar(
            title = "接口设置",
            trailing = {
                TextButton(onClick = {
                    app.apiSettings.save(
                        ApiConfig(
                            baseUrl = url.trim(),
                            apiKeys = keys.trim(),
                            model = model.trim(),
                            temperature = temperature.trim().toFloatOrNull()?.coerceIn(0f, 2f)
                                ?: ApiConfig.DEFAULT_TEMPERATURE,
                            imageKey = imageKey.trim()
                        )
                    )
                    onDone()
                }) { Text("保存", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
            }
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            ApiPresetSection(url, keys) { u, k ->
                url = u
                keys = k
            }
            GroupedList {
                GroupedRow("兼容接口", !gemini) { if (gemini) url = "" }
                RowDivider()
                GroupedRow("Gemini 官方", gemini) { url = ApiConfig.GEMINI_URL }
            }
            GroupedList {
                FieldRow("地址", url) { url = it }
                RowDivider()
                FieldRow("模型", model) { model = it }
                RowDivider()
                ModelPickerRow(url, keys) { model = it }
                RowDivider()
                FieldRow("温度", temperature, KeyboardType.Decimal) { temperature = it }
            }
            GroupedList {
                FieldBlock("密钥", keys, minLines = 3) { keys = it }
            }
            GroupedList {
                FieldRow("生图密钥", imageKey) { imageKey = it }
                RowDivider()
                GroupedRow("NovelAI 生图", false) { nai = true }
                RowDivider()
                GroupedRow("角色专属提示词", false) { naiRole = true }
            }
        }
    }
    if (nai) NaiPage { nai = false }
    if (naiRole) NaiRolePage { naiRole = false }
}
