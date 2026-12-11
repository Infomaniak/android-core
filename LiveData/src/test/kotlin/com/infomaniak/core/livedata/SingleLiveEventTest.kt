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
@file:Suppress("DEPRECATION")

package com.infomaniak.core.livedata

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.Observer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class SingleLiveEventTest {
    @Test
    fun `events wait for an active owner and are not replayed after recreation`() {
        val event = SingleLiveEvent<String>()
        val owner = TestOwner()
        val received = mutableListOf<String>()
        event.observe(owner) { received += it }

        event.value = "pending"
        assertTrue(received.isEmpty())
        owner.registry.currentState = Lifecycle.State.STARTED
        assertEquals(listOf("pending"), received)
        owner.registry.currentState = Lifecycle.State.DESTROYED

        val replacement = TestOwner().apply { registry.currentState = Lifecycle.State.STARTED }
        event.observe(replacement) { received += it }
        assertEquals(listOf("pending"), received)
        event.value = "new"
        assertEquals(listOf("pending", "new"), received)
    }

    @Test
    fun `only one lifecycle observer receives an explicit event and call emits null`() {
        val event = SingleLiveEvent<String?>()
        val owner = TestOwner().apply { registry.currentState = Lifecycle.State.STARTED }
        val received = mutableListOf<String?>()
        event.observe(owner) { received += it }
        event.observe(owner) { received += it }

        event.value = "once"
        event.call()

        assertEquals(listOf("once", null), received)
    }

    @Test
    fun `initial value is not an event`() {
        val event = SingleLiveEvent("initial")
        val owner = TestOwner().apply { registry.currentState = Lifecycle.State.STARTED }
        var delivered = false
        event.observe(owner) { delivered = true }

        assertEquals("initial", event.value)
        assertFalse(delivered)
        event.value = "explicit"
        assertTrue(delivered)
    }

    @Test
    fun `removing an observer stops it from consuming events`() {
        val event = SingleLiveEvent<String>()
        val owner = TestOwner().apply { registry.currentState = Lifecycle.State.STARTED }
        val removed = mutableListOf<String>()
        val remaining = mutableListOf<String>()
        val observer = Observer<String> { removed += it }
        event.observe(owner, observer)
        event.observe(owner) { remaining += it }

        event.removeObserver(observer)
        event.value = "remaining"

        assertTrue(removed.isEmpty())
        assertEquals(listOf("remaining"), remaining)
    }

    @Test
    fun `lifecycle cleanup and removeObservers allow the same observer to be registered again`() {
        val event = SingleLiveEvent<String>()
        val owner = TestOwner().apply { registry.currentState = Lifecycle.State.STARTED }
        val received = mutableListOf<String>()
        val observer = Observer<String> { received += it }
        event.observe(owner, observer)
        event.observe(owner, observer)
        event.value = "first"

        owner.registry.currentState = Lifecycle.State.DESTROYED
        assertFalse(event.hasObservers())
        val replacement = TestOwner().apply { registry.currentState = Lifecycle.State.STARTED }
        event.observe(replacement, observer)
        event.value = "second"
        event.removeObservers(replacement)
        assertFalse(event.hasObservers())
        event.value = "pending"
        event.observe(replacement, observer)

        assertEquals(listOf("first", "second", "pending"), received)
        event.removeObserver(observer)
        assertFalse(event.hasObservers())
    }

    private class TestOwner : LifecycleOwner {
        val registry = LifecycleRegistry(this).apply { currentState = Lifecycle.State.CREATED }
        override val lifecycle: Lifecycle get() = registry
    }
}
