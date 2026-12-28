package com.baiyu.phone

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.data.settings.ThemeMode
import com.baiyu.phone.ui.aurora.AuroraOverlay
import com.baiyu.phone.ui.call.CallHost
import com.baiyu.phone.ui.components.BatteryAlert
import com.baiyu.phone.ui.lock.LockOverlay
import com.baiyu.phone.ui.music.FloatingLyrics
import com.baiyu.phone.ui.nav.AppNav
import com.baiyu.phone.ui.theme.BaiyuTheme

class MainActivity : ComponentActivity() {

    private val askNotification =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val pendingChat = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        readIntent(intent)
        if (Build.VERSION.SDK_INT >= 33) {
            askNotification.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val app = application as BaiyuApp
        setContent {
            val mode by app.themeSettings.mode.collectAsStateWithLifecycle()
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DAY -> false
                ThemeMode.NIGHT -> true
            }
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                )
                onDispose { }
            }
            val desktop by app.desktop.value.collectAsStateWithLifecycle()
            LaunchedEffect(desktop.showStatusBar) {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                if (desktop.showStatusBar) bars.show(WindowInsetsCompat.Type.statusBars())
                else bars.hide(WindowInsetsCompat.Type.statusBars())
            }
            val locked = rememberSaveable { mutableStateOf(app.desktop.value.value.lockEnabled) }
            val fontState by app.fonts.value.collectAsStateWithLifecycle()
            val family = remember(fontState) { app.fonts.family(fontState) }
            BaiyuTheme(dark = dark) {
              CompositionLocalProvider(
                LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = family)
              ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(Modifier.fillMaxSize()) {
                        AppNav(
                            openChat = pendingChat.value,
                            onOpenChatHandled = { pendingChat.value = null }
                        )
                        AuroraOverlay()
                        CallHost(onOpenChat = { pendingChat.value = it })
                        FloatingLyrics()
                        BatteryAlert()
                        if (locked.value) {
                            LockOverlay(onUnlocked = { locked.value = false })
                        }
                    }
                }
              }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        intent?.getStringExtra(EXTRA_OPEN_CHAT)?.let { pendingChat.value = it }
    }

    companion object {
        const val EXTRA_OPEN_CHAT = "open_chat"
    }
}
