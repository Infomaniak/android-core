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

plugins {
    alias(core.plugins.infomaniak.android.library)
    alias(core.plugins.compose.compiler)
    alias(core.plugins.kotlin.serialization)
}

android {
    namespace = "com.infomaniak.core.webview"

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(core.compose.bom))
    implementation(core.activity.compose)
    implementation(core.appcompat)
    implementation(core.compose.foundation)
    implementation(core.kotlinx.serialization.json)

    testImplementation(core.junit)
    testImplementation(core.robolectric)
}
