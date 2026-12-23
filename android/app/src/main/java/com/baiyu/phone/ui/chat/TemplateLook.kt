package com.baiyu.phone.ui.chat

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.baiyu.phone.domain.template.PageTemplate
import com.baiyu.phone.domain.template.TplColor
import com.baiyu.phone.domain.template.parseTemplate

/** 当前聊天的页面模板，气泡和头像从这里取样子。 */
val LocalPageTemplate = staticCompositionLocalOf { PageTemplate() }

/** 存下来的模板读不出来时（比如旧备份），用默认样子。 */
fun templateOf(source: String): PageTemplate = runCatching { parseTemplate(source) }.getOrDefault(PageTemplate())

/** 按软件当前实际显示的是日间还是夜间取颜色，跟随系统和手动切换都算数。 */
@Composable
fun TplColor.current(): Color = Color(pick(MaterialTheme.colorScheme.background.luminance() < 0.5f).toInt())
