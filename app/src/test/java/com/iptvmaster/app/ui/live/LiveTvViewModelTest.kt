package com.iptvmaster.app.ui.live

import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.domain.model.Profile
import com.iptvmaster.app.domain.model.ProfileType
import com.iptvmaster.app.domain.repository.CatalogRepository
import com.iptvmaster.app.domain.repository.EpgRepository
import com.iptvmaster.app.domain.repository.ProfileRepository
import com.iptvmaster.app.domain.repository.UserLibraryRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveTvViewModelTest {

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

    private fun createViewModel(
        profile: Profile,
        intervalHours: Int,
        maxEndTimeMs: Long?,
        epgRepository: EpgRepository,
    ): LiveTvViewModel {
        val profileRepo = mockk<ProfileRepository>(relaxed = true)
        every { profileRepo.observeActiveProfile() } returns flowOf(profile)
        coEvery { profileRepo.getActiveProfile() } returns profile

        val catalogRepo = mockk<CatalogRepository>(relaxed = true)
        val libraryRepo = mockk<UserLibraryRepository>(relaxed = true)
        val prefs = mockk<UserPreferencesDataStore>(relaxed = true)
        every { prefs.epgTimeOffsetMinutes } returns flowOf(0)
        every { prefs.epgRefreshIntervalHours } returns flowOf(intervalHours)
        coEvery { epgRepository.getMaxEndTimeMs(profile.id) } returns maxEndTimeMs
        coEvery { epgRepository.syncXmltv(profile.id) } returns AppResult.Success(10)

        return LiveTvViewModel(profileRepo, catalogRepo, epgRepository, libraryRepo, prefs, dispatchers)
    }

    @Test
    fun ensureEpgLoaded_skipsSyncWhenFreshWithinTtl() = runTest {
        val now = System.currentTimeMillis()
        val profile = Profile(
            id = 1L,
            name = "Test",
            type = ProfileType.XTREAM,
            lastEpgSyncAtMs = now - 60_000L,
        )
        val epgRepo = mockk<EpgRepository>(relaxed = true)
        val vm = createViewModel(
            profile = profile,
            intervalHours = 12,
            maxEndTimeMs = now + 24 * 3_600_000L,
            epgRepository = epgRepo,
        )

        vm.ensureEpgLoaded()
        advanceUntilIdle()

        coVerify(exactly = 0) { epgRepo.syncXmltv(1L) }
    }

    @Test
    fun ensureEpgLoaded_skipsSyncWhenIntervalIsNever() = runTest {
        val profile = Profile(id = 1L, name = "Test", type = ProfileType.XTREAM, lastEpgSyncAtMs = 0L)
        val epgRepo = mockk<EpgRepository>(relaxed = true)
        val vm = createViewModel(
            profile = profile,
            intervalHours = UserPreferencesDataStore.EPG_REFRESH_NEVER,
            maxEndTimeMs = null,
            epgRepository = epgRepo,
        )

        vm.ensureEpgLoaded()
        advanceUntilIdle()

        coVerify(exactly = 0) { epgRepo.syncXmltv(1L) }
    }

    @Test
    fun ensureEpgLoaded_syncsWhenIntervalIsAlwaysOrDbEmpty() = runTest {
        val now = System.currentTimeMillis()
        val freshProfile = Profile(
            id = 1L,
            name = "Test",
            type = ProfileType.XTREAM,
            lastEpgSyncAtMs = now - 60_000L,
        )
        val epgRepoAlways = mockk<EpgRepository>(relaxed = true)
        val vmAlways = createViewModel(
            profile = freshProfile,
            intervalHours = UserPreferencesDataStore.EPG_REFRESH_ALWAYS,
            maxEndTimeMs = now + 24 * 3_600_000L,
            epgRepository = epgRepoAlways,
        )
        vmAlways.ensureEpgLoaded()
        advanceUntilIdle()
        coVerify(exactly = 1) { epgRepoAlways.syncXmltv(1L) }

        val epgRepoEmpty = mockk<EpgRepository>(relaxed = true)
        val vmEmpty = createViewModel(
            profile = freshProfile,
            intervalHours = 12,
            maxEndTimeMs = null,
            epgRepository = epgRepoEmpty,
        )
        vmEmpty.ensureEpgLoaded()
        advanceUntilIdle()
        coVerify(exactly = 1) { epgRepoEmpty.syncXmltv(1L) }
    }

    @Test
    fun ensureEpgLoaded_appliesCooldownForShortHorizonProvider() = runTest {
        val now = System.currentTimeMillis()
        val recentSyncProfile = Profile(
            id = 1L,
            name = "Short EPG",
            type = ProfileType.XTREAM,
            lastEpgSyncAtMs = now - 5 * 60_000L,
        )
        val epgRepo = mockk<EpgRepository>(relaxed = true)
        val vm = createViewModel(
            profile = recentSyncProfile,
            intervalHours = 12,
            maxEndTimeMs = now + 2 * 3_600_000L,
            epgRepository = epgRepo,
        )
        vm.ensureEpgLoaded()
        advanceUntilIdle()
        coVerify(exactly = 0) { epgRepo.syncXmltv(1L) }
    }
}
