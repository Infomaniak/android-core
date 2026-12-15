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

package com.infomaniak.core.webview.ui

import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class WebViewActivityTest {

    private val initialNightMode = AppCompatDelegate.getDefaultNightMode()

    @After
    fun restoreNightMode() {
        AppCompatDelegate.setDefaultNightMode(initialNightMode)
    }

    @Test
    @Config(qualifiers = "car-notnight")
    fun `forced dark mode preserves the host UI type`() {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)

        Robolectric.buildActivity(WebViewActivity::class.java).use { controller ->
            val activity = controller.get()
            activity.setTheme(android.R.style.Theme_Material_Light_NoActionBar)
            controller.create()

            val uiMode = activity.resources.configuration.uiMode
            assertEquals(Configuration.UI_MODE_NIGHT_YES, uiMode and Configuration.UI_MODE_NIGHT_MASK)
            assertEquals(Configuration.UI_MODE_TYPE_CAR, uiMode and Configuration.UI_MODE_TYPE_MASK)
        }
    }

    @Test
    @Config(qualifiers = "night")
    fun `forced light mode overrides a dark host`() {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)

        Robolectric.buildActivity(WebViewActivity::class.java).use { controller ->
            assertEquals(
                Configuration.UI_MODE_NIGHT_NO,
                controller.get().resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK,
            )
        }
    }

    @Test
    @Config(qualifiers = "night")
    fun `follow system keeps the host night mode`() {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

        Robolectric.buildActivity(WebViewActivity::class.java).use { controller ->
            assertEquals(
                Configuration.UI_MODE_NIGHT_YES,
                controller.get().resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK,
            )
        }
    }
}
