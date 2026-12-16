/*
 * Infomaniak Core - Android
 * Copyright (C) 2022-2024 Infomaniak Network SA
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
import android.graphics.drawable.Drawable
import android.view.View
import androidx.core.view.children
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.roundToInt

/**
 * Draws horizontal dividers over a vertically laid-out [RecyclerView], without reserving layout space.
 *
 * Each divider spans the parent's padded width and starts at the child's top minus its top margin,
 * adjusted by its rounded vertical translation. All attached children at the smallest [View.getY]
 * are skipped without calling [shouldIgnoreView]; for the remaining children, a divider is omitted
 * only if [shouldIgnoreView] returns `true`. A null predicate applies no additional filtering.
 *
 * @param divider Drawable whose intrinsic height determines the divider height.
 */
class DividerItemDecorator(
    private val divider: Drawable,
    private val shouldIgnoreView: ((View) -> Boolean)? = null,
) : RecyclerView.ItemDecoration() {

    override fun onDrawOver(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        if (parent.childCount == 0) return

        val firstChildY = parent.children.minOf { it.y }
        val dividerLeft = parent.paddingLeft
        val dividerRight = parent.width - parent.paddingRight

        // Child iteration order does not necessarily match visual order.
        parent.children.forEach { child ->
            if (child.y == firstChildY || shouldIgnoreView?.invoke(child) == true) return@forEach

            val yTranslation = child.translationY.roundToInt()
            val dividerTop = child.top - (child.layoutParams as RecyclerView.LayoutParams).topMargin + yTranslation
            val dividerBottom = dividerTop + divider.intrinsicHeight
            divider.setBounds(dividerLeft, dividerTop, dividerRight, dividerBottom)
            divider.draw(canvas)
        }
    }
}
