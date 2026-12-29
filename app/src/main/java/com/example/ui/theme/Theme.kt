package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.StudioStrings
import com.example.ui.i18n.englishStrings
import com.example.ui.i18n.hindiStrings

private val ObsidianColorScheme = darkColorScheme(
    primary = VideoCyan,
    onPrimary = ObsidianDeep,
    primaryContainer = VideoCyanSoft,
    onPrimaryContainer = VideoCyan,
    secondary = MotionEmerald,
    onSecondary = ObsidianDeep,
    secondaryContainer = MotionEmeraldSoft,
    onSecondaryContainer = MotionEmerald,
    tertiary = DesignCoral,
    onTertiary = ObsidianDeep,
    tertiaryContainer = DesignCoralSoft,
    onTertiaryContainer = DesignCoral,
    background = ObsidianDeep,
    onBackground = StudioTextPrimary,
    surface = ObsidianSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerLowest = ObsidianDeep,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianBorder,
    outline = ObsidianBorder,
    outlineVariant = ObsidianOutlineSubtle,
    error = StudioDanger,
    onError = StudioWhite,
)

private val DaylightColorScheme = lightColorScheme(
    primary = VideoCyanDeep,
    onPrimary = StudioWhite,
    primaryContainer = ColorTokens.CyanTintLight,
    onPrimaryContainer = VideoCyanDeep,
    secondary = MotionEmeraldDeep,
    onSecondary = StudioWhite,
    secondaryContainer = ColorTokens.EmeraldTintLight,
    onSecondaryContainer = MotionEmeraldDeep,
    tertiary = DesignCoralDeep,
    onTertiary = StudioWhite,
    tertiaryContainer = ColorTokens.CoralTintLight,
    onTertiaryContainer = DesignCoralDeep,
    background = PaperCanvas,
    onBackground = PaperTextPrimary,
    surface = PaperSurface,
    onSurface = PaperTextPrimary,
    surfaceVariant = PaperSurfaceHigh,
    onSurfaceVariant = PaperTextSecondary,
    outline = PaperBorder,
    outlineVariant = PaperBorder,
    error = StudioDanger,
    onError = StudioWhite,
)

private object ColorTokens {
    val CyanTintLight = androidx.compose.ui.graphics.Color(0xFFD6F7FC)
    val EmeraldTintLight = androidx.compose.ui.graphics.Color(0xFFD5F9E7)
    val CoralTintLight = androidx.compose.ui.graphics.Color(0xFFFFE1E1)
}

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Immutable
data class StudioLocaleState(
    val languageCode: String = "en",
    val isDark: Boolean = true,
)

val LocalStudioStrings = staticCompositionLocalOf<StudioStrings> { englishStrings }
val LocalStudioDark = staticCompositionLocalOf { true }

@Composable
fun EditVerseTheme(
    darkTheme: Boolean = true,
    languageCode: String = "en",
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ObsidianColorScheme else DaylightColorScheme
    val strings = if (languageCode == "hi") hindiStrings else englishStrings

    CompositionLocalProvider(
        LocalStudioStrings provides strings,
        LocalStudioDark provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EditVerseTypography,
            shapes = StudioShapes,
            content = content,
        )
    }
}
