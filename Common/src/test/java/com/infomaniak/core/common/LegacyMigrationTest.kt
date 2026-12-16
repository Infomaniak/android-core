/*
 * Infomaniak Core - Android
 * Copyright (C) 2026 Infomaniak Network SA
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.infomaniak.core.common

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.CountDownTimer
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import com.infomaniak.core.common.extensions.hasSupportedApplications
import com.infomaniak.core.common.extensions.lockOrientationForSmallScreens
import com.infomaniak.core.common.extensions.openAppNotificationSettings
import com.infomaniak.core.common.extensions.openAppSettings
import com.infomaniak.core.common.extensions.openUrl
import com.infomaniak.core.common.extensions.removeAccents
import com.infomaniak.core.common.extensions.shouldShowPermissionRationaleForAll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implements
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class LegacyMigrationTest {
    @Test
    fun `app settings keep the legacy action category package URI and flags`() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val activity = controller.get()
            activity.openAppSettings()

            val intent = shadowOf(activity).nextStartedActivity
            assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
            assertEquals(setOf(Intent.CATEGORY_DEFAULT), intent.categories)
            assertEquals("package:${activity.packageName}", intent.dataString)
            assertNull(intent.extras)
            assertEquals(0, intent.flags)
        }
    }

    @Test
    fun `notification settings keep the legacy action and app package extra`() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val activity = controller.get()
            activity.openAppNotificationSettings()

            val intent = shadowOf(activity).nextStartedActivity
            assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, intent.action)
            assertEquals(setOf(Settings.EXTRA_APP_PACKAGE), intent.extras?.keySet())
            assertEquals(activity.packageName, intent.getStringExtra(Settings.EXTRA_APP_PACKAGE))
            assertNull(intent.data)
            assertNull(intent.categories)
            assertEquals(0, intent.flags)
        }
    }

    @Test
    fun `permission helper requires a rationale for every permission and accepts an empty array`() {
        val activity = object : Activity() {
            override fun shouldShowRequestPermissionRationale(permission: String): Boolean = permission != "no-rationale"
        }

        assertTrue(activity.shouldShowPermissionRationaleForAll(arrayOf("first", "second")))
        assertFalse(activity.shouldShowPermissionRationaleForAll(arrayOf("first", "no-rationale")))
        assertTrue(activity.shouldShowPermissionRationaleForAll(emptyArray()))
    }

    @Test
    fun `openUrl keeps the existing task by default`() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            controller.get().openUrl("https://infomaniak.com")

            val intent = shadowOf(controller.get()).nextStartedActivity
            assertEquals(Intent.ACTION_VIEW, intent.action)
            assertEquals("https://infomaniak.com", intent.dataString)
            assertEquals(0, intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    @Test
    fun `openUrl explicitly allows a non-Activity context`() {
        val context: Context = ContextWrapper(RuntimeEnvironment.getApplication())

        context.openUrl("https://infomaniak.com", openInNewTask = true)

        val intent = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
        assertEquals("https://infomaniak.com", intent.dataString)
    }

    @Test
    fun `hasSupportedApplications requires a default matching activity`() {
        val context = RuntimeEnvironment.getApplication()
        val action = "com.infomaniak.core.common.TEST_ACTION"
        val intent = Intent(action)
        val filter = IntentFilter(action).apply { addCategory(Intent.CATEGORY_DEFAULT) }
        val component = ComponentName(context, Activity::class.java)
        val packageManager = shadowOf(context.packageManager)

        assertFalse(intent.hasSupportedApplications(context))

        packageManager.addActivityIfNotPresent(component)
        packageManager.addIntentFilterForActivity(component, filter)

        assertTrue(intent.hasSupportedApplications(context))
    }

    @Test
    fun `orientation locks below four inches on a long screen only`() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val activity = controller.get()
            val metrics = activity.resources.displayMetrics
            val configuration = activity.resources.configuration
            val originalMetrics = DisplayMetrics().apply { setTo(metrics) }
            val originalScreenLayout = configuration.screenLayout

            try {
                metrics.xdpi = 100f
                metrics.ydpi = 100f
                metrics.heightPixels = 800
                metrics.widthPixels = 399
                configuration.screenLayout = Configuration.SCREENLAYOUT_LONG_YES

                activity.lockOrientationForSmallScreens()
                assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, activity.requestedOrientation)

                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
                metrics.widthPixels = 400
                activity.lockOrientationForSmallScreens()
                assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR, activity.requestedOrientation)

                metrics.widthPixels = 399
                configuration.screenLayout = Configuration.SCREENLAYOUT_LONG_NO
                activity.lockOrientationForSmallScreens()
                assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR, activity.requestedOrientation)
            } finally {
                metrics.setTo(originalMetrics)
                configuration.screenLayout = originalScreenLayout
            }
        }
    }

    @Test
    fun `removeAccents preserves Legacy normalization including non-Latin text`() {
        assertEquals("Ete deja", "\u00c9t\u00e9 d\u00e9j\u00e0".removeAccents())
        assertEquals("cafe", "cafe\u0301".removeAccents())
        assertEquals("\u00f8 \u0142 \u4e2d\u6587", "\u00f8 \u0142 \u4e2d\u6587".removeAccents())
        assertEquals("", "".removeAccents())
    }

    @Test
    @Config(shadows = [RealCountDownTimer::class])
    fun `refresh timer waits for start and finishes once after 600 ms by default`() {
        val mainLooper = shadowOf(Looper.getMainLooper())
        var finishes = 0
        val timer = createRefreshTimer { finishes++ }

        mainLooper.idleFor(Duration.ofMillis(600))
        assertEquals(0, finishes)

        timer.start()
        mainLooper.idleFor(Duration.ofMillis(599))
        assertEquals(0, finishes)
        mainLooper.idleFor(Duration.ofMillis(1))
        assertEquals(1, finishes)
        mainLooper.idleFor(Duration.ofMillis(600))
        assertEquals(1, finishes)
    }

    @Test
    @Config(shadows = [RealCountDownTimer::class])
    fun `refresh timer can be cancelled and restarted with a custom delay`() {
        val mainLooper = shadowOf(Looper.getMainLooper())
        var finishes = 0
        val timer = createRefreshTimer(milliseconds = 25L) { finishes++ }

        timer.start()
        mainLooper.idleFor(Duration.ofMillis(24))
        assertEquals(0, finishes)
        timer.cancel()
        mainLooper.idleFor(Duration.ofMillis(25))
        assertEquals(0, finishes)

        timer.start()
        mainLooper.idleFor(Duration.ofMillis(24))
        assertEquals(0, finishes)
        mainLooper.idleFor(Duration.ofMillis(1))
        assertEquals(1, finishes)
    }

    // The default Robolectric shadow tracks start/cancel without scheduling any callbacks.
    @Implements(CountDownTimer::class)
    class RealCountDownTimer
}
