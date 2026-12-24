package com.iptvmaster.app.core.common

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration

val LocalIsTv: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }
val LocalIsTablet: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

@Composable
fun rememberIsTablet(isTv: Boolean = LocalIsTv.current): Boolean {
    val config = LocalConfiguration.current
    return !isTv && config.smallestScreenWidthDp >= 600 && config.screenWidthDp >= 600
}

fun isTvDevice(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    val isTvUiModeManager = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    val isTvConfig =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) ==
            Configuration.UI_MODE_TYPE_TELEVISION
    val hasLeanback = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    return isTvUiModeManager || isTvConfig || hasLeanback
}
