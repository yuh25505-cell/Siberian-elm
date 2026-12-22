package com.baiyu.phone.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleProgressDialog

private data class Game(val icon: String, val name: String, val color: Color)

private val games = listOf(
    Game("🐺", "狼人杀", Color(0xFF5856D6)),
    Game("🐢", "海龟汤", Color(0xFF0A9396)),
    Game("📜", "剧本杀", Color(0xFFA2845E)),
    Game("🗣️", "你说我猜", Color(0xFFFF9500)),
    Game("🎲", "心动飞行棋", Color(0xFFFF375F)),
    Game("🕵️", "谁是卧底", Color(0xFF636366)),
)

/** 游戏大厅：大厅和各个游戏在这里切换。 */
@Composable
fun GameHallScreen() {
    val vm: TurtleViewModel = viewModel()
    val guess: GuessViewModel = viewModel()
    val spy: UndercoverViewModel = viewModel()
    val ludo: LudoViewModel = viewModel()
    val wolf: WerewolfViewModel = viewModel()
    val kill: ScriptKillViewModel = viewModel()
    var pending by remember { mutableStateOf<String?>(null) }

    when {
        kill.screen == "setup" -> ScriptKillSetup(kill)
        kill.screen == "play" && kill.summary != null -> ScriptKillResult(kill)
        kill.screen == "play" -> ScriptKillPlay(kill)
        wolf.screen == "setup" -> WerewolfSetup(wolf)
        wolf.screen == "play" && wolf.summary != null -> WerewolfResult(wolf)
        wolf.screen == "play" -> WerewolfPlay(wolf)
        wolf.screen == "record" -> WerewolfRecord(wolf)
        ludo.screen == "banks" -> LudoBankScreen { ludo.screen = "setup" }
        ludo.screen == "setup" -> Box {
            LudoScreen(ludo)
            Text(
                "题库",
                color = Color(0xFFFF375F),
                fontSize = 17.sp,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding()
                    .clickable { ludo.screen = "banks" }.padding(16.dp),
            )
        }
        ludo.screen == "play" && ludo.winner != null && !ludo.busy -> LudoSummary(ludo)
        ludo.screen != "hall" -> LudoScreen(ludo)
        spy.screen != "hall" -> UndercoverScreen(spy)
        guess.screen != "hall" -> GuessScreen(guess)
        vm.screen == "setup" -> TurtleSetupPage(vm)
        vm.screen == "play" -> TurtlePlayPage(vm)
        else -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
            Text(
                "游戏大厅",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(games) { g ->
                    Column(
                        Modifier.height(150.dp).clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(listOf(g.color, g.color.copy(alpha = 0.7f))))
                            .clickable {
                                when (g.name) {
                                    "狼人杀" -> wolf.screen = "setup"
                                    "剧本杀" -> kill.screen = "setup"
                                    "海龟汤" -> vm.screen = "setup"
                                    "你说我猜" -> guess.screen = "setup"
                                    "谁是卧底" -> spy.screen = "setup"
                                    "心动飞行棋" -> ludo.screen = "setup"
                                    else -> pending = g.name
                                }
                            }
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(g.icon, fontSize = 44.sp)
                        Text(g.name, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    pending?.let { name ->
        AppleDialog(
            title = name,
            message = "这个游戏还在迁移中",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { pending = null }),
            onDismiss = { pending = null },
        )
    }
    if (vm.screen == "setup" && vm.busy) AppleProgressDialog("正在准备海龟汤…")
    if (wolf.screen == "play" && wolf.winner != null && wolf.summary == null) AppleProgressDialog("正在生成本局摘要…")
    if (kill.screen == "play" && kill.winner != null && kill.summary == null) AppleProgressDialog("正在生成本局摘要…")
    kill.message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { kill.message = null }), onDismiss = { kill.message = null })
    }
    wolf.message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { wolf.message = null }), onDismiss = { wolf.message = null })
    }
    vm.message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { vm.message = null }), onDismiss = { vm.message = null })
    }
    guess.message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { guess.message = null }), onDismiss = { guess.message = null })
    }
    spy.message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { spy.message = null }), onDismiss = { spy.message = null })
    }
    ludo.message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { ludo.message = null }), onDismiss = { ludo.message = null })
    }
}
