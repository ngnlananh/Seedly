package com.seedly.app.settings

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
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
        Accent.GREEN -> Palette(0xFF4D7C5B, 0xFFBFE0B8, 0xFFE8F0E6, 0xFF354B3A, 0xFFC9DDC4)
        Accent.BLUE -> Palette(0xFF2F6482, 0xFF9BCBE8, 0xFFE1EEF5, 0xFF1F303B, 0xFFBDDBE8)
        Accent.ORANGE -> Palette(0xFF8F5524, 0xFFF2BC8F, 0xFFF9EBDF, 0xFF3A2B1F, 0xFFF0C6A4)
        Accent.PURPLE -> Palette(0xFF6A4C8C, 0xFFD0B8EA, 0xFFEFE7F6, 0xFF2F2739, 0xFFD8C7E8)
    }

val Accent.swatch get() = Color(palette.swatch)

internal val LocalSeedlyDark = staticCompositionLocalOf { false }

internal val LocalSeedlyScrim = staticCompositionLocalOf { Color(0x85090F0B) }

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
    val dark = settings.isDark()
    val colors = if (dark) {
        darkColorScheme(
            primary = Color(p.dark), onPrimary = Color(0xFF19291D),
            secondaryContainer = Color(p.darkBox), onSecondaryContainer = Color(p.dark),
            background = Color(0xFF141C17), onBackground = Color(0xFFF0F5EF),
            surface = Color(0xFF202B23), onSurface = Color(0xFFF0F5EF),
            surfaceContainer = Color(0xFF29372D), surfaceVariant = Color(0xFF6F8074),
            onSurfaceVariant = Color(0xFFB5C4B8), outline = Color(0xFF3E5043),
            outlineVariant = Color(0xFF34453A), error = Color(0xFFF2A3A3)
        )
    } else {
        lightColorScheme(
            primary = Color(p.light), onPrimary = Color.White,
            secondaryContainer = Color(p.lightBox), onSecondaryContainer = Color(p.light),
            background = Color(0xFFF7F9F5), onBackground = Color(0xFF26382C),
            surface = Color.White, onSurface = Color(0xFF26382C),
            surfaceContainer = Color.White, surfaceVariant = Color(0xFFE2E8E1),
            onSurfaceVariant = Color(0xFF626F66), outline = Color(0xFFE2E8E1),
            outlineVariant = Color(0xFFE2E8E1), error = Color(0xFFA63F3F)
        )
    }

    val config = Configuration(LocalConfiguration.current)
    config.setLocale(Locale.forLanguageTag(settings.language.tag))
    val resources = LocalContext.current.createConfigurationContext(config).resources

    CompositionLocalProvider(
        LocalConfiguration provides config,
        LocalResources provides resources,
        LocalSeedlyDark provides dark,
        LocalSeedlyScrim provides if (dark) Color(0xB3020603) else Color(0x85090F0B)
    ) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
