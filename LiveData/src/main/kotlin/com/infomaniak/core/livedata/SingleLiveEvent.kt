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
package com.infomaniak.core.livedata

import android.util.Log
import androidx.annotation.MainThread
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Observer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Legacy-compatible lifecycle event holder: each explicit update is delivered to only one active
 * lifecycle-bound observer, and consumed events are not replayed after recreation.
 *
 * The value constructor does not emit an event. Inherited observeForever is not event-filtered.
 */
@Deprecated("Legacy migration only. Use a Flow-based event stream (e.g. Channel/SharedFlow) in new code.")
class SingleLiveEvent<T> : MutableLiveData<T> {
    private val pending = AtomicBoolean(false)
    private val observers = mutableMapOf<Observer<in T>, Observer<T>>()

    constructor() : super()
    constructor(value: T) : super(value)

    @MainThread
    override fun observe(
        owner: LifecycleOwner,
        observer: Observer<in T>,
    ) {
        if (owner.lifecycle.currentState == Lifecycle.State.DESTROYED) return
        if (hasActiveObservers()) Log.w(TAG, "Multiple observers registered but only one will be notified of changes.")
        val wrapper =
            observers.getOrPut(observer) {
                Observer { value -> if (pending.compareAndSet(true, false)) observer.onChanged(value) }
            }
        super.observe(owner, wrapper)
    }

    @MainThread
    override fun removeObserver(observer: Observer<in T>) {
        val wrapper = observers.remove(observer)
        if (wrapper != null) {
            super.removeObserver(wrapper)
        } else {
            // LiveData removes the wrapper itself when its lifecycle owner is destroyed.
            observers.entries
                .firstOrNull { it.value === observer }
                ?.key
                ?.let { observers.remove(it) }
            super.removeObserver(observer)
        }
    }

    @MainThread
    override fun setValue(value: T?) {
        pending.set(true)
        super.setValue(value)
    }

    /** Emits null; use a nullable event type when observing calls. */
    @MainThread
    fun call() {
        value = null
    }

    private companion object {
        const val TAG = "SingleLiveEvent"
    }
}
