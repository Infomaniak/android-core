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

package com.infomaniak.core.fragmentnavigation

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavController
import androidx.navigation.NavGraph
import androidx.navigation.NavGraphNavigator
import androidx.navigation.NavOptions
import androidx.navigation.Navigation
import androidx.navigation.Navigator
import androidx.navigation.fragment.FragmentNavigator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class LegacyMigrationTest {
    @Test
    fun `legacy class override permits navigation from a different destination and forwards arguments`() {
        withFragment { fragment, navController ->
            val args = Bundle().apply { putString("message", "hello") }
            fragment.navigateWithLegacyCurrentClassName(TARGET, args, currentClassName = fragment.javaClass.name)

            assertEquals(TARGET, navController.currentDestination?.id)
            assertEquals("hello", navController.currentBackStackEntry?.arguments?.getString("message"))
        }
    }

    @Test
    fun `legacy null and mismatching override both block navigation from a different destination`() {
        withFragment { fragment, navController ->
            fragment.navigateWithLegacyCurrentClassName(TARGET)
            assertEquals(START, navController.currentDestination?.id)

            fragment.navigateWithLegacyCurrentClassName(TARGET, currentClassName = "another.Fragment")
            assertEquals(START, navController.currentDestination?.id)
        }
    }

    @Test
    fun `legacy null still allows navigation from the actual source`() {
        withFragment(sourceClassName = TestFragment::class.java.name) { fragment, navController ->
            fragment.navigateWithLegacyCurrentClassName(TARGET)
            assertEquals(TARGET, navController.currentDestination?.id)
        }
    }

    @Test
    fun `modern default remains guarded and substituteClassName still means expected destination`() {
        withFragment { fragment, navController ->
            fragment.safelyNavigate(TARGET)
            assertEquals(START, navController.currentDestination?.id)

            fragment.safelyNavigate(TARGET, substituteClassName = fragment.javaClass.name)
            assertEquals(START, navController.currentDestination?.id)

            fragment.safelyNavigate(TARGET, substituteClassName = "another.Fragment")
            assertEquals(TARGET, navController.currentDestination?.id)
        }
    }

    @Test
    fun `binding is cleared with the view and can be assigned for a recreated view`() {
        Robolectric.buildActivity(FragmentActivity::class.java).setup().use { controller ->
            val manager = controller.get().supportFragmentManager
            val fragment = TestFragment()
            assertThrows(IllegalStateException::class.java) { fragment.binding }
            manager.beginTransaction().add(android.R.id.content, fragment).commitNow()
            assertEquals("binding 1", fragment.binding)

            manager.beginTransaction().detach(fragment).commitNow()
            assertThrows(IllegalStateException::class.java) { fragment.binding }
            manager.beginTransaction().attach(fragment).commitNow()
            assertEquals("binding 2", fragment.binding)

            manager.beginTransaction().detach(fragment).commitNow()
            assertThrows(IllegalStateException::class.java) { fragment.binding }
        }
    }

    @Test
    fun `binding is cleared when the view is destroyed before the fragment is started`() {
        Robolectric.buildActivity(FragmentActivity::class.java).setup().use { controller ->
            controller.pause().stop()
            val manager = controller.get().supportFragmentManager
            val fragment = TestFragment()
            manager.beginTransaction().add(android.R.id.content, fragment).commitNowAllowingStateLoss()
            assertEquals("binding 1", fragment.binding)

            manager.beginTransaction().remove(fragment).commitNowAllowingStateLoss()
            assertThrows(IllegalStateException::class.java) { fragment.binding }
        }
    }

    @Test
    fun `late assignments after view destruction do not retain the destroyed view`() {
        Robolectric.buildActivity(FragmentActivity::class.java).setup().use { controller ->
            val manager = controller.get().supportFragmentManager
            val fragment = TestFragment()
            fragment.binding = "before view"
            assertThrows(IllegalStateException::class.java) { fragment.binding }

            manager.beginTransaction().add(android.R.id.content, fragment).commitNow()
            assertEquals("binding 1", fragment.binding)
            fragment.binding = "binding 1 updated"
            assertEquals("binding 1 updated", fragment.binding)

            fragment.assignDuringDestroyView = true
            manager.beginTransaction().detach(fragment).commitNow()
            assertThrows(IllegalStateException::class.java) { fragment.binding }
            fragment.binding = "late callback"
            assertThrows(IllegalStateException::class.java) { fragment.binding }

            fragment.assignDuringDestroyView = false
            manager.beginTransaction().attach(fragment).commitNow()
            assertEquals("binding 2", fragment.binding)
        }
    }

    private fun withFragment(
        sourceClassName: String = "another.Fragment",
        block: (TestFragment, NavController) -> Unit,
    ) {
        Robolectric.buildActivity(FragmentActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val fragment = TestFragment()
            activity.supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow()
            val navController = NavController(activity)
            val navigator = RecordingNavigator()
            navController.navigatorProvider.addNavigator(navigator)
            navController.graph =
                NavGraph(NavGraphNavigator(navController.navigatorProvider)).apply {
                    id = 100
                    addDestination(
                        navigator.createDestination().apply {
                            id = START
                            setClassName(sourceClassName)
                        },
                    )
                    addDestination(
                        navigator.createDestination().apply {
                            id = TARGET
                            setClassName("target.Fragment")
                        },
                    )
                    setStartDestination(START)
                }
            Navigation.setViewNavController(fragment.requireView(), navController)
            block(fragment, navController)
        }
    }

    class TestFragment : Fragment() {
        var binding: String by safeBinding()
        var assignDuringDestroyView = false
        private var viewCount = 0

        override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?,
        ): View {
            binding = "binding ${++viewCount}"
            return View(requireContext())
        }

        override fun onDestroyView() {
            super.onDestroyView()
            if (assignDuringDestroyView) binding = "assigned in onDestroyView"
        }
    }

    @Navigator.Name("recording")
    private class RecordingNavigator : Navigator<FragmentNavigator.Destination>() {
        override fun createDestination() = FragmentNavigator.Destination(this)

        override fun navigate(
            destination: FragmentNavigator.Destination,
            args: Bundle?,
            navOptions: NavOptions?,
            navigatorExtras: Extras?,
        ): FragmentNavigator.Destination = destination
    }

    private companion object {
        const val START = 1
        const val TARGET = 2
    }
}
