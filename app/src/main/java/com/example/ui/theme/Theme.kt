package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.UniGuildStrings
import com.example.core.stringsFor

private val UniGuildColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = PureWhite,
    primaryContainer = EmeraldSoft,
    onPrimaryContainer = EmeraldDark,
    secondary = GoldAccent,
    onSecondary = InkPrimary,
    secondaryContainer = GoldSoft,
    onSecondaryContainer = GoldOnContainer,
    tertiary = EmeraldMedium,
    onTertiary = PureWhite,
    tertiaryContainer = EmeraldSoft,
    onTertiaryContainer = EmeraldDark,
    background = CanvasOffWhite,
    onBackground = InkPrimary,
    surface = PureWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = InkSecondary,
    outline = OutlineSubtle,
    outlineVariant = OutlineSubtle,
    error = StatusError,
    onError = PureWhite,
    errorContainer = StatusErrorBg,
    onErrorContainer = StatusError,
)

private val UniGuildShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.EN }
val LocalStrings = staticCompositionLocalOf { stringsFor(AppLanguage.EN) }

@Composable
fun UniGuildTheme(
    language: AppLanguage = AppLanguage.EN,
    content: @Composable () -> Unit,
) {
    val strings = stringsFor(language)
    CompositionLocalProvider(
        LocalAppLanguage provides language,
        LocalStrings provides strings,
    ) {
        MaterialTheme(
            colorScheme = UniGuildColorScheme,
            typography = uniGuildTypography(language),
            shapes = UniGuildShapes,
            content = content,
        )
    }
}
