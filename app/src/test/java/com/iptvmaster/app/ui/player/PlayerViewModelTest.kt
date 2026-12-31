package com.iptvmaster.app.ui.player

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import app.cash.turbine.test
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.core.player.IptvPlayerController
import com.iptvmaster.app.core.player.OnlineSubtitleService
import com.iptvmaster.app.core.player.PipManager
import com.iptvmaster.app.core.player.PlaybackProgress
import com.iptvmaster.app.core.player.PlayerNerdStats
import com.iptvmaster.app.core.player.PlayerState
import com.iptvmaster.app.domain.model.Channel
import com.iptvmaster.app.domain.model.EpgProgram
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.domain.repository.CatalogRepository
import com.iptvmaster.app.domain.repository.EpgRepository
import com.iptvmaster.app.domain.repository.UserLibraryRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val dispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = testDispatcher
        override val io: CoroutineDispatcher = testDispatcher
        override val default: CoroutineDispatcher = testDispatcher
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun track(store: ViewModelStore, vm: PlayerViewModel): PlayerViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T = vm as T
        }
        return ViewModelProvider(store, factory)[PlayerViewModel::class.java]
    }

    @Test
    fun saveProgressNow_deletesHistoryItemAtOrAbove95Percent() = runTest(testDispatcher) {
        val store = ViewModelStore()
        val controller = mockk<IptvPlayerController>(relaxed = true)
        every { controller.state } returns MutableStateFlow(PlayerState())
        every { controller.progress } returns MutableStateFlow(
            PlaybackProgress(currentPositionMs = 96_000L, durationMs = 100_000L),
        )
        every { controller.nerdStats } returns MutableStateFlow(PlayerNerdStats())

        val libraryRepo = mockk<UserLibraryRepository>(relaxed = true)
        val prefs = mockk<UserPreferencesDataStore>(relaxed = true)
        every { prefs.playerAspectRatio } returns flowOf("fit")
        every { prefs.seekStepSeconds } returns flowOf(10)
        every { prefs.liveMiniPlayerOnBack } returns flowOf(true)
        every { prefs.epgTimeOffsetMinutes } returns flowOf(0)

        val vm = track(
            store,
            PlayerViewModel(
                playerController = controller,
                onlineSubtitleService = mockk<OnlineSubtitleService>(relaxed = true),
                userLibraryRepository = libraryRepo,
                catalogRepository = mockk<CatalogRepository>(relaxed = true),
                epgRepository = mockk<EpgRepository>(relaxed = true),
                pipManager = PipManager(),
                userPreferencesDataStore = prefs,
                dispatchers = dispatchers,
            ),
        )
        try {
            vm.startPlayback(
                PlaybackRequest(
                    profileId = 1L,
                    contentType = MediaType.VOD,
                    contentId = 55L,
                    title = "Movie",
                    streamUrl = "https://example.com/movie.mp4",
                ),
            )
            vm.saveProgressNow()
            runCurrent()

            coVerify(exactly = 1) { libraryRepo.removeWatchHistoryItem(1L, MediaType.VOD, 55L) }
            coVerify(exactly = 0) { libraryRepo.saveWatchProgress(any()) }
        } finally {
            store.clear()
            runCurrent()
        }
    }

    @Test
    fun activeChannelEpg_staysPopulatedWhenBrowsingAnotherLiveCategory() = runTest(testDispatcher) {
        val store = ViewModelStore()
        val controller = mockk<IptvPlayerController>(relaxed = true)
        every { controller.state } returns MutableStateFlow(PlayerState())
        every { controller.progress } returns MutableStateFlow(PlaybackProgress())
        every { controller.nerdStats } returns MutableStateFlow(PlayerNerdStats())

        val now = System.currentTimeMillis()
        val channel = Channel(
            id = 10L,
            profileId = 1L,
            num = 1,
            name = "Rai 1",
            streamUrl = "https://example.com/live/10.m3u8",
            categoryId = "catA",
            epgChannelId = "rai1.it",
        )
        val program = EpgProgram(
            id = 1L,
            profileId = 1L,
            epgChannelId = "rai1.it",
            title = "TG1",
            startTimeMs = now - 10 * 60_000L,
            endTimeMs = now + 20 * 60_000L,
        )

        val catalogRepo = mockk<CatalogRepository>(relaxed = true)
        coEvery { catalogRepo.getChannelById(1L, 10L) } returns channel
        every { catalogRepo.observeCategories(1L, MediaType.LIVE) } returns flowOf(emptyList())
        every { catalogRepo.observeChannelsByCategory(1L, "catA", 500) } returns flowOf(listOf(channel))
        every { catalogRepo.observeChannelsByCategory(1L, "catB", 500) } returns flowOf(emptyList())

        val epgRepo = mockk<EpgRepository>(relaxed = true)
        every { epgRepo.observeProgramsForChannel(1L, "rai1.it", any(), any()) } returns flowOf(listOf(program))

        val prefs = mockk<UserPreferencesDataStore>(relaxed = true)
        every { prefs.playerAspectRatio } returns flowOf("fit")
        every { prefs.seekStepSeconds } returns flowOf(10)
        every { prefs.liveMiniPlayerOnBack } returns flowOf(true)
        every { prefs.epgTimeOffsetMinutes } returns flowOf(0)

        val vm = track(
            store,
            PlayerViewModel(
                playerController = controller,
                onlineSubtitleService = mockk<OnlineSubtitleService>(relaxed = true),
                userLibraryRepository = mockk<UserLibraryRepository>(relaxed = true),
                catalogRepository = catalogRepo,
                epgRepository = epgRepo,
                pipManager = PipManager(),
                userPreferencesDataStore = prefs,
                dispatchers = dispatchers,
            ),
        )
        try {
            vm.activeChannelEpg.test {
                assertEquals(emptyList<EpgProgram>(), awaitItem())
                vm.startPlayback(
                    PlaybackRequest(
                        profileId = 1L,
                        contentType = MediaType.LIVE,
                        contentId = 10L,
                        title = "Rai 1",
                        streamUrl = channel.streamUrl,
                    ),
                )
                vm.selectLiveCategory("catB")
                advanceTimeBy(100L)
                runCurrent()
                assertEquals(listOf("TG1"), awaitItem().map { it.title })
                cancelAndIgnoreRemainingEvents()
            }
        } finally {
            store.clear()
            runCurrent()
        }
    }
}
