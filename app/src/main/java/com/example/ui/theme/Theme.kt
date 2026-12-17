package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val SpeakSpendLightColorScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = OnEmeraldPrimaryLight,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = OnEmeraldContainerLight,
    secondary = TerracottaSecondaryLight,
    onSecondary = OnTerracottaSecondaryLight,
    secondaryContainer = TerracottaContainerLight,
    onSecondaryContainer = OnTerracottaContainerLight,
    tertiary = SlateTealTertiaryLight,
    onTertiary = OnSlateTealTertiaryLight,
    tertiaryContainer = SlateTealContainerLight,
    onTertiaryContainer = OnSlateTealTertiaryContainerLight,
    background = WarmIvoryBackground,
    onBackground = InkOnSurface,
    surface = WarmIvoryBackground,
    onSurface = InkOnSurface,
    surfaceVariant = WarmIvorySurface,
    onSurfaceVariant = SlateOnSurfaceVariant,
    surfaceContainerLowest = WarmIvoryBackground,
    surfaceContainerLow = WarmIvorySurfaceLow,
    surfaceContainer = WarmIvorySurface,
    surfaceContainerHigh = WarmIvorySurfaceHigh,
    surfaceContainerHighest = WarmIvorySurfaceHighest,
    outline = OutlineSubtle,
    outlineVariant = OutlineVariantWarm,
    error = ErrorRedLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
)

private val SpeakSpendDarkColorScheme = darkColorScheme(
    primary = MintPrimaryDark,
    onPrimary = OnMintPrimaryDark,
    primaryContainer = MintContainerDark,
    onPrimaryContainer = OnMintContainerDark,
    secondary = CoralSecondaryDark,
    onSecondary = OnCoralSecondaryDark,
    secondaryContainer = CoralContainerDark,
    onSecondaryContainer = OnCoralContainerDark,
    tertiary = SkyTealTertiaryDark,
    onTertiary = OnSkyTealTertiaryDark,
    tertiaryContainer = SkyTealContainerDark,
    onTertiaryContainer = OnSkyTealContainerDark,
    background = ObsidianBackground,
    onBackground = CrispOnSurfaceDark,
    surface = ObsidianBackground,
    onSurface = CrispOnSurfaceDark,
    surfaceVariant = ObsidianSurface,
    onSurfaceVariant = MutedOnSurfaceDark,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurfaceLow,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorRedDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
)

val SpeakSpendShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpeakSpendTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> SpeakSpendDarkColorScheme
        else -> SpeakSpendLightColorScheme
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        shapes = SpeakSpendShapes,
        typography = SpeakSpendTypography,
        content = content,
    )
}
