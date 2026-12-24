package com.seedly.app.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.google.firebase.auth.FirebaseAuth
import com.seedly.app.R
import com.seedly.app.domain.model.AuthState
import com.seedly.app.reminder.NotificationPermissionHelper
import com.seedly.app.ui.components.SeedlyCard
import com.seedly.app.ui.components.SeedlyListItem
import com.seedly.app.ui.components.SeedlySwitch
import java.time.DayOfWeek

@Composable
fun SettingsScreen(
    s: AppSettings,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    authState: AuthState? = null,
    onSignOut: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val requestNotificationPermissionIfNeeded = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationPermissionHelper.hasRuntimeNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val version = remember {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    }
    val email = when (authState) {
        is AuthState.Authenticated -> authState.user.email ?: authState.user.displayName
        AuthState.Guest, AuthState.Loading, AuthState.Unauthenticated -> null
        null -> FirebaseAuth.getInstance().currentUser?.email
    }
    val isDark = s.isDark()
    val zones = listOf(
        "", "Asia/Ho_Chi_Minh", "Asia/Bangkok", "Asia/Tokyo", "Europe/London", "America/New_York"
    )

    Scaffold { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(text(R.string.settings_title), fontSize = 24.sp, fontWeight = FontWeight.Bold)

            Section(text(R.string.settings_appearance)) {
                SettingRow(
                    Icons.Outlined.DarkMode,
                    text(R.string.settings_dark), text(R.string.settings_dark_sub)
                ) {
                    AppSwitch(isDark) { on ->
                        onChange { it.copy(themeMode = if (on) ThemeMode.DARK else ThemeMode.LIGHT) }
                    }
                }
                HorizontalDivider()
                SettingRow(
                    Icons.Outlined.Palette,
                    text(R.string.settings_color), text(R.string.settings_color_sub)
                ) {
                    ColorDots(s.accent) { accent -> onChange { it.copy(accent = accent) } }
                }
            }

            Section(text(R.string.settings_notifications)) {
                SettingRow(
                    Icons.Outlined.NotificationsActive,
                    text(R.string.settings_reminder), text(R.string.settings_reminder_sub)
                ) {
                    val hour = s.reminderMinutes / 60
                    val minute = s.reminderMinutes % 60
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            onClick = {
                                TimePickerDialog(context, { _, h, m ->
                                    onChange { it.copy(reminderMinutes = h * 60 + m) }
                                }, hour, minute, true).show()
                            }
                        ) { Text("%02d:%02d".format(hour, minute), fontSize = 12.sp) }
                        AppSwitch(s.dailyReminder) { on ->
                            if (on) requestNotificationPermissionIfNeeded()
                            onChange { it.copy(dailyReminder = on) }
                        }
                    }
                }
                HorizontalDivider()
                SettingRow(
                    Icons.Outlined.LocalFireDepartment,
                    text(R.string.settings_streak), text(R.string.settings_streak_sub)
                ) {
                    AppSwitch(s.streakAlert) { on ->
                        if (on) requestNotificationPermissionIfNeeded()
                        onChange { it.copy(streakAlert = on) }
                    }
                }
                HorizontalDivider()
                SettingRow(
                    Icons.AutoMirrored.Outlined.VolumeUp,
                    text(R.string.settings_sound), text(R.string.settings_sound_sub)
                ) { AppSwitch(s.sound) { on -> onChange { it.copy(sound = on) } } }
            }

            Section(text(R.string.settings_custom)) {
                ChoiceRow(
                    Icons.Outlined.CalendarMonth, text(R.string.settings_week),
                    listOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY), s.firstDay,
                    label = {
                        text(
                            if (it == DayOfWeek.MONDAY) R.string.settings_monday
                            else R.string.settings_sunday
                        )
                    }
                ) { day -> onChange { it.copy(firstDay = day) } }
                HorizontalDivider()
                ChoiceRow(
                    Icons.Outlined.Language, text(R.string.settings_language),
                    Language.entries, s.language, label = { it.label }
                ) { language -> onChange { it.copy(language = language) } }
                HorizontalDivider()
                ChoiceRow(
                    Icons.Outlined.Public, text(R.string.settings_timezone),
                    zones, s.timeZone,
                    label = { it.ifEmpty { text(R.string.settings_system_zone) } }
                ) { zone -> onChange { it.copy(timeZone = zone) } }
            }

            Section(text(R.string.settings_about)) {
                SettingRow(
                    Icons.Outlined.Person, text(R.string.settings_account),
                    email ?: text(R.string.settings_not_signed_in)
                ) {
                    if (onSignOut != null) {
                        TextButton(onClick = onSignOut) {
                            Text(
                                text(
                                    if (authState is AuthState.Authenticated) R.string.settings_sign_out
                                    else R.string.settings_sign_in
                                )
                            )
                        }
                    }
                }
                HorizontalDivider()
                SettingRow(
                    Icons.Outlined.Groups,
                    text(R.string.settings_team), text(R.string.settings_team_value)
                ) {}
                HorizontalDivider()
                SettingRow(Icons.Outlined.Info, text(R.string.settings_version), version) {}
            }
        }
    }
}

@Composable
private fun text(id: Int) = stringResource(id)

@Composable
private fun <T> ChoiceRow(
    icon: ImageVector,
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    SettingRow(icon, title, label(selected), Modifier.clickable { open = true }) { Chevron() }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column {
                    options.forEach { option ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(option); open = false }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = option == selected, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(label(option))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text(text(R.string.settings_close)) }
            }
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(
        title,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
    )
    SeedlyCard(content = content)
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit
) {
    SeedlyListItem(title, modifier, supporting = subtitle, leadingIcon = icon, trailing = trailing)
}

@Composable
private fun AppSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    SeedlySwitch(checked, onCheckedChange)
}

@Composable
private fun ColorDots(current: Accent, onSelect: (Accent) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Accent.entries.forEach { accent ->
            val selected = accent == current
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable { onSelect(accent) }
                    .border(
                        if (selected) 2.dp else 1.dp,
                        MaterialTheme.colorScheme.outline, CircleShape
                    )
                    .padding(if (selected) 4.dp else 0.dp)
                    .background(accent.swatch, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) Icon(Icons.Outlined.Check, null, Modifier.size(14.dp), Color.Black)
            }
        }
    }
}

@Composable
private fun Chevron() {
    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
}
