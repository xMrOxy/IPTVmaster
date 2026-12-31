package com.iptvmaster.app.ui.navigation

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.iptvmaster.app.MainActivity
import com.iptvmaster.app.core.common.AppLanguage
import com.iptvmaster.app.core.common.LocalAppLocale
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.core.common.systemDefaultLocale
import com.iptvmaster.app.core.common.withAppLocale
import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.core.player.OnlineSubtitleService
import com.iptvmaster.app.core.update.AppUpdateInfo
import com.iptvmaster.app.core.update.AppUpdateManager
import com.iptvmaster.app.core.update.AppUpdateState
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.domain.model.SyncState
import com.iptvmaster.app.domain.repository.CatalogRepository
import com.iptvmaster.app.domain.repository.EpgRepository
import com.iptvmaster.app.domain.repository.ProfileRepository
import com.iptvmaster.app.ui.components.AppUpdateDialog
import com.iptvmaster.app.ui.home.HomeScreen
import com.iptvmaster.app.ui.live.LiveTvScreen
import com.iptvmaster.app.ui.login.LoginScreen
import com.iptvmaster.app.ui.player.PlayerScreen
import com.iptvmaster.app.ui.search.SearchScreen
import com.iptvmaster.app.ui.series.SeriesDetailScreen
import com.iptvmaster.app.ui.series.SeriesScreen
import com.iptvmaster.app.ui.settings.SettingsCategory
import com.iptvmaster.app.ui.settings.SettingsCategoryScreen
import com.iptvmaster.app.ui.settings.SettingsScreen
import com.iptvmaster.app.ui.speedtest.SpeedTestScreen
import com.iptvmaster.app.ui.theme.IptvBackground
import com.iptvmaster.app.ui.theme.IptvPrimary
import com.iptvmaster.app.ui.vod.VodDetailScreen
import com.iptvmaster.app.ui.vod.VodScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AppShellViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val catalogRepository: CatalogRepository,
    private val epgRepository: EpgRepository,
    private val onlineSubtitleService: OnlineSubtitleService,
    private val userPreferencesDataStore: UserPreferencesDataStore,
    private val appUpdateManager: AppUpdateManager,
) : ViewModel() {
    val hasActiveProfile: StateFlow<Boolean?> = profileRepository.observeActiveProfile()
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val appLanguage: StateFlow<AppLanguage> = userPreferencesDataStore.appLanguage
        .map { AppLanguage.fromCode(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLanguage.SYSTEM)

    val updateState: StateFlow<AppUpdateState> = appUpdateManager.state

    private var startupUpdateChecked = false

    fun checkStartupUpdateIfEnabled() {
        if (startupUpdateChecked) return
        startupUpdateChecked = true
        viewModelScope.launch {
            appUpdateManager.clearDownloadedApks()
            onlineSubtitleService.clearCachedSubtitles()
            if (userPreferencesDataStore.autoUpdateCheckEnabled.first()) {
                appUpdateManager.checkForUpdates(manual = false)
            }
        }
        viewModelScope.launch {
            if (!userPreferencesDataStore.autoSyncOnStartup.first()) return@launch
            val profile = profileRepository.observeActiveProfile().first() ?: return@launch
            if (catalogRepository.syncState.first() is SyncState.InProgress) return@launch
            val result = catalogRepository.syncProfile(profile.id)
            if (result is AppResult.Success) {
                epgRepository.syncXmltv(profile.id)
            }
        }
    }

    fun startUpdateDownload(info: AppUpdateInfo) {
        viewModelScope.launch { appUpdateManager.downloadUpdate(info) }
    }

    fun skipUpdateVersion(versionName: String) {
        viewModelScope.launch { appUpdateManager.skipVersion(versionName) }
    }

    fun dismissUpdateDialog() {
        appUpdateManager.dismiss()
    }
}

@Composable
fun IptvAppShell(
    appShellViewModel: AppShellViewModel = hiltViewModel(),
) {
    val hasActiveProfile by appShellViewModel.hasActiveProfile.collectAsStateWithLifecycle()
    val appLanguage by appShellViewModel.appLanguage.collectAsStateWithLifecycle()
    val updateState by appShellViewModel.updateState.collectAsStateWithLifecycle()
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val systemLocale = remember(baseContext) { baseContext.systemDefaultLocale() }
    val targetLocale = remember(appLanguage, systemLocale) { appLanguage.resolveLocale(systemLocale) }
    val (localizedContext, localizedConfig) = remember(baseContext, baseConfig, targetLocale) {
        baseContext.findMainActivity()?.applyAppLocale(targetLocale, baseConfig)
        baseContext.withAppLocale(targetLocale, baseConfig)
    }

    var minSplashElapsed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(1600L)
        minSplashElapsed = true
        appShellViewModel.checkStartupUpdateIfEnabled()
    }

    val showSplash = !minSplashElapsed || hasActiveProfile == null

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalAppLocale provides targetLocale,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
        // Freeze startDestination once resolved so saving a profile mid-sync doesn't reset NavHost.
        var resolvedStart by remember { mutableStateOf<String?>(null) }
        if (resolvedStart == null && hasActiveProfile != null) {
            resolvedStart = if (hasActiveProfile == true) Route.Home.route else Route.Login.route
        }

        val startDest = resolvedStart
        if (startDest != null) {
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route
            val isTv = LocalIsTv.current
            val isPlayer = currentRoute?.startsWith("player") == true

            IptvNavHost(
                navController = navController,
                startDestination = startDest,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (!isTv && !isPlayer) Modifier.safeDrawingPadding() else Modifier),
            )
        }

        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut(animationSpec = tween(durationMillis = 400)),
        ) {
            SplashOverlay()
        }

        if (!showSplash) {
            AppUpdateDialog(
                state = updateState,
                onStartDownload = appShellViewModel::startUpdateDownload,
                onSkipVersion = appShellViewModel::skipUpdateVersion,
                onDismiss = appShellViewModel::dismissUpdateDialog,
            )
        }
        }
    }
}

