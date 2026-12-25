package com.baiyu.phone.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.domain.template.PageTemplate
import com.baiyu.phone.domain.template.TemplatePage

/** 某个页面现在用的模板；没改过就是全默认。保存后马上生效。 */
@Composable
internal fun rememberPageTemplate(page: TemplatePage): PageTemplate {
    val context = LocalContext.current.applicationContext
    val store = remember { LookStore.get(context) }
    val looks by store.value.collectAsStateWithLifecycle()
    val source = looks.picks[LookStore.PAGE_TEMPLATE + page.key].orEmpty()
    return remember(source) { templateOf(source) }
}
