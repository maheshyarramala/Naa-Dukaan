package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.core.LocaleHelper
import com.example.data.preferences.AppThemeMode

@Immutable
data class KiranaSemanticColors(
    val isDark: Boolean,
    val creditFg: Color,
    val creditBg: Color,
    val debitFg: Color,
    val debitBg: Color,
    val warningFg: Color,
    val warningBg: Color,
    val saffronFg: Color,
    val saffronBg: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val cardBorder: Color,
    val infoBlueFg: Color,
    val infoBlueBg: Color,
)

@Immutable
data class KiranaDisplayMetrics(
    val isCompact: Boolean = false,
    val screenPadding: Dp = 16.dp,
    val cardPadding: Dp = 16.dp,
    val itemSpacing: Dp = 12.dp,
)

private val LightSemanticColors = KiranaSemanticColors(
    isDark = false,
    creditFg = KiranaCreditGreen,
    creditBg = KiranaCreditContainer,
    debitFg = KiranaDebitRed,
    debitBg = KiranaDebitContainer,
    warningFg = KiranaWarningAmber,
    warningBg = KiranaWarningContainer,
    saffronFg = KiranaSaffron,
    saffronBg = KiranaSaffronContainer,
    heroStart = KiranaGreenPrimary,
    heroEnd = KiranaGreenDark,
    cardBorder = KiranaOutlineSubtle,
    infoBlueFg = Color(0xFF1D4ED8),
    infoBlueBg = Color(0xFFDBEAFE),
)

private val DarkSemanticColors = KiranaSemanticColors(
    isDark = true,
    creditFg = KiranaDarkCreditGreen,
    creditBg = KiranaDarkCreditContainer,
    debitFg = KiranaDarkDebitRed,
    debitBg = KiranaDarkDebitContainer,
    warningFg = KiranaDarkWarningAmber,
    warningBg = KiranaDarkWarningContainer,
    saffronFg = KiranaDarkSaffron,
    saffronBg = KiranaDarkSaffronContainer,
    heroStart = Color(0xFF0E4F33),
    heroEnd = Color(0xFF072B1C),
    cardBorder = KiranaDarkOutlineSubtle,
    infoBlueFg = Color(0xFF60A5FA),
    infoBlueBg = Color(0xFF172554),
)

val LocalKiranaColors = staticCompositionLocalOf { LightSemanticColors }
val LocalKiranaMetrics = staticCompositionLocalOf { KiranaDisplayMetrics() }

private val KiranaLightColorScheme = lightColorScheme(
    primary = KiranaGreenPrimary,
    onPrimary = Color.White,
    primaryContainer = KiranaGreenContainer,
    onPrimaryContainer = KiranaOnGreenContainer,
    secondary = KiranaSecondary,
    onSecondary = Color.White,
    secondaryContainer = KiranaSecondaryContainer,
    onSecondaryContainer = KiranaOnSecondaryContainer,
    tertiary = KiranaSaffron,
    onTertiary = Color.White,
    tertiaryContainer = KiranaSaffronContainer,
    onTertiaryContainer = KiranaOnSaffronContainer,
    background = KiranaBackground,
    onBackground = KiranaTextPrimary,
    surface = KiranaSurface,
    onSurface = KiranaTextPrimary,
    surfaceVariant = KiranaSurfaceVariant,
    onSurfaceVariant = KiranaTextSecondary,
    outline = KiranaOutline,
    outlineVariant = KiranaOutlineSubtle,
    error = KiranaDebitRed,
    onError = Color.White,
    errorContainer = KiranaDebitContainer,
    onErrorContainer = KiranaDebitRed,
)

private val KiranaDarkColorScheme = darkColorScheme(
    primary = KiranaDarkGreenPrimary,
    onPrimary = Color(0xFF042615),
    primaryContainer = KiranaDarkGreenContainer,
    onPrimaryContainer = KiranaDarkOnGreenContainer,
    secondary = KiranaDarkSecondary,
    onSecondary = Color(0xFF062722),
    secondaryContainer = KiranaDarkSecondaryContainer,
    onSecondaryContainer = KiranaDarkOnSecondaryContainer,
    tertiary = KiranaDarkSaffron,
    onTertiary = Color(0xFF2B1902),
    tertiaryContainer = KiranaDarkSaffronContainer,
    onTertiaryContainer = KiranaDarkOnSaffronContainer,
    background = KiranaDarkBackground,
    onBackground = KiranaDarkTextPrimary,
    surface = KiranaDarkSurface,
    onSurface = KiranaDarkTextPrimary,
    surfaceVariant = KiranaDarkSurfaceVariant,
    onSurfaceVariant = KiranaDarkTextSecondary,
    outline = KiranaDarkOutline,
    outlineVariant = KiranaDarkOutlineSubtle,
    error = KiranaDarkDebitRed,
    onError = Color(0xFF3A0A0A),
    errorContainer = KiranaDarkDebitContainer,
    onErrorContainer = KiranaDarkDebitRed,
)

private val KiranaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun NaaKiranaTheme(
    languageCode: String = LocaleHelper.LANG_TELUGU,
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    compactDisplay: Boolean = false,
    content: @Composable () -> Unit,
) {
    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, languageCode) {
        LocaleHelper.localizedContext(baseContext, languageCode)
    }
    val localizedConfig = remember(baseContext, languageCode) {
        LocaleHelper.localizedConfiguration(baseContext, languageCode)
    }
    val typography = remember(languageCode) { naaKiranaTypography(languageCode) }

    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }
    val colorScheme = if (useDarkTheme) KiranaDarkColorScheme else KiranaLightColorScheme
    val semanticColors = if (useDarkTheme) DarkSemanticColors else LightSemanticColors
    val displayMetrics = remember(compactDisplay) {
        if (compactDisplay) {
            KiranaDisplayMetrics(
                isCompact = true,
                screenPadding = 12.dp,
                cardPadding = 12.dp,
                itemSpacing = 8.dp,
            )
        } else {
            KiranaDisplayMetrics(
                isCompact = false,
                screenPadding = 16.dp,
                cardPadding = 16.dp,
                itemSpacing = 12.dp,
            )
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = baseContext.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDarkTheme
                controller.isAppearanceLightNavigationBars = !useDarkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalKiranaColors provides semanticColors,
        LocalKiranaMetrics provides displayMetrics,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = KiranaShapes,
            content = content,
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
