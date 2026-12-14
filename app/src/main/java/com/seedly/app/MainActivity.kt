package com.seedly.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.seedly.app.settings.AppSettingsTheme
import com.seedly.app.settings.SettingsScreen
import com.seedly.app.settings.SettingsViewModel
import com.seedly.app.settings.isDark
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val settingsViewModel: SettingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val saved by settingsViewModel.settings.collectAsState()
            val settings = saved ?: return@setContent
            val dark = settings.isDark()
            LaunchedEffect(dark) {
                val bar = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
            }
            AppSettingsTheme(settings) {
                MainScreen(settings, settingsViewModel::update)
            }
        }
    }
}