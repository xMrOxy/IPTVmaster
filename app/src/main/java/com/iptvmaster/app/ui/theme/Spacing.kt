package com.iptvmaster.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class IptvSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val screenHorizontal: Dp = 16.dp,
    val cardGap: Dp = 12.dp,
)

val MobileSpacing = IptvSpacing(
    screenHorizontal = 16.dp,
    cardGap = 12.dp,
)

val TabletSpacing = IptvSpacing(
    xs = 6.dp,
    sm = 10.dp,
    md = 14.dp,
    lg = 20.dp,
    xl = 28.dp,
    xxl = 36.dp,
    screenHorizontal = 24.dp,
    cardGap = 14.dp,
)

val TvSpacing = IptvSpacing(
    screenHorizontal = 32.dp,
    cardGap = 16.dp,
)

val LocalSpacing: ProvidableCompositionLocal<IptvSpacing> =
    staticCompositionLocalOf { MobileSpacing }
