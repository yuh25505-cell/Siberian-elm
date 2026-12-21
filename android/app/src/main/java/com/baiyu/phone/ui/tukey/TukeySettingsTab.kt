package com.baiyu.phone.ui.tukey

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.tukey.TUKEY_DEFAULT_AVATAR
import com.baiyu.phone.data.tukey.TukeyState
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedSwitchRow

/** 记账设置：我的头像、用户名、职业，以及“同步至桃宝余额”开关。改动立即保存。 */
@Composable
internal fun TukeySettingsTab(ts: TukeyState) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    var name by remember { mutableStateOf(ts.settings.username) }
    var profession by remember { mutableStateOf(ts.settings.profession) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) app.avatars.saveFromUri(uri)?.let { app.tukey.setAvatar(it) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TukeyTitle("设置")
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            TukeyImage(
                src = ts.settings.avatar,
                size = 88.dp,
                modifier = Modifier.clickable { picker.launch("image/*") },
                fallback = TUKEY_DEFAULT_AVATAR
            )
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TukeyField("用户名", name, {
                name = it
                app.tukey.updateSettings { s -> s.copy(username = it.ifBlank { "我" }) }
            })
            TukeyField("职业", profession, {
                profession = it
                app.tukey.updateSettings { s -> s.copy(profession = it.trim()) }
            })
        }
        GroupedList {
            GroupedSwitchRow("同步至桃宝余额", ts.settings.syncWithTaobao) { on ->
                app.tukey.updateSettings { it.copy(syncWithTaobao = on) }
            }
        }
    }
}
