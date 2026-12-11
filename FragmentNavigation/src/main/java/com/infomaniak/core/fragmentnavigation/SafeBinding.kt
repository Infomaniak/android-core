/*
 * Infomaniak Core - Android
 * Copyright (C) 2022-2026 Infomaniak Network SA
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
package com.infomaniak.core.fragmentnavigation

import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * A writable binding cleared when the Fragment's view is destroyed.
 * Assign it in onCreateView/onViewCreated before reading it; reads before assignment or after onDestroyView fail.
 *
 * Assignments made while no view is being created or alive (e.g. from a late asynchronous callback after
 * onDestroyView) are ignored, so a destroyed view cannot be retained again.
 */
fun <T> Fragment.safeBinding(): ReadWriteProperty<Fragment, T> =
    object : ReadWriteProperty<Fragment, T> {
        private var binding: T? = null

        init {
            // observeForever also catches views destroyed before the Fragment reaches STARTED.
            // Both the LiveData and this delegate belong to the Fragment, so this cannot leak it.
            viewLifecycleOwnerLiveData.observeForever { lifecycleOwner ->
                if (lifecycleOwner == null) binding = null
            }
        }

        override fun getValue(
            thisRef: Fragment,
            property: KProperty<*>,
        ): T =
            checkNotNull(binding) {
                "Binding ${property.name} is not initialized or has been cleared."
            }

        override fun setValue(
            thisRef: Fragment,
            property: KProperty<*>,
            value: T,
        ) {
            if (thisRef.hasCreatingOrAliveView()) binding = value
        }
    }

private fun Fragment.hasCreatingOrAliveView(): Boolean {
    // Published once onCreateView has returned a view; DESTROYED from onDestroyView onwards.
    viewLifecycleOwnerLiveData.value?.let { return it.lifecycle.currentState != Lifecycle.State.DESTROYED }
    // During onCreateView the owner exists but is not published yet; otherwise this throws.
    return try {
        viewLifecycleOwner
        true
    } catch (_: IllegalStateException) {
        false
    }
}
