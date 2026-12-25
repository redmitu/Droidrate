package com.droidrate.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.droidrate.app.data.local.DarkTheme

private val LightColors = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    tertiary = TertiaryLight,
)

private val DarkColors = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    tertiary = TertiaryDark,
)

private val HoloBlue = Color(0xFF33B5E5)
private val HoloBlueDark = Color(0xFF0099CC)
private val HoloBg = Color(0xFF111111)
private val HoloSurface = Color(0xFF1D1D1D)
private val HoloCard = Color(0xFF232323)

private val LegacyHoloColors = darkColorScheme(
    primary = HoloBlue,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF0D3A4A),
    onPrimaryContainer = HoloBlue,
    secondary = HoloBlueDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF16323D),
    onSecondaryContainer = Color(0xFFBFEFFF),
    tertiary = Color(0xFF99CC00),
    background = HoloBg,
    onBackground = Color(0xFFEAEAEA),
    surface = HoloSurface,
    onSurface = Color(0xFFEAEAEA),
    surfaceVariant = HoloCard,
    onSurfaceVariant = Color(0xFFB0B0B0),
    outline = Color(0xFF4A4A4A),
)

private val LegacyShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(2.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp),
)

@Composable
fun DroidrateTheme(
    theme: DarkTheme = DarkTheme.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (theme) {
        DarkTheme.SYSTEM -> isSystemInDarkTheme()
        DarkTheme.LIGHT -> false
        DarkTheme.DARK -> true
        DarkTheme.LEGACY -> true
    }
    val context = LocalContext.current
    val colors = when {
        theme == DarkTheme.LEGACY -> LegacyHoloColors
        android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S -> {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        dark -> DarkColors
        else -> LightColors
    }
    val shapes = if (theme == DarkTheme.LEGACY) LegacyShapes else MaterialTheme.shapes

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
        }
    }

    MaterialTheme(
        colorScheme = colors,
        typography = Typography(),
        shapes = shapes,
        content = content,
    )
}
