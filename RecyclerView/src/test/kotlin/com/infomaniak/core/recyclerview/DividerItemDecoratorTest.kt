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
package com.infomaniak.core.recyclerview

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
    fun `draws above translated children within padding and skips ignored and topmost views`() {
        val parent = createRecyclerView()
        val visible = parent.addChild(top = 40, translationY = 2.6f, topMargin = 4)
        parent.addChild(top = 10, translationY = -2f)
        val ignored = parent.addChild(top = 60)
        parent.addChild(top = 8)
        val divider = RecordingDivider()
        val checkedViews = mutableListOf<View>()
        val decorator = DividerItemDecorator(divider) { child ->
            checkedViews += child
            child === ignored
        }

        decorator.onDrawOver(Canvas(), parent, RecyclerView.State())

        assertEquals(listOf(visible, ignored), checkedViews)
        assertEquals(listOf(Rect(5, 39, 93, 42)), divider.drawnBounds)
    }

    @Test
    fun `draws two dividers for three children without an ignore predicate`() {
        val parent = createRecyclerView()
        parent.addChild(top = 10)
        parent.addChild(top = 30)
        parent.addChild(top = 50)
        val divider = RecordingDivider()

        DividerItemDecorator(divider).onDrawOver(Canvas(), parent, RecyclerView.State())

        assertEquals(listOf(Rect(5, 30, 93, 33), Rect(5, 50, 93, 53)), divider.drawnBounds)
    }

    @Test
    fun `does not draw for an empty RecyclerView or above its only child`() {
        val parent = createRecyclerView()
        val divider = RecordingDivider()
        val decorator = DividerItemDecorator(divider)
        val canvas = Canvas()
        val state = RecyclerView.State()

        decorator.onDrawOver(canvas, parent, state)
        parent.addChild(top = 10)
        decorator.onDrawOver(canvas, parent, state)

        assertEquals(emptyList<Rect>(), divider.drawnBounds)
    }

    private fun createRecyclerView() = RecyclerView(RuntimeEnvironment.getApplication()).apply {
        layoutManager = LinearLayoutManager(context)
        setPadding(5, 0, 7, 0)
        layout(0, 0, 100, 100)
    }

    private fun RecyclerView.addChild(top: Int, translationY: Float = 0f, topMargin: Int = 0) = View(context).also { child ->
        addView(child, RecyclerView.LayoutParams(20, 10).apply { this.topMargin = topMargin })
        child.layout(5, top, 25, top + 10)
        child.translationY = translationY
    }

    private class RecordingDivider : ColorDrawable() {
        val drawnBounds = mutableListOf<Rect>()

        override fun getIntrinsicHeight(): Int = 3

        override fun draw(canvas: Canvas) {
            drawnBounds += Rect(bounds)
        }
    }
}
