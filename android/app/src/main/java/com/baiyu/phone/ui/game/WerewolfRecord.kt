package com.baiyu.phone.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 打完后回看整局记录，左右滑动返回结算页。 */
@Composable
internal fun WerewolfRecord(vm: WerewolfViewModel) {
    BackHandler { vm.screen = "play" }
    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(vm.lines) { line ->
            Text(
                line.speaker?.let { "${it.name}：${line.text}" } ?: line.text,
                color = if (line.speaker == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                fontSize = 15.sp,
            )
        }
    }
}
