package com.seedly.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.seedly.app.settings.AppSettings
import com.seedly.app.settings.SettingsScreen

@Composable
fun MainScreen(
    settings: AppSettings,
    onChange: ((AppSettings) -> AppSettings) -> Unit
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        R.string.settings_nav_home to Icons.Outlined.Home,
        R.string.settings_nav_list to Icons.Outlined.Checklist,
        R.string.settings_nav_stats to Icons.Outlined.BarChart,
        R.string.settings_title to Icons.Outlined.Settings
    )

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(icon, contentDescription = null) },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding),
            contentAlignment = Alignment.Center
        ) {
            when (tab) {
                // Ba màn để trống: thay Text bằng màn hình thật khi làm xong
                0 -> Text(stringResource(R.string.settings_nav_home))
                1 -> Text(stringResource(R.string.settings_nav_list))
                2 -> Text(stringResource(R.string.settings_nav_stats))
                else -> SettingsScreen(settings, onChange, showBottomBar = false)
            }
        }
    }
}