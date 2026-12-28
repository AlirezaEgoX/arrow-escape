package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.arrowescape.core.LocalAppStrings
import com.example.arrowescape.core.stringsForLanguage

private val ArrowDarkScheme = darkColorScheme(
    primary = MonoPureWhite,
    onPrimary = MonoBlack,
    primaryContainer = MonoInk,
    onPrimaryContainer = MonoPureWhite,
    secondary = MonoSilverLight,
    onSecondary = MonoObsidian,
    secondaryContainer = Color(0xFF242424),
    onSecondaryContainer = MonoOffWhite,
    tertiary = MonoSilver,
    onTertiary = MonoBlack,
    error = MonoSilverLight,
    onError = MonoBlack,
    background = VoidBg,
    onBackground = TextPrimaryDark,
    surface = VoidPanel,
    onSurface = TextPrimaryDark,
    surfaceVariant = VoidSecondary,
    onSurfaceVariant = TextSecondaryDark,
    outline = VoidBorder
)

private val ArrowLightScheme = lightColorScheme(
    primary = MonoObsidian,
    onPrimary = MonoPureWhite,
    primaryContainer = Color(0xFFE5E5E5),
    onPrimaryContainer = MonoBlack,
    secondary = Color(0xFF3A3A3A),
    onSecondary = MonoPureWhite,
    secondaryContainer = Color(0xFFECECEC),
    onSecondaryContainer = MonoObsidian,
    tertiary = Color(0xFF525252),
    onTertiary = MonoPureWhite,
    error = Color(0xFF262626),
    onError = MonoPureWhite,
    background = BgLightCanvas,
    onBackground = TextPrimaryLight,
    surface = BgLightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = BgLightElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = Color(0xFFD4D4D4)
)

private val ArrowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ArrowEscapeTheme(
    darkTheme: Boolean = true,
    languageCode: String = "en",
    content: @Composable () -> Unit
) {
    val strings = stringsForLanguage(languageCode)
    val layoutDirection = if (strings.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val colorScheme = if (darkTheme) ArrowDarkScheme else ArrowLightScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides layoutDirection
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = arrowEscapeTypography(strings.isRtl),
            shapes = ArrowShapes,
            content = content
        )
    }
}
