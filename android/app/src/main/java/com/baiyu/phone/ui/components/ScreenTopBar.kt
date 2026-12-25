package com.baiyu.phone.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 所有页面共用的顶部栏：标题居中，左右各留一个位置。trailing 必须排在最后，别的页面可能把它写在括号外面。
 * 带 subtitle 时（单聊的状态行），名字和状态靠左上下排，右边按钮不会压住名字。
 */
@Composable
fun ScreenTopBar(
    title: String,
    leading: (@Composable () -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    subtitle: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val titleClick = if (onTitleClick != null) Modifier.clickable(onClick = onTitleClick) else Modifier
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(horizontal = 8.dp)
    ) {
        if (subtitle != null) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                leading?.invoke()
                Column(
                    Modifier.weight(1f).padding(horizontal = 8.dp).then(titleClick),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title,
                        fontSize = 17.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    subtitle()
                }
                trailing?.invoke()
            }
        } else {
            Box(Modifier.align(Alignment.CenterStart)) { leading?.invoke() }
            Text(
                text = title,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 72.dp).then(titleClick),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(Modifier.align(Alignment.CenterEnd)) { trailing?.invoke() }
        }
    }
}
