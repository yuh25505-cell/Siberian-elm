package com.baiyu.phone.ui.chat

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.domain.template.AvatarStyle
import com.baiyu.phone.domain.template.TopPart
import com.baiyu.phone.ui.components.FramedAvatar

/** 模板自己排的顶部栏：部件按模板里写的顺序从左到右摆。没写“文字”时，菜单靠最右边。 */
@Composable
internal fun ChatTopBar(
    parts: List<TopPart>,
    title: String,
    cid: String,
    isGroup: Boolean,
    avatar: AvatarStyle,
    menu: @Composable () -> Unit,
    onTitle: (() -> Unit)? = null,
    subtitle: (@Composable () -> Unit)? = null
) {
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val hasTitle = TopPart.TITLE in parts
    Row(
        modifier = Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        parts.forEach { part ->
            when (part) {
                TopPart.BACK -> Text(
                    text = "‹",
                    fontSize = 32.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { back?.onBackPressed() }.padding(horizontal = 10.dp)
                )
                TopPart.AVATAR -> if (!isGroup) TopAvatar(cid, avatar)
                TopPart.TITLE -> Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                        .then(if (onTitle != null) Modifier.clickable(onClick = onTitle) else Modifier),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = title,
                        fontSize = 17.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    subtitle?.invoke()
                }
                TopPart.MENU -> {
                    if (!hasTitle) Spacer(Modifier.weight(1f))
                    menu()
                }
            }
        }
    }
}

@Composable
private fun TopAvatar(cid: String, style: AvatarStyle) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val looks by LookStore.get(app).value.collectAsStateWithLifecycle()
    val flow = remember(cid) { app.db.characterDao().observe(cid) }
    val c by flow.collectAsStateWithLifecycle(initialValue = null)
    FramedAvatar(
        c?.avatarPath.orEmpty(), c?.name.orEmpty(), (style.size ?: 32).dp,
        looks.picks[LookStore.aiFrame(cid)].orEmpty(),
        Modifier.padding(horizontal = 4.dp),
        style.radius?.let { RoundedCornerShape(it.dp) } ?: CircleShape
    )
}
