package com.iptvmaster.app.core.common

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
) {
    SYSTEM("system", ""),
    ENGLISH("en", "English"),
    ITALIAN("it", "Italiano"),
    ;

    fun resolveLocale(systemLocale: Locale): Locale = when (this) {
        SYSTEM -> systemLocale
        ENGLISH -> Locale.ENGLISH
        ITALIAN -> Locale.ITALIAN
    }

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SYSTEM
    }
}

val LocalAppLocale = staticCompositionLocalOf<Locale> { Locale.getDefault() }

fun Context.systemDefaultLocale(): Locale {
    val sysConfig = Resources.getSystem().configuration
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        sysConfig.locales.get(0) ?: Locale.getDefault()
    } else {
        @Suppress("DEPRECATION")
        sysConfig.locale ?: Locale.getDefault()
    }
}

fun Context.withAppLocale(
    locale: Locale,
    baseConfiguration: Configuration = resources.configuration,
): Pair<Context, Configuration> {
    val config = Configuration(baseConfiguration)
    config.setLocale(locale)
    val localizedResources = createConfigurationContext(config).resources
    val wrappedContext = object : ContextWrapper(this) {
        override fun getResources(): Resources = localizedResources
    }
    return wrappedContext to config
}
