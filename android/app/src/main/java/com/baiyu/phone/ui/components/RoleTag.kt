package com.baiyu.phone.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.domain.group.GroupMeta

/** 群里人名旁边的小标签：群主、管理员、头衔、已禁言。 */
enum class RoleKind { Owner, Admin, Title, Muted }

data class RoleTagData(val text: String, val kind: RoleKind)

@Composable
fun RoleTag(tag: RoleTagData) {
    val base = when (tag.kind) {
        RoleKind.Owner -> Color(0xFFFF9500)
        RoleKind.Admin -> Color(0xFF34C759)
        RoleKind.Muted -> MaterialTheme.colorScheme.error
        RoleKind.Title -> MaterialTheme.colorScheme.primary
    }
    Text(
        text = tag.text,
        fontSize = 10.sp,
        color = base,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(base.copy(alpha = 0.14f))
            .padding(horizontal = 4.dp, vertical = 1.dp)
    )
}

/** 一个人在群里的全部标签，顺序：群主/管理员、头衔、已禁言。 */
fun roleTags(meta: GroupMeta, id: String): List<RoleTagData> = buildList {
    if (meta.isOwner(id)) {
        add(RoleTagData("群主", RoleKind.Owner))
    } else if (meta.isAdmin(id)) {
        add(RoleTagData("管理员", RoleKind.Admin))
    }
    val title = meta.title(id)
    if (title.isNotBlank()) add(RoleTagData(title, RoleKind.Title))
    if (meta.isMuted(id)) add(RoleTagData("已禁言", RoleKind.Muted))
}
