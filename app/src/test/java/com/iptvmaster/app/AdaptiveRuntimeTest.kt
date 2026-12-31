package com.iptvmaster.app

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.iptvmaster.app.core.common.isTvDevice
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AdaptiveRuntimeTest {

    @Test
    fun mainActivity_launchesInMobileModeWithLocalIsTvFalse() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(isTvDevice(activity))
            }
        }
    }

    @Test
    @Config(qualifiers = "television")
    fun mainActivity_launchesInTvModeWithLocalIsTvTrue() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(isTvDevice(activity))
            }
        }
    }

    @Test
    fun manifest_declaresAdaptiveFeaturesAndBothLaunchers() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageManager = context.packageManager
        val packageInfo = packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_CONFIGURATIONS,
        )

        val features = packageInfo.reqFeatures?.toList().orEmpty()
        val leanbackFeature = features.find { it.name == PackageManager.FEATURE_LEANBACK }
        val touchscreenFeature = features.find { it.name == "android.hardware.touchscreen" }
        assertNotNull(leanbackFeature)
        assertNotNull(touchscreenFeature)
        assertFalse(leanbackFeature!!.flags and android.content.pm.FeatureInfo.FLAG_REQUIRED != 0)
        assertFalse(touchscreenFeature!!.flags and android.content.pm.FeatureInfo.FLAG_REQUIRED != 0)

        val launcherActivities = packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName),
            0,
        )
        val leanbackActivities = packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(context.packageName),
            0,
        )
        assertTrue(launcherActivities.any { it.activityInfo.name == MainActivity::class.java.name })
        assertTrue(leanbackActivities.any { it.activityInfo.name == MainActivity::class.java.name })
    }

    @Test
    fun manifest_disablesCloudBackupForLocalCredentials() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0)
        val resId = context.resources.getIdentifier("data_extraction_rules", "xml", context.packageName)
        assertTrue(resId != 0)
        val parser = context.resources.getXml(resId)
        val tags = mutableListOf<String>()
        var event = parser.eventType
        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (event == org.xmlpull.v1.XmlPullParser.START_TAG) {
                tags.add(parser.name)
            }
            event = parser.next()
        }
        assertTrue("cloud-backup" in tags)
        assertTrue("device-transfer" in tags)
        assertTrue("exclude" in tags)
    }
}
