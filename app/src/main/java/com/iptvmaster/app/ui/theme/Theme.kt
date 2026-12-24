package com.iptvmaster.app.ui.theme

import androidx.compose.material3.MaterialTheme as M3MaterialTheme
import androidx.compose.material3.darkColorScheme as m3DarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.darkColorScheme as tvDarkColorScheme
import com.iptvmaster.app.core.common.LocalIsTablet
import com.iptvmaster.app.core.common.LocalIsTv

private val MobileDarkColorScheme = m3DarkColorScheme(
    primary = IptvPrimary,
    onPrimary = IptvOnPrimary,
    primaryContainer = IptvPrimaryContainer,
    onPrimaryContainer = IptvOnPrimaryContainer,
    secondary = IptvSecondary,
    onSecondary = IptvOnSecondary,
    secondaryContainer = IptvSecondaryContainer,
    onSecondaryContainer = IptvOnSecondaryContainer,
    tertiary = IptvTertiary,
    onTertiary = IptvOnTertiary,
    background = IptvBackground,
    onBackground = IptvOnBackground,
    surface = IptvSurface,
    onSurface = IptvOnSurface,
    surfaceVariant = IptvSurfaceVariant,
    onSurfaceVariant = IptvOnSurfaceVariant,
    outline = IptvOutline,
    error = IptvError,
    onError = IptvOnError,
    errorContainer = IptvErrorContainer,
    onErrorContainer = IptvOnErrorContainer,
)

private val TvDarkColorScheme = tvDarkColorScheme(
    primary = IptvPrimary,
    onPrimary = IptvOnPrimary,
    primaryContainer = IptvPrimaryContainer,
    onPrimaryContainer = IptvOnPrimaryContainer,
    secondary = IptvSecondary,
    onSecondary = IptvOnSecondary,
    secondaryContainer = IptvSecondaryContainer,
    onSecondaryContainer = IptvOnSecondaryContainer,
    tertiary = IptvTertiary,
    onTertiary = IptvOnTertiary,
    background = IptvBackground,
    onBackground = IptvOnBackground,
    surface = IptvSurface,
    onSurface = IptvOnSurface,
    surfaceVariant = IptvSurfaceVariant,
    onSurfaceVariant = IptvOnSurfaceVariant,
    border = IptvOutline,
    error = IptvError,
    onError = IptvOnError,
    errorContainer = IptvErrorContainer,
    onErrorContainer = IptvOnErrorContainer,
)

@Composable
fun IptvTheme(
    isTv: Boolean = LocalIsTv.current,
    isTablet: Boolean = LocalIsTablet.current,
    content: @Composable () -> Unit,
) {
    val spacing = when {
        isTv -> TvSpacing
        isTablet -> TabletSpacing
        else -> MobileSpacing
    }
    CompositionLocalProvider(LocalSpacing provides spacing) {
        M3MaterialTheme(
            colorScheme = MobileDarkColorScheme,
            typography = if (isTablet) IptvTabletTypography else IptvTypography,
        ) {
            TvMaterialTheme(
                colorScheme = TvDarkColorScheme,
                typography = IptvTvTypography,
                content = content,
            )
        }
    }
}
