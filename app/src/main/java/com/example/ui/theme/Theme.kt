package com.example.ui.theme

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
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
import androidx.compose.ui.unit.dp
import java.util.Locale

@Immutable
data class CycleCareExtendedColors(
    val periodMarker: Color,
    val periodContainer: Color,
    val onPeriodContainer: Color,
    val wellnessTeal: Color,
    val wellnessContainer: Color,
    val onWellnessContainer: Color,
    val safetyAccent: Color,
    val safetyContainer: Color,
    val onSafetyContainer: Color,
    val lavenderCard: Color,
    val onLavenderCard: Color,
    val follicularAccent: Color = PlumFollicularAccent,
    val follicularContainer: Color = PlumFollicularTint,
    val onFollicularContainer: Color = OnPlumFollicularTint,
    val lutealAccent: Color = DeepPlum,
    val lutealContainer: Color = lavenderCard,
    val onLutealContainer: Color = onLavenderCard,
)

enum class ThemeAppearance {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class ThemePalette(
    val displayName: String,
    val subtitle: String,
    val swatchPrimary: Color,
    val swatchBackground: Color,
    val swatchSecondary: Color,
) {
    PLUM_IVORY(
        displayName = "Warm Plum",
        subtitle = "Ivory & plum",
        swatchPrimary = DeepPlum,
        swatchBackground = WarmIvory,
        swatchSecondary = SoftLavender,
    ),
    BLUSH_PINK(
        displayName = "Light Pink",
        subtitle = "Blush rose",
        swatchPrimary = RosePrimary,
        swatchBackground = BlushBg,
        swatchSecondary = RoseContainer,
    ),
    SAGE_GREEN(
        displayName = "Light Green",
        subtitle = "Botanical sage",
        swatchPrimary = SagePrimary,
        swatchBackground = SageBg,
        swatchSecondary = SageContainer,
    ),
    OCEAN_SKY(
        displayName = "Soft Blue",
        subtitle = "Calm sky mist",
        swatchPrimary = SkyPrimary,
        swatchBackground = SkyBg,
        swatchSecondary = SkyContainer,
    ),
    PEACH_SUNSET(
        displayName = "Warm Peach",
        subtitle = "Gentle apricot",
        swatchPrimary = PeachPrimary,
        swatchBackground = PeachBg,
        swatchSecondary = PeachContainer,
    ),
}

@Immutable
data class CycleCareThemeState(
    val appearance: ThemeAppearance = ThemeAppearance.SYSTEM,
    val palette: ThemePalette = ThemePalette.PLUM_IVORY,
    val isDark: Boolean = false,
    val onSetAppearance: (ThemeAppearance) -> Unit = {},
    val onSetPalette: (ThemePalette) -> Unit = {},
    val onToggleDarkMode: () -> Unit = {},
)

private val BaseLightExtendedColors = CycleCareExtendedColors(
    periodMarker = MutedCoral,
    periodContainer = CoralTint,
    onPeriodContainer = OnCoralTint,
    wellnessTeal = CalmTeal,
    wellnessContainer = TealTint,
    onWellnessContainer = OnTealTint,
    safetyAccent = AmberSafety,
    safetyContainer = AmberSafetyBg,
    onSafetyContainer = OnAmberSafety,
    lavenderCard = SoftLavender,
    onLavenderCard = OnLavenderContainer,
    follicularAccent = PlumFollicularAccent,
    follicularContainer = PlumFollicularTint,
    onFollicularContainer = OnPlumFollicularTint,
    lutealAccent = MutedBerry,
    lutealContainer = SoftLavender,
    onLutealContainer = OnLavenderContainer,
)

private val BaseDarkExtendedColors = CycleCareExtendedColors(
    periodMarker = DarkCoral,
    periodContainer = DarkCoralTint,
    onPeriodContainer = DarkOnSurface,
    wellnessTeal = DarkTeal,
    wellnessContainer = DarkTealTint,
    onWellnessContainer = DarkOnSurface,
    safetyAccent = DarkAmberSafety,
    safetyContainer = DarkAmberSafetyBg,
    onSafetyContainer = DarkOnSurface,
    lavenderCard = DarkLavenderContainer,
    onLavenderCard = DarkOnSurface,
    follicularAccent = DarkFollicularAccent,
    follicularContainer = DarkFollicularTint,
    onFollicularContainer = DarkOnSurface,
    lutealAccent = DarkPlumPrimary,
    lutealContainer = DarkLavenderContainer,
    onLutealContainer = DarkOnSurface,
)

val LocalCycleCareColors = staticCompositionLocalOf { BaseLightExtendedColors }
val LocalCycleCareThemeState = staticCompositionLocalOf { CycleCareThemeState() }

private fun lightSchemeFor(palette: ThemePalette): ColorScheme = when (palette) {
    ThemePalette.PLUM_IVORY -> lightColorScheme(
        primary = DeepPlum,
        onPrimary = Color.White,
        primaryContainer = SoftPlumContainer,
        onPrimaryContainer = OnSoftPlumContainer,
        secondary = MutedBerry,
        onSecondary = Color.White,
        secondaryContainer = SoftLavender,
        onSecondaryContainer = OnLavenderContainer,
        tertiary = CalmTeal,
        onTertiary = Color.White,
        tertiaryContainer = TealTint,
        onTertiaryContainer = OnTealTint,
        background = WarmIvory,
        onBackground = WarmCharcoal,
        surface = WarmPaper,
        onSurface = WarmCharcoal,
        surfaceVariant = SoftCream,
        onSurfaceVariant = MutedSlate,
        outline = WarmOutline,
        outlineVariant = SoftOutlineVariant,
        error = MutedCoral,
        onError = Color.White,
        errorContainer = CoralTint,
        onErrorContainer = OnCoralTint,
    )

    ThemePalette.BLUSH_PINK -> lightColorScheme(
        primary = RosePrimary,
        onPrimary = Color.White,
        primaryContainer = RoseContainer,
        onPrimaryContainer = OnRoseContainer,
        secondary = RoseSecondary,
        onSecondary = Color.White,
        secondaryContainer = RoseCardTint,
        onSecondaryContainer = OnRoseContainer,
        tertiary = CalmTeal,
        onTertiary = Color.White,
        tertiaryContainer = TealTint,
        onTertiaryContainer = OnTealTint,
        background = BlushBg,
        onBackground = BlushCharcoal,
        surface = BlushSurface,
        onSurface = BlushCharcoal,
        surfaceVariant = BlushSurfaceVariant,
        onSurfaceVariant = BlushMuted,
        outline = BlushOutline,
        outlineVariant = BlushOutlineVariant,
        error = MutedCoral,
        onError = Color.White,
        errorContainer = CoralTint,
        onErrorContainer = OnCoralTint,
    )

    ThemePalette.SAGE_GREEN -> lightColorScheme(
        primary = SagePrimary,
        onPrimary = Color.White,
        primaryContainer = SageContainer,
        onPrimaryContainer = OnSageContainer,
        secondary = SageSecondary,
        onSecondary = Color.White,
        secondaryContainer = SageCardTint,
        onSecondaryContainer = OnSageContainer,
        tertiary = CalmTeal,
        onTertiary = Color.White,
        tertiaryContainer = TealTint,
        onTertiaryContainer = OnTealTint,
        background = SageBg,
        onBackground = SageCharcoal,
        surface = SageSurface,
        onSurface = SageCharcoal,
        surfaceVariant = SageSurfaceVariant,
        onSurfaceVariant = SageMuted,
        outline = SageOutline,
        outlineVariant = SageOutlineVariant,
        error = MutedCoral,
        onError = Color.White,
        errorContainer = CoralTint,
        onErrorContainer = OnCoralTint,
    )

    ThemePalette.OCEAN_SKY -> lightColorScheme(
        primary = SkyPrimary,
        onPrimary = Color.White,
        primaryContainer = SkyContainer,
        onPrimaryContainer = OnSkyContainer,
        secondary = SkySecondary,
        onSecondary = Color.White,
        secondaryContainer = SkyCardTint,
        onSecondaryContainer = OnSkyContainer,
        tertiary = CalmTeal,
        onTertiary = Color.White,
        tertiaryContainer = TealTint,
        onTertiaryContainer = OnTealTint,
        background = SkyBg,
        onBackground = SkyCharcoal,
        surface = SkySurface,
        onSurface = SkyCharcoal,
        surfaceVariant = SkySurfaceVariant,
        onSurfaceVariant = SkyMuted,
        outline = SkyOutline,
        outlineVariant = SkyOutlineVariant,
        error = MutedCoral,
        onError = Color.White,
        errorContainer = CoralTint,
        onErrorContainer = OnCoralTint,
    )

    ThemePalette.PEACH_SUNSET -> lightColorScheme(
        primary = PeachPrimary,
        onPrimary = Color.White,
        primaryContainer = PeachContainer,
        onPrimaryContainer = OnPeachContainer,
        secondary = PeachSecondary,
        onSecondary = Color.White,
        secondaryContainer = PeachCardTint,
        onSecondaryContainer = OnPeachContainer,
        tertiary = CalmTeal,
        onTertiary = Color.White,
        tertiaryContainer = TealTint,
        onTertiaryContainer = OnTealTint,
        background = PeachBg,
        onBackground = PeachCharcoal,
        surface = PeachSurface,
        onSurface = PeachCharcoal,
        surfaceVariant = PeachSurfaceVariant,
        onSurfaceVariant = PeachMuted,
        outline = PeachOutline,
        outlineVariant = PeachOutlineVariant,
        error = MutedCoral,
        onError = Color.White,
        errorContainer = CoralTint,
        onErrorContainer = OnCoralTint,
    )
}

private fun darkSchemeFor(palette: ThemePalette): ColorScheme = when (palette) {
    ThemePalette.PLUM_IVORY -> darkColorScheme(
        primary = DarkPlumPrimary,
        onPrimary = DarkOnPlumPrimary,
        primaryContainer = DarkPlumContainer,
        onPrimaryContainer = DarkOnSurface,
        secondary = DarkPlumPrimary,
        onSecondary = DarkOnPlumPrimary,
        secondaryContainer = DarkLavenderContainer,
        onSecondaryContainer = DarkOnSurface,
        tertiary = DarkTeal,
        onTertiary = DarkAubergineBg,
        tertiaryContainer = DarkTealTint,
        onTertiaryContainer = DarkOnSurface,
        background = DarkAubergineBg,
        onBackground = DarkOnSurface,
        surface = DarkSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkSurfaceElevated,
        onSurfaceVariant = DarkOnSurfaceVariant,
        outline = Color(0xFF4F424C),
        outlineVariant = Color(0xFF392F37),
        error = DarkCoral,
        onError = DarkAubergineBg,
        errorContainer = DarkCoralTint,
        onErrorContainer = DarkOnSurface,
    )

    ThemePalette.BLUSH_PINK -> darkColorScheme(
        primary = DarkRosePrimary,
        onPrimary = DarkOnRosePrimary,
        primaryContainer = DarkRoseContainer,
        onPrimaryContainer = DarkOnSurface,
        secondary = DarkRosePrimary,
        onSecondary = DarkOnRosePrimary,
        secondaryContainer = DarkRoseCardTint,
        onSecondaryContainer = DarkOnSurface,
        tertiary = DarkTeal,
        onTertiary = DarkRoseBg,
        tertiaryContainer = DarkTealTint,
        onTertiaryContainer = DarkOnSurface,
        background = DarkRoseBg,
        onBackground = DarkOnSurface,
        surface = DarkRoseSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkRoseSurfaceVariant,
        onSurfaceVariant = DarkOnSurfaceVariant,
        outline = Color(0xFF563E48),
        outlineVariant = Color(0xFF3D2B33),
        error = DarkCoral,
        onError = DarkRoseBg,
        errorContainer = DarkCoralTint,
        onErrorContainer = DarkOnSurface,
    )

    ThemePalette.SAGE_GREEN -> darkColorScheme(
        primary = DarkSagePrimary,
        onPrimary = DarkOnSagePrimary,
        primaryContainer = DarkSageContainer,
        onPrimaryContainer = DarkOnSurface,
        secondary = DarkSagePrimary,
        onSecondary = DarkOnSagePrimary,
        secondaryContainer = DarkSageCardTint,
        onSecondaryContainer = DarkOnSurface,
        tertiary = DarkTeal,
        onTertiary = DarkSageBg,
        tertiaryContainer = DarkTealTint,
        onTertiaryContainer = DarkOnSurface,
        background = DarkSageBg,
        onBackground = DarkOnSurface,
        surface = DarkSageSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkSageSurfaceVariant,
        onSurfaceVariant = DarkOnSurfaceVariant,
        outline = Color(0xFF3A5245),
        outlineVariant = Color(0xFF283A30),
        error = DarkCoral,
        onError = DarkSageBg,
        errorContainer = DarkCoralTint,
        onErrorContainer = DarkOnSurface,
    )

    ThemePalette.OCEAN_SKY -> darkColorScheme(
        primary = DarkSkyPrimary,
        onPrimary = DarkOnSkyPrimary,
        primaryContainer = DarkSkyContainer,
        onPrimaryContainer = DarkOnSurface,
        secondary = DarkSkyPrimary,
        onSecondary = DarkOnSkyPrimary,
        secondaryContainer = DarkSkyCardTint,
        onSecondaryContainer = DarkOnSurface,
        tertiary = DarkTeal,
        onTertiary = DarkSkyBg,
        tertiaryContainer = DarkTealTint,
        onTertiaryContainer = DarkOnSurface,
        background = DarkSkyBg,
        onBackground = DarkOnSurface,
        surface = DarkSkySurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkSkySurfaceVariant,
        onSurfaceVariant = DarkOnSurfaceVariant,
        outline = Color(0xFF394B5E),
        outlineVariant = Color(0xFF283544),
        error = DarkCoral,
        onError = DarkSkyBg,
        errorContainer = DarkCoralTint,
        onErrorContainer = DarkOnSurface,
    )

    ThemePalette.PEACH_SUNSET -> darkColorScheme(
        primary = DarkPeachPrimary,
        onPrimary = DarkOnPeachPrimary,
        primaryContainer = DarkPeachContainer,
        onPrimaryContainer = DarkOnSurface,
        secondary = DarkPeachPrimary,
        onSecondary = DarkOnPeachPrimary,
        secondaryContainer = DarkPeachCardTint,
        onSecondaryContainer = DarkOnSurface,
        tertiary = DarkTeal,
        onTertiary = DarkPeachBg,
        tertiaryContainer = DarkTealTint,
        onTertiaryContainer = DarkOnSurface,
        background = DarkPeachBg,
        onBackground = DarkOnSurface,
        surface = DarkPeachSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkPeachSurfaceVariant,
        onSurfaceVariant = DarkOnSurfaceVariant,
        outline = Color(0xFF564035),
        outlineVariant = Color(0xFF3E2D24),
        error = DarkCoral,
        onError = DarkPeachBg,
        errorContainer = DarkCoralTint,
        onErrorContainer = DarkOnSurface,
    )
}

private fun extendedColorsFor(palette: ThemePalette, isDark: Boolean): CycleCareExtendedColors {
    if (!isDark) {
        return when (palette) {
            ThemePalette.PLUM_IVORY -> BaseLightExtendedColors
            ThemePalette.BLUSH_PINK -> BaseLightExtendedColors.copy(
                periodMarker = RosePeriodMarker,
                periodContainer = RosePeriodTint,
                onPeriodContainer = OnRosePeriodTint,
                lavenderCard = RoseCardTint,
                onLavenderCard = OnRoseContainer,
                follicularAccent = RoseFollicularAccent,
                follicularContainer = RoseFollicularTint,
                onFollicularContainer = OnRoseFollicularTint,
                lutealAccent = RoseLutealAccent,
                lutealContainer = RoseCardTint,
                onLutealContainer = OnRoseContainer,
            )
            ThemePalette.SAGE_GREEN -> BaseLightExtendedColors.copy(
                periodMarker = SagePeriodMarker,
                periodContainer = SagePeriodTint,
                onPeriodContainer = OnSagePeriodTint,
                wellnessTeal = SageOvulatoryAccent,
                wellnessContainer = SageOvulatoryTint,
                onWellnessContainer = OnSageOvulatoryTint,
                lavenderCard = SageCardTint,
                onLavenderCard = OnSageContainer,
                follicularAccent = SageFollicularAccent,
                follicularContainer = SageFollicularTint,
                onFollicularContainer = OnSageFollicularTint,
                lutealAccent = SageLutealAccent,
                lutealContainer = SageCardTint,
                onLutealContainer = OnSageContainer,
            )
            ThemePalette.OCEAN_SKY -> BaseLightExtendedColors.copy(
                periodMarker = SkyPeriodMarker,
                periodContainer = SkyPeriodTint,
                onPeriodContainer = OnSkyPeriodTint,
                wellnessTeal = SkyOvulatoryAccent,
                wellnessContainer = SkyOvulatoryTint,
                onWellnessContainer = OnSkyOvulatoryTint,
                lavenderCard = SkyCardTint,
                onLavenderCard = OnSkyContainer,
                follicularAccent = SkyFollicularAccent,
                follicularContainer = SkyFollicularTint,
                onFollicularContainer = OnSkyFollicularTint,
                lutealAccent = SkyLutealAccent,
                lutealContainer = SkyCardTint,
                onLutealContainer = OnSkyContainer,
            )
            ThemePalette.PEACH_SUNSET -> BaseLightExtendedColors.copy(
                periodMarker = PeachPeriodMarker,
                periodContainer = PeachPeriodTint,
                onPeriodContainer = OnPeachPeriodTint,
                wellnessTeal = PeachOvulatoryAccent,
                wellnessContainer = PeachOvulatoryTint,
                onWellnessContainer = OnPeachOvulatoryTint,
                lavenderCard = PeachCardTint,
                onLavenderCard = OnPeachContainer,
                follicularAccent = PeachFollicularAccent,
                follicularContainer = PeachFollicularTint,
                onFollicularContainer = OnPeachFollicularTint,
                lutealAccent = PeachLutealAccent,
                lutealContainer = PeachCardTint,
                onLutealContainer = OnPeachContainer,
            )
        }
    }
    return when (palette) {
        ThemePalette.PLUM_IVORY -> BaseDarkExtendedColors
        ThemePalette.BLUSH_PINK -> BaseDarkExtendedColors.copy(
            lavenderCard = DarkRoseCardTint,
            onLavenderCard = DarkOnSurface,
            follicularAccent = DarkRoseFollicularAccent,
            follicularContainer = DarkRoseFollicularTint,
            onFollicularContainer = DarkOnSurface,
            lutealAccent = DarkRosePrimary,
            lutealContainer = DarkRoseCardTint,
            onLutealContainer = DarkOnSurface,
        )
        ThemePalette.SAGE_GREEN -> BaseDarkExtendedColors.copy(
            lavenderCard = DarkSageCardTint,
            onLavenderCard = DarkOnSurface,
            follicularAccent = DarkFollicularAccent,
            follicularContainer = DarkFollicularTint,
            onFollicularContainer = DarkOnSurface,
            lutealAccent = DarkSagePrimary,
            lutealContainer = DarkSageCardTint,
            onLutealContainer = DarkOnSurface,
        )
        ThemePalette.OCEAN_SKY -> BaseDarkExtendedColors.copy(
            lavenderCard = DarkSkyCardTint,
            onLavenderCard = DarkOnSurface,
            follicularAccent = DarkSkyFollicularAccent,
            follicularContainer = DarkSkyFollicularTint,
            onFollicularContainer = DarkOnSurface,
            lutealAccent = DarkSkyPrimary,
            lutealContainer = DarkSkyCardTint,
            onLutealContainer = DarkOnSurface,
        )
        ThemePalette.PEACH_SUNSET -> BaseDarkExtendedColors.copy(
            lavenderCard = DarkPeachCardTint,
            onLavenderCard = DarkOnSurface,
            follicularAccent = DarkPeachFollicularAccent,
            follicularContainer = DarkPeachFollicularTint,
            onFollicularContainer = DarkOnSurface,
            lutealAccent = DarkPeachPrimary,
            lutealContainer = DarkPeachCardTint,
            onLutealContainer = DarkOnSurface,
        )
    }
}

val CycleCareShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun resolveDarkTheme(appearance: ThemeAppearance): Boolean = when (appearance) {
    ThemeAppearance.SYSTEM -> isSystemInDarkTheme()
    ThemeAppearance.LIGHT -> false
    ThemeAppearance.DARK -> true
}

private class LocalizedContextWrapper(
    base: Context,
    private val localized: Context,
) : ContextWrapper(base) {
    override fun getResources(): Resources = localized.resources
    override fun getAssets(): AssetManager = localized.assets
    override fun createConfigurationContext(overrideConfiguration: Configuration): Context =
        localized.createConfigurationContext(overrideConfiguration)
}

@Composable
fun ProvideAppLocale(
    languageCode: String,
    content: @Composable () -> Unit,
) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val locale = remember(languageCode) { Locale.forLanguageTag(languageCode) }
    val localizedContext = remember(baseContext, locale) {
        val config = Configuration(baseContext.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        val configContext = baseContext.createConfigurationContext(config)
        LocalizedContextWrapper(base = baseContext, localized = configContext)
    }
    val localizedConfig = remember(baseConfig, locale) {
        Configuration(baseConfig).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
    }
    SideEffect {
        Locale.setDefault(locale)
    }
    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        content = content,
    )
}

