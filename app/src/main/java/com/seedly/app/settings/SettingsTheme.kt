package com.seedly.app.settings

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import java.util.Locale

private class Palette(
    val light: Long, val dark: Long,
    val lightBox: Long, val darkBox: Long, val swatch: Long
)

private val Accent.palette
    get() = when (this) {
        Accent.GREEN -> Palette(0xFF3F6B4A, 0xFF9CCB9F, 0xFFE6EFE3, 0xFF263326, 0xFFC9DDC5)
        Accent.BLUE -> Palette(0xFF2F6482, 0xFF9BCBE8, 0xFFE1EEF5, 0xFF1F303B, 0xFFBDDBE8)
        Accent.ORANGE -> Palette(0xFF8F5524, 0xFFF2BC8F, 0xFFF9EBDF, 0xFF3A2B1F, 0xFFF0C6A4)
        Accent.PURPLE -> Palette(0xFF6A4C8C, 0xFFD0B8EA, 0xFFEFE7F6, 0xFF2F2739, 0xFFD8C7E8)
    }

val Accent.swatch get() = Color(palette.swatch)

@Composable
fun AppSettings.isDark(): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** Áp dụng sáng/tối, màu chủ đạo và ngôn ngữ cho mọi thứ bên trong. */
@Composable
fun AppSettingsTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val p = settings.accent.palette
    val colors = if (settings.isDark()) {
        darkColorScheme(
            primary = Color(p.dark), onPrimary = Color(0xFF14201A),
            secondaryContainer = Color(p.darkBox),
            background = Color(0xFF111611), surface = Color(0xFF1A211A),
            surfaceContainer = Color(0xFF1A211A), surfaceVariant = Color(0xFF2C362C),
            onSurfaceVariant = Color(0xFFA9B5A6), outlineVariant = Color(0xFF2C362C)
        )
    } else {
        lightColorScheme(
            primary = Color(p.light), secondaryContainer = Color(p.lightBox),
            background = Color(0xFFF7F9F4), surface = Color.White,
            surfaceContainer = Color.White, surfaceVariant = Color(0xFFD3DED2),
            onSurfaceVariant = Color(0xFF5F6B5C), outlineVariant = Color(0xFFE3E8E0)
        )
    }

    val config = Configuration(LocalConfiguration.current)
    config.setLocale(Locale.forLanguageTag(settings.language.tag))
    val resources = LocalContext.current.createConfigurationContext(config).resources

    CompositionLocalProvider(
        LocalConfiguration provides config,
        LocalResources provides resources
    ) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
