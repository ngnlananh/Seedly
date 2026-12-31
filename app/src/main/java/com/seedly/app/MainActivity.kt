package com.seedly.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.seedly.app.reminder.ReminderNotificationManager
import com.seedly.app.settings.AppSettingsTheme
import com.seedly.app.settings.SettingsViewModel
import com.seedly.app.settings.isDark
import com.seedly.app.ui.navigation.SeedlyNavGraph
import com.seedly.app.widget.ACTION_OPEN_HOME
import dagger.hilt.android.AndroidEntryPoint

internal fun shouldOpenHome(intent: Intent?): Boolean =
    intent?.action == ACTION_OPEN_HOME ||
        intent?.getBooleanExtra(ReminderNotificationManager.EXTRA_OPEN_HOME, false) == true

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val settingsViewModel: SettingsViewModel by viewModels()
    private var openHomeSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && shouldOpenHome(intent)) {
            openHomeSignal++
        }
        setContent {
            val saved by settingsViewModel.settings.collectAsState()
            val settings = saved ?: return@setContent
            val dark = settings.isDark()
            LaunchedEffect(dark) {
                val bar = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
            }
            AppSettingsTheme(settings) {
                SeedlyNavGraph(
                    settings = settings,
                    onSettingsChange = settingsViewModel::update,
                    openHomeSignal = openHomeSignal,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (shouldOpenHome(intent)) {
            openHomeSignal++
        }
    }
}
