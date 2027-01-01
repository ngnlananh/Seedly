package com.seedly.app

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.seedly.app.domain.model.AuthState
import com.seedly.app.reminder.NotificationPermissionHelper
import com.seedly.app.settings.AppSettings
import com.seedly.app.ui.home.HomeScreen
import com.seedly.app.ui.home.HomeViewModel
import com.seedly.app.settings.SettingsScreen
import com.seedly.app.ui.list.ActivityListScreen
import com.seedly.app.ui.stats.StatsScreen

private enum class Tab(val route: String, val label: Int, val icon: ImageVector, val selectedIcon: ImageVector) {
    HOME("home", R.string.settings_nav_home, Icons.Outlined.Home, Icons.Filled.Home),
    LIST("list", R.string.settings_nav_list, Icons.Outlined.Checklist, Icons.Filled.Checklist),
    STATS("stats", R.string.settings_nav_stats, Icons.Outlined.BarChart, Icons.Filled.BarChart),
    SETTINGS("settings", R.string.settings_title, Icons.Outlined.Settings, Icons.Filled.Settings)
}

@Composable
fun MainScreen(
    settings: AppSettings,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    authState: AuthState = AuthState.Guest,
    onSignOut: (() -> Unit)? = null,
    openHomeSignal: Int = 0,
    shouldRequestNotificationPermission: Boolean = false,
    onNotificationPermissionRequested: () -> Unit = {}
) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val current = nav.currentBackStackEntryAsState().value?.destination?.route
    val homeViewModel: HomeViewModel = hiltViewModel()
    val activityEditor by homeViewModel.editor.collectAsStateWithLifecycle()

    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val shouldAskForCurrentUser = authState is AuthState.Guest || shouldRequestNotificationPermission

    LaunchedEffect(shouldAskForCurrentUser) {
        if (shouldAskForCurrentUser &&
            !askedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationPermissionHelper.hasRuntimeNotificationPermission(context)
        ) {
            askedNotificationPermission = true
            onNotificationPermissionRequested()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (shouldRequestNotificationPermission) {
            onNotificationPermissionRequested()
        }
    }

    LaunchedEffect(openHomeSignal) {
        if (openHomeSignal > 0 && current != null && current != Tab.HOME.route) {
            nav.navigate(Tab.HOME.route) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Scaffold(
        modifier = if (activityEditor != null && (current == Tab.HOME.route || current == Tab.LIST.route)) Modifier.blur(2.dp) else Modifier,
        bottomBar = {
            SeedlyNavigationBar(current) { tab ->
                nav.navigate(tab.route) {
                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Tab.HOME.route,
            modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
        ) {
            composable(Tab.HOME.route) { HomeScreen(homeViewModel, activityEditor, settings.zone) }
            composable(Tab.LIST.route) { ActivityListScreen(homeViewModel, settings.zone) }
            composable(Tab.STATS.route) { StatsScreen(settings.zone, settings.firstDay) }
            composable(Tab.SETTINGS.route) { SettingsScreen(settings, onChange, authState, onSignOut) }
        }
    }
}

@Composable
private fun SeedlyNavigationBar(current: String?, onSelect: (Tab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().background(colors.surfaceContainer)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets(bottom = 17.dp)))
    ) {
        HorizontalDivider(color = colors.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp).selectableGroup()) {
            Tab.entries.forEach { tab ->
                val selected = (current ?: Tab.HOME.route) == tab.route
                val tint = if (selected) colors.primary else colors.onSurfaceVariant
                Column(
                    Modifier.weight(1f).heightIn(min = 58.dp)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(tab) }),
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val indicator = Modifier.size(48.dp, 28.dp)
                    Box(
                        if (selected) indicator.background(colors.secondaryContainer, CircleShape) else indicator,
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(if (selected) tab.selectedIcon else tab.icon, null, Modifier.size(22.dp), tint)
                    }
                    Text(
                        stringResource(tab.label), color = tint, fontSize = 9.sp, lineHeight = 13.sp,
                        fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp, textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun Placeholder(label: Int) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(stringResource(label))
    }
}
