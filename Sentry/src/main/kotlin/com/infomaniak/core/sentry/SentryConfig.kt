/*
 * Infomaniak Core - Android
 * Copyright (C) 2025-2026 Infomaniak Network SA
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
package com.infomaniak.core.sentry

import android.app.Application
import android.app.backup.BackupAgent
import android.content.Context
import com.infomaniak.core.network.models.exceptions.NetworkException
import io.sentry.Sentry
import io.sentry.SentryEvent
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid
import io.sentry.android.core.SentryAndroidOptions
import io.sentry.android.fragment.FragmentLifecycleIntegration
import io.sentry.android.fragment.FragmentLifecycleState
import kotlin.coroutines.cancellation.CancellationException

object SentryConfig {
    fun Context.configureSentry(
        isDebug: Boolean,
        isSentryTrackingEnabled: () -> Boolean,
        isFilteredException: (Throwable?) -> Boolean = { false }
    ) {
        check(this is Application || this is BackupAgent)
        SentryAndroid.init(this) { options: SentryAndroidOptions ->
            // Sessions bypass beforeSend and this option is only read here: a change of consent applies on the next launch
            options.isEnableAutoSessionTracking = isSentryTrackingEnabled()
            options.sessionReplay.sessionSampleRate = 0.0
            options.sessionReplay.onErrorSampleRate = 0.0
            options.isSendClientReports = isSentryTrackingEnabled()
            // Register the callback as an option
            options.beforeSend = SentryOptions.BeforeSendCallback { event: SentryEvent, _: Any? ->
                /**
                 * Reasons to discard Sentry events :
                 * - Application is in Debug mode
                 * - User deactivated Sentry tracking in DataManagement settings
                 * - The exception was a [NetworkException] or a [CancellationException], and we don't want to send them to Sentry
                 * - App specific exceptions defined when the method is called
                 */
                when {
                    shouldBeDiscarded(event, isDebug, isSentryTrackingEnabled(), isFilteredException) -> null
                    else -> event
                }
            }
            if (this is Application) options.addIntegration(
                FragmentLifecycleIntegration(
                    application = this,
                    filterFragmentLifecycleBreadcrumbs = setOf(
                        FragmentLifecycleState.CREATED,
                        FragmentLifecycleState.STARTED,
                        FragmentLifecycleState.RESUMED,
                        FragmentLifecycleState.PAUSED,
                        FragmentLifecycleState.STOPPED,
                        FragmentLifecycleState.DESTROYED,
                    ),
                    enableAutoFragmentLifecycleTracing = true,
                )
            )
        }

        Sentry.configureScope { scope ->
            scope.setTag("FlavorType", getFlavor())
            scope.setTag("PlayServicesLinked", arePlayServicesAvailable().toString())
        }

        if (this is Application) sentryConfigScopeOnActivityCreated { scope ->
            scope.setContexts("IsDontKeepActivitiesEnabled", isDontKeepActivitiesEnabled())
        }
    }

    fun shouldBeDiscarded(
        event: SentryEvent,
        isDebug: Boolean,
        isSentryTrackingEnabled: Boolean,
        isFilteredException: (Throwable?) -> Boolean
    ): Boolean {
        val exception = event.throwable
        return isDebug
                || !isSentryTrackingEnabled
                || exception is NetworkException
                || exception is CancellationException
                || isFilteredException(exception)
    }
}
