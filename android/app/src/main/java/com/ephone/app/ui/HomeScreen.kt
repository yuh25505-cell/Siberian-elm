package com.ephone.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(onOpen: (Route) -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Ios.c.bg).statusBarsPadding().padding(horizontal = 28.dp),
    ) {
        Spacer(Modifier.height(48.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            AppIcon("🎭", "小剧场", Color(0xFFAF52DE)) { onOpen(Route.Studio) }
            AppIcon("⚙️", "设置", Color(0xFF8E8E93)) { onOpen(Route.Settings) }
        }
    }
}

@Composable
private fun AppIcon(emoji: String, name: String, color: Color, onClick: () -> Unit) {
    Column(Modifier.tap(onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(64.dp).clip(RoundedCornerShape(15.dp)).background(color),
            contentAlignment = Alignment.Center,
        ) {
            T(emoji, size = 30)
        }
        Spacer(Modifier.height(6.dp))
        T(name, size = 12)
    }
}
