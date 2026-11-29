package com.iptvmaster.e2e.harness

import android.app.Application
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.common.LocalIsTv
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.robolectric.Shadows

@OptIn(ExperimentalCoroutinesApi::class)
class TestDispatcherProvider(
    val testDispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) : DispatcherProvider {
    override val io: CoroutineDispatcher get() = testDispatcher
    override val default: CoroutineDispatcher get() = testDispatcher
    override val main: CoroutineDispatcher get() = testDispatcher
}

object ComposeE2eHarness {

    fun configureRobolectricPlatform(isTv: Boolean) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, isTv)

        val newType = if (isTv) Configuration.UI_MODE_TYPE_TELEVISION else Configuration.UI_MODE_TYPE_NORMAL
        (app.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.let { uiModeManager ->
            Shadows.shadowOf(uiModeManager).currentModeType = newType
        }

        val config = app.resources.configuration
        config.uiMode = (config.uiMode and Configuration.UI_MODE_TYPE_MASK.inv()) or newType
        @Suppress("DEPRECATION")
        app.resources.updateConfiguration(config, app.resources.displayMetrics)
    }

    @Composable
    fun AdaptiveTestHost(
        isTv: Boolean,
        content: @Composable () -> Unit,
    ) {
        CompositionLocalProvider(LocalIsTv provides isTv) {
            content()
        }
    }
}

fun ComposeTestRule.waitUntilNodeWithText(
    text: String,
    substring: Boolean = false,
    timeoutMillis: Long = 5_000L,
) {
    waitUntil(timeoutMillis = timeoutMillis) {
        onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
    }
}

fun ComposeTestRule.waitUntilNodeWithContentDescription(
    label: String,
    substring: Boolean = false,
    timeoutMillis: Long = 5_000L,
) {
    waitUntil(timeoutMillis = timeoutMillis) {
        onAllNodesWithContentDescription(label, substring = substring).fetchSemanticsNodes().isNotEmpty()
    }
}

@OptIn(ExperimentalTestApi::class)
fun SemanticsNodeInteraction.performDpadKey(key: Key): SemanticsNodeInteraction =
    performKeyInput {
        pressKey(key)
    }

fun SemanticsNodeInteraction.performDpadSelect(): SemanticsNodeInteraction =
    performDpadKey(Key.DirectionCenter)
