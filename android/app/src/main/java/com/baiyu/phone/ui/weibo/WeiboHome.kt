package com.baiyu.phone.ui.weibo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** 微博外壳：下面五个页签——我的、关注、广场、热搜、角色；“我的”左下角进私信。 */
@Composable
fun WeiboScreen() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var dm by rememberSaveable { mutableStateOf(false) }
    if (dm) {
        WeiboDmScreen { dm = false }
        return
    }
    val tabs = listOf("我的", "关注", "广场", "热搜", "角色")
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> WeiboMineTab()
                1 -> WeiboFollowingTab()
                2 -> WeiboPlazaTab()
                3 -> WeiboHotTab()
                else -> WeiboRolesTab()
            }
            if (tab == 0) {
                Text(
                    "私信",
                    color = WeiboAccent,
                    modifier = Modifier.align(Alignment.BottomStart).padding(20.dp)
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp))
                        .clickable { dm = true }.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding()) {
            tabs.forEachIndexed { i, label ->
                Box(
                    Modifier.weight(1f).clickable { tab = i }.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = if (tab == i) WeiboAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}