@Composable
fun CycleCareTheme(
    appearance: ThemeAppearance = ThemeAppearance.SYSTEM,
    palette: ThemePalette = ThemePalette.PLUM_IVORY,
    languageCode: String? = null,
    onSetAppearance: (ThemeAppearance) -> Unit = {},
    onSetPalette: (ThemePalette) -> Unit = {},
    onToggleDarkMode: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val darkTheme = resolveDarkTheme(appearance)
    val colorScheme = if (darkTheme) darkSchemeFor(palette) else lightSchemeFor(palette)
    val extendedColors = extendedColorsFor(palette, darkTheme)
    val themeState = CycleCareThemeState(
        appearance = appearance,
        palette = palette,
        isDark = darkTheme,
        onSetAppearance = onSetAppearance,
        onSetPalette = onSetPalette,
        onToggleDarkMode = onToggleDarkMode,
    )

    val themedContent: @Composable () -> Unit = {
        CompositionLocalProvider(
            LocalCycleCareColors provides extendedColors,
            LocalCycleCareThemeState provides themeState,
        ) {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = CycleCareTypography,
                shapes = CycleCareShapes,
                content = content,
            )
        }
    }

    if (languageCode != null) {
        ProvideAppLocale(languageCode = languageCode, content = themedContent)
    } else {
        themedContent()
    }
}

object CycleCareThemeExtras {
    val colors: CycleCareExtendedColors
        @Composable get() = LocalCycleCareColors.current

    val themeState: CycleCareThemeState
        @Composable get() = LocalCycleCareThemeState.current
}
