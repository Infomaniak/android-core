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
package com.infomaniak.core.notifications

import android.app.Notification
import android.content.Intent
import androidx.core.app.NotificationCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class NotificationsUtilsCoreTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test
    fun `minimal builder keeps Legacy defaults without requiring a content intent`() {
        val notification = context.buildNotification("channel", android.R.drawable.ic_dialog_info, "title", "body").build()

        assertEquals("channel", notification.channelId)
        assertEquals("title", notification.tickerText)
        assertEquals("title", notification.extras.getCharSequence(Notification.EXTRA_TITLE))
        assertEquals("body", notification.extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
        assertEquals(android.R.drawable.ic_dialog_info, notification.smallIcon.resId)
        assertTrue(notification.flags and Notification.FLAG_AUTO_CANCEL != 0)
        assertFalse(notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
        assertNull(notification.contentIntent)
    }

    @Test
    fun `description stays optional and caller can customize the returned builder`() {
        val notification =
            context
                .buildNotification("channel", android.R.drawable.ic_dialog_info, "title")
                .setAutoCancel(false)
                .build()

        assertFalse(notification.extras.containsKey(Notification.EXTRA_BIG_TEXT))
        assertFalse(notification.flags and Notification.FLAG_AUTO_CANCEL != 0)
    }

    @Test
    fun `full builder retains alert color and immutable updating pending intent`() {
        val intent = Intent("open.message").putExtra("message", "first")
        val builder =
            context.buildNotification(
                channelId = "channel",
                requestCode = 42,
                intent = intent,
                icon = android.R.drawable.ic_dialog_info,
                iconColor = 0xff123456.toInt(),
                title = "title",
                description = "body",
                onlyAlertOnce = true,
            )
        val notification = builder.build()
        val pendingIntent = notification.contentIntent

        assertEquals(0xff123456.toInt(), notification.color)
        assertTrue(notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
        assertEquals("body", notification.extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
        assertEquals(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE, builder.foregroundServiceBehavior)
        assertTrue(shadowOf(pendingIntent).isImmutable)

        android.app.PendingIntent.getActivity(context, 42, Intent("open.message").putExtra("message", "updated"), PENDING_INTENT_FLAGS)
        assertEquals("updated", shadowOf(pendingIntent).savedIntent.getStringExtra("message"))
    }
}
