package com.iptvmaster.app

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.iptvmaster.app.core.common.AppLanguage
import com.iptvmaster.app.core.common.LocalIsTablet
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.core.common.isTvDevice
import com.iptvmaster.app.core.common.rememberIsTablet
import com.iptvmaster.app.core.common.systemDefaultLocale
import com.iptvmaster.app.core.common.withAppLocale
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.core.player.PipManager
import com.iptvmaster.app.ui.navigation.IptvAppShell
import com.iptvmaster.app.ui.theme.IptvTheme
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var pipManager: PipManager

    @Inject
    lateinit var userPreferencesDataStore: UserPreferencesDataStore

    private var appliedLocale: Locale? = null
    private var localizedResources: Resources? = null

    internal fun applyAppLocale(locale: Locale, baseConfiguration: Configuration? = null) {
        val base = baseContext ?: return
        val sourceConfig = baseConfiguration ?: base.resources.configuration
        if (appliedLocale == locale && localizedResources != null && baseConfiguration == null) {
            return
        }
        appliedLocale = locale
        Locale.setDefault(locale)
        val config = Configuration(sourceConfig)
        config.setLocale(locale)
        localizedResources = base.createConfigurationContext(config).resources
    }

    override fun getResources(): Resources = localizedResources ?: super.getResources()

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        appliedLocale?.let { applyAppLocale(it, newConfig) }
    }

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_PIP_TOGGLE_PLAY_PAUSE) {
                pipManager.togglePlayPauseAction?.invoke()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val isTv = isTvDevice(this)
        if (!isTv) {
            enableEdgeToEdge()
        }
        super.onCreate(savedInstanceState)

        ContextCompat.registerReceiver(
            this,
            pipActionReceiver,
            IntentFilter(ACTION_PIP_TOGGLE_PLAY_PAUSE),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        lifecycleScope.launch {
            pipManager.enterPipRequests.collect {
                enterPipIfSupported()
            }
        }

        lifecycleScope.launch {
            pipManager.isPlaying.collect { playing ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode) {
                    setPictureInPictureParams(buildPipParams(playing))
                }
            }
        }

        setContent {
            val isTablet = rememberIsTablet(isTv = isTv)
            CompositionLocalProvider(
                LocalIsTv provides isTv,
                LocalIsTablet provides isTablet,
            ) {
                IptvTheme(isTv = isTv, isTablet = isTablet) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        IptvAppShell()
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (!isInPictureInPictureMode) {
            pipManager.pauseAction?.invoke()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipManager.setInPipMode(isInPictureInPictureMode)
    }

    override fun onStop() {
        super.onStop()
        if (!isInPictureInPictureMode) {
            pipManager.pauseAction?.invoke()
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipActionReceiver) }
        super.onDestroy()
    }

    private fun enterPipIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                enterPictureInPictureMode(buildPipParams(pipManager.isPlaying.value))
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildPipParams(isPlaying: Boolean): PictureInPictureParams {
        val intent = Intent(ACTION_PIP_TOGGLE_PLAY_PAUSE).setPackage(packageName)
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            REQUEST_CODE_PIP_TOGGLE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val iconRes = if (isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val resolvedLocale = AppLanguage.fromCode(userPreferencesDataStore.currentAppLanguageCode())
            .resolveLocale(systemDefaultLocale())
        val (localizedContext, _) = withAppLocale(resolvedLocale)
        val title = localizedContext.getString(
            if (isPlaying) R.string.action_pause else R.string.action_play,
        )
        val action = RemoteAction(
            Icon.createWithResource(this, iconRes),
            title,
            title,
            pendingIntent,
        )
        return PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .setActions(listOf(action))
            .build()
    }

    companion object {
        private const val ACTION_PIP_TOGGLE_PLAY_PAUSE = "com.iptvmaster.app.ACTION_PIP_TOGGLE_PLAY_PAUSE"
        private const val REQUEST_CODE_PIP_TOGGLE = 1001
    }
}
