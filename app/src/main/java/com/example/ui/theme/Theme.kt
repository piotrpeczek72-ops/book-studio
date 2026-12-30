package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class StudioThemeMode(val label: String, val shortLabel: String) {
    DARK("Ciemny", "Ciemny"),
    LIGHT("Jasny", "Jasny"),
    SEPIA("Sepia", "Sepia");

    fun next(): StudioThemeMode = when (this) {
        DARK -> LIGHT
        LIGHT -> SEPIA
        SEPIA -> DARK
    }
}

@Immutable
data class StudioExtraColors(
    val isDark: Boolean,
    val statusDraft: Color,
    val statusProgress: Color,
    val statusDone: Color,
    val savedIndicator: Color,
    val editorBg: Color,
    val catCharacter: Color,
    val catPlace: Color,
    val catFaction: Color,
    val catItem: Color,
    val catRule: Color
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    background = DarkBg,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextMuted,
    surfaceContainerLowest = DarkBg,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    errorContainer = DarkErrorContainer,
    onError = Color(0xFF280B08),
    onErrorContainer = Color(0xFFFFD2CC)
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    background = LightBg,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextMuted,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightBg,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHigh,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    errorContainer = LightErrorContainer,
    onError = Color.White,
    onErrorContainer = Color(0xFF56120B)
)

private val SepiaColorScheme = lightColorScheme(
    primary = SepiaPrimary,
    onPrimary = SepiaOnPrimary,
    primaryContainer = SepiaPrimaryContainer,
    onPrimaryContainer = SepiaOnPrimaryContainer,
    secondary = SepiaSecondary,
    onSecondary = SepiaOnSecondary,
    secondaryContainer = SepiaSecondaryContainer,
    onSecondaryContainer = SepiaOnSecondaryContainer,
    background = SepiaBg,
    onBackground = SepiaText,
    surface = SepiaSurface,
    onSurface = SepiaText,
    surfaceVariant = SepiaSurfaceVariant,
    onSurfaceVariant = SepiaTextMuted,
    surfaceContainerLowest = SepiaSurface,
    surfaceContainerLow = SepiaBg,
    surfaceContainer = SepiaSurfaceVariant,
    surfaceContainerHigh = SepiaSurfaceHigh,
    surfaceContainerHighest = SepiaSurfaceHigh,
    outline = SepiaOutline,
    outlineVariant = SepiaOutlineVariant,
    error = SepiaError,
    errorContainer = SepiaErrorContainer,
    onError = Color(0xFFFFF8F2),
    onErrorContainer = Color(0xFF47120A)
)

private val DarkExtra = StudioExtraColors(
    isDark = true,
    statusDraft = StatusDraftDark,
    statusProgress = StatusProgressDark,
    statusDone = StatusDoneDark,
    savedIndicator = SavedGreenDark,
    editorBg = Color(0xFF100E0C),
    catCharacter = CatCharDark,
    catPlace = CatPlaceDark,
    catFaction = CatFactionDark,
    catItem = CatItemDark,
    catRule = CatRuleDark
)

private val LightExtra = StudioExtraColors(
    isDark = false,
    statusDraft = StatusDraftLight,
    statusProgress = StatusProgressLight,
    statusDone = StatusDoneLight,
    savedIndicator = SavedGreenLight,
    editorBg = Color(0xFFFFFFFF),
    catCharacter = CatCharLight,
    catPlace = CatPlaceLight,
    catFaction = CatFactionLight,
    catItem = CatItemLight,
    catRule = CatRuleLight
)

private val SepiaExtra = StudioExtraColors(
    isDark = false,
    statusDraft = StatusDraftSepia,
    statusProgress = StatusProgressSepia,
    statusDone = StatusDoneSepia,
    savedIndicator = SavedGreenSepia,
    editorBg = Color(0xFFF6EEDD),
    catCharacter = CatCharLight,
    catPlace = CatPlaceLight,
    catFaction = CatFactionLight,
    catItem = CatItemLight,
    catRule = CatRuleLight
)

val LocalStudioColors = staticCompositionLocalOf { DarkExtra }

private val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun BookStudioTheme(
    mode: StudioThemeMode = StudioThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (mode) {
        StudioThemeMode.DARK -> DarkColorScheme
        StudioThemeMode.LIGHT -> LightColorScheme
        StudioThemeMode.SEPIA -> SepiaColorScheme
    }
    val extraColors = when (mode) {
        StudioThemeMode.DARK -> DarkExtra
        StudioThemeMode.LIGHT -> LightExtra
        StudioThemeMode.SEPIA -> SepiaExtra
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !extraColors.isDark
            insetsController.isAppearanceLightNavigationBars = !extraColors.isDark
        }
    }

    CompositionLocalProvider(LocalStudioColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BookStudioTypography,
            shapes = StudioShapes,
            content = content
        )
    }
}
