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

import android.os.CountDownTimer
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.TimeMark
import kotlin.time.TimeSource

fun Instant.toTimeMark(): TimeMark {
    val nowInstant = Clock.System.now()
    val nowTimeMark = TimeSource.Monotonic.markNow()
    val timeFromNow = this - nowInstant
    return nowTimeMark + timeFromNow
}

/** Creates an unstarted timer that calls [onTimerFinish] after [milliseconds] unless cancelled. */
fun createRefreshTimer(milliseconds: Long = 600L, onTimerFinish: () -> Unit): CountDownTimer {
    return object : CountDownTimer(milliseconds, milliseconds) {
        override fun onTick(millisUntilFinished: Long) = Unit

        override fun onFinish() {
            onTimerFinish()
        }
    }
}
