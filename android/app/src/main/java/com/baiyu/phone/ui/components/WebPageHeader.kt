package com.baiyu.phone.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 网页版子页面顶栏：左返回、中间标题、右边按钮。 */
@Composable
fun WebPageHeader(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(webHeaderBg()).statusBarsPadding()) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 8.dp).height(40.dp)) {
            Box(Modifier.align(Alignment.CenterStart)) { HeaderBack(onBack) }
            Text(
                title,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.Center)
            )
            Box(Modifier.align(Alignment.CenterEnd)) { trailing() }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
