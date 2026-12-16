/*
 * Infomaniak Core - Android
 * Copyright (C) 2025 Infomaniak Network SA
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
package com.infomaniak.core.common.extensions

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.infomaniak.core.common.R

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun Context.hasPermissions(permissions: Array<String>): Boolean {
    return permissions.all { hasPermission(it) }
}

fun Context.hasPermission(permission: String): Boolean {
    return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
}

/**
 * Returns whether Android recommends showing a rationale for every permission, not whether a request can be launched.
 */
fun Activity.shouldShowPermissionRationaleForAll(permissions: Array<String>): Boolean {
    return permissions.all { ActivityCompat.shouldShowRequestPermissionRationale(this, it) }
}

fun Activity.openAppSettings() {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        addCategory(Intent.CATEGORY_DEFAULT)
        data = "package:$packageName".toUri()
    }
    startActivity(intent)
}

fun Activity.openAppNotificationSettings() {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    }
    startActivity(intent)
}

fun Context.openUrl(url: String) = openUrl(url, openInNewTask = false)

/**
 * Set [openInNewTask] to launch from a non-Activity context, or to retain Legacy's task behavior.
 */
fun Context.openUrl(
    url: String,
    openInNewTask: Boolean,
) {
    val intent =
        Intent(Intent.ACTION_VIEW, url.toUri()).apply {
            if (openInNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    safeStartActivity(intent, R.string.browserNotFound)
}

fun Context.openUrlInCustomTab(url: String) {
    CustomTabsIntent.Builder().build().launchUrl(this, url.toUri())
}

fun Context.safeStartActivity(
    intent: Intent,
    @StringRes title: Int = R.string.startActivityCantHandleAction,
    duration: Int = Toast.LENGTH_LONG
) {
    runCatching {
        startActivity(intent)
    }.onFailure {
        Toast.makeText(this, title, duration).show()
    }
}

/**
 * Historically, `market://` is only for the Google PlayStore, but F-Droid handles it too.
 */
fun Context.goToAppStore(appPackageName: String = packageName) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, "market://details?id=$appPackageName".toUri()))
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$appPackageName".toUri()))
    }
}

fun Context.isDontKeepActivitiesEnabled(): Boolean {
    return runCatching {
        Settings.Global.getInt(contentResolver, Settings.Global.ALWAYS_FINISH_ACTIVITIES, 0) != 0
    }.getOrElse {
        false
    }
}

fun Context.isNightModeEnabled(): Boolean {
    return resources.configuration.uiMode.and(Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
}
