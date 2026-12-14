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
package com.infomaniak.core.filetypes

import android.webkit.MimeTypeMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class FileTypeTest {

    @Before
    fun setUp() {
        shadowOf(MimeTypeMap.getSingleton()).addExtensionMimeTypeMapping("pdf", "application/pdf")
    }

    @Test
    fun `a name without an extension has no inferred MIME type`() {
        assertNull(FileType.guessMimeTypeFromFileName("pdf"))
        assertNull(FileType.guessMimeTypeFromFileName("/cache.v1/pdf"))
        assertNull(FileType.guessMimeTypeFromFileName("report."))
        assertEquals(FileType.UNKNOWN, FileType.guessFromFileName("pdf"))
    }

    @Test
    fun `MIME type is inferred from the last extension in the file name`() {
        assertEquals("application/pdf", FileType.guessMimeTypeFromFileName("/cache.v1/report.final.pdf"))
        assertEquals("application/pdf", FileType.guessMimeTypeFromFileName(".pdf"))
    }
}