private tailrec fun Context.findMainActivity(): MainActivity? = when (this) {
    is MainActivity -> this
    is ContextWrapper -> baseContext.findMainActivity()
    else -> null
}

@Composable
private fun SplashOverlay() {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        started = true
    }

    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.85f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "splashScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "splashAlpha",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IptvBackground),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .alpha(alpha),
        ) {
            Icon(
                imageVector = Icons.Default.LiveTv,
                contentDescription = null,
                tint = IptvPrimary,
                modifier = Modifier.size(72.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "IPTVmaster",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun IptvNavHost(
    navController: NavHostController,
    startDestination: String,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        // Keep a subtle 140ms fade-in while removing the exiting screen immediately to prevent ghost taps.
        enterTransition = { fadeIn(animationSpec = tween(durationMillis = 140)) },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { fadeIn(animationSpec = tween(durationMillis = 140)) },
        popExitTransition = { ExitTransition.None },
        modifier = modifier,
    ) {
        composable(Route.Login.route) {
            LoginScreen(
                canNavigateBack = navController.previousBackStackEntry != null,
                onBack = { navController.popBackStack() },
                onNavigateHome = {
                    navController.navigate(Route.Home.route) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(Route.Home.route) {
            HomeScreen(
                onOpenLiveTv = { navController.navigate(Route.LiveTv.route) },
                onOpenVod = { navController.navigate(Route.Vod.route) },
                onOpenSeries = { navController.navigate(Route.Series.route) },
                onOpenSearch = { navController.navigate(Route.Search.route) },
                onOpenSettings = { navController.navigate(Route.Settings.route) },
                onSwitchProfile = { navController.navigate(Route.Login.route) },
            )
        }
        composable(Route.LiveTv.route) {
            LiveTvScreen(
                onBack = { navController.popBackStack() },
                onOpenSearch = { navController.navigate(Route.Search.route) },
                onPlay = { req -> navController.navigate(Route.Player.create(req)) },
            )
        }
        composable(Route.Vod.route) {
            VodScreen(
                onBack = { navController.popBackStack() },
                onOpenSearch = { navController.navigate(Route.Search.route) },
                onPlay = { req -> navController.navigate(Route.Player.create(req)) },
                onOpenDetail = { vodId -> navController.navigate(Route.VodDetail.create(vodId)) },
            )
        }
        composable(Route.Series.route) {
            SeriesScreen(
                onBack = { navController.popBackStack() },
                onOpenSearch = { navController.navigate(Route.Search.route) },
                onPlay = { req -> navController.navigate(Route.Player.create(req)) },
                onOpenDetail = { seriesId -> navController.navigate(Route.SeriesDetail.create(seriesId)) },
            )
        }
        composable(Route.Search.route) {
            SearchScreen(
                onBack = { navController.popBackStack() },
                onPlay = { req -> navController.navigate(Route.Player.create(req)) },
                onOpenVodDetail = { vodId -> navController.navigate(Route.VodDetail.create(vodId)) },
                onOpenSeriesDetail = { seriesId -> navController.navigate(Route.SeriesDetail.create(seriesId)) },
            )
        }
        composable(Route.Settings.route) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenCategory = { cat -> navController.navigate(Route.SettingsCategory.create(cat.name)) },
            )
        }
        composable(
            route = Route.SettingsCategory.route,
            arguments = listOf(navArgument("category") { type = NavType.StringType }),
        ) { entry ->
            val rawCat = entry.arguments?.getString("category")
            val category = runCatching { SettingsCategory.valueOf(rawCat ?: "") }
                .getOrDefault(SettingsCategory.GENERAL)
            SettingsCategoryScreen(
                category = category,
                onBack = { navController.popBackStack() },
                onOpenSpeedTest = { navController.navigate(Route.SpeedTest.route) },
                onSwitchProfile = { navController.navigate(Route.Login.route) },
            )
        }
        composable(Route.SpeedTest.route) {
            SpeedTestScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = Route.VodDetail.route,
            arguments = listOf(navArgument("vodId") { type = NavType.LongType }),
        ) { entry ->
            val vodId = entry.arguments?.getLong("vodId") ?: 0L
            VodDetailScreen(
                vodId = vodId,
                onBack = { navController.popBackStack() },
                onPlay = { req -> navController.navigate(Route.Player.create(req)) },
            )
        }
        composable(
            route = Route.SeriesDetail.route,
            arguments = listOf(navArgument("seriesId") { type = NavType.LongType }),
        ) { entry ->
            val seriesId = entry.arguments?.getLong("seriesId") ?: 0L
            SeriesDetailScreen(
                seriesId = seriesId,
                onBack = { navController.popBackStack() },
                onPlay = { req -> navController.navigate(Route.Player.create(req)) },
            )
        }
        composable(
            route = Route.Player.route,
            arguments = listOf(
                navArgument("profileId") { type = NavType.LongType },
                navArgument("contentType") { type = NavType.StringType },
                navArgument("contentId") { type = NavType.LongType },
                navArgument("seriesId") { type = NavType.LongType; defaultValue = -1L },
                navArgument("title") { type = NavType.StringType; defaultValue = "" },
                navArgument("subtitle") { type = NavType.StringType; defaultValue = "" },
                navArgument("artworkUrl") { type = NavType.StringType; defaultValue = "" },
                navArgument("streamUrl") { type = NavType.StringType; defaultValue = "" },
                navArgument("resumeMs") { type = NavType.LongType; defaultValue = 0L },
            ),
        ) { entry ->
            val args = entry.arguments!!
            val req = PlaybackRequest(
                profileId = args.getLong("profileId"),
                contentType = parseMediaType(args.getString("contentType")),
                contentId = args.getLong("contentId"),
                seriesId = args.getLong("seriesId").takeIf { it > 0L },
                title = args.getString("title").orEmpty(),
                subtitle = args.getString("subtitle").orEmpty().takeIf { it.isNotBlank() },
                artworkUrl = args.getString("artworkUrl").orEmpty().takeIf { it.isNotBlank() },
                streamUrl = args.getString("streamUrl").orEmpty(),
                resumePositionMs = args.getLong("resumeMs"),
            )
            PlayerScreen(
                request = req,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
