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
package com.infomaniak.core.legacy.views

import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class DividerItemDecoratorTest {

    @Test
    @Suppress("DEPRECATION")
    fun `legacy decorator uses the supplied drawable and ignore predicate`() {
        val parent = RecyclerView(RuntimeEnvironment.getApplication()).apply {
            layoutManager = LinearLayoutManager(context)
            layout(0, 0, 100, 100)
        }
        fun addChild(top: Int) = View(parent.context).also {
            parent.addView(it, RecyclerView.LayoutParams(20, 10))
            it.layout(0, top, 20, top + 10)
        }
        addChild(top = 0)
        val ignored = addChild(top = 20)
        addChild(top = 40)
        val drawnBounds = mutableListOf<Rect>()
        val divider = object : ColorDrawable() {
            override fun getIntrinsicHeight(): Int = 3

            override fun draw(canvas: Canvas) {
                drawnBounds += Rect(bounds)
            }
        }

        DividerItemDecorator(divider) { it === ignored }.onDrawOver(Canvas(), parent, RecyclerView.State())

        assertEquals(listOf(Rect(0, 40, 100, 43)), drawnBounds)
    }
}
