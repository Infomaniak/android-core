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
package com.infomaniak.core.ui.view.extension

import android.app.Activity
import android.app.Dialog
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class KeyboardTest {
    @Test
    fun `view requests focus to show the keyboard and can hide it`() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val activity = controller.get()
            val input = EditText(activity)
            activity.setContentView(input)
            val keyboard = shadowOf(activity.getSystemService(InputMethodManager::class.java))

            input.showKeyboard()
            assertTrue(input.hasFocus())
            assertTrue(keyboard.isSoftInputVisible)
            input.hideKeyboard()
            assertFalse(keyboard.isSoftInputVisible)
        }
    }

    @Test
    fun `unfocusable view does not show the keyboard`() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val activity = controller.get()
            val input = EditText(activity).apply { isFocusable = false }
            activity.setContentView(input)
            val keyboard = shadowOf(activity.getSystemService(InputMethodManager::class.java))

            input.showKeyboard()
            assertFalse(keyboard.isSoftInputVisible)
        }
    }

    @Test
    fun `dialog uses the Legacy window soft input mode`() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val dialog = Dialog(controller.get())
            dialog.setContentView(EditText(controller.get()))
            dialog.show()
            dialog.showKeyboard()

            assertEquals(
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE,
                dialog.window!!.attributes.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_STATE,
            )
            dialog.dismiss()
        }
    }
}
