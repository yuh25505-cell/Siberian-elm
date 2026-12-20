package com.baiyu.phone

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {

    private val askNotification =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33) {
            askNotification.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { BaiyuTheme { Home() } }
    }
}

@Composable
fun BaiyuTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content
    )
}

@Composable
private fun Home() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val chats by app.db.chatDao().conversations()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    Surface(modifier = Modifier.fillMaxSize()) {
        Scaffold { inner ->
            Column(modifier = Modifier.padding(inner).padding(16.dp)) {
                Text("白榆", style = MaterialTheme.typography.headlineMedium)
                LazyColumn {
                    items(chats, key = { it.id }) { c ->
                        Text(c.title, modifier = Modifier.padding(vertical = 12.dp))
                    }
                }
            }
        }
    }
}
