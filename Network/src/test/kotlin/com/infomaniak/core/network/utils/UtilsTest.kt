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
package com.infomaniak.core.network.utils

import android.os.LocaleList
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class UtilsTest {
    private lateinit var originalLocales: LocaleList
    private var originalLocaleIndex = 0

    @Before
    fun saveDefaultLocales() {
        originalLocales = LocaleList.getDefault()
        originalLocaleIndex = originalLocales.indexOf(Locale.getDefault())
    }

    @After
    fun restoreDefaultLocales() {
        setDefaultLocaleAtIndex(originalLocales, originalLocaleIndex)
    }

    @Test
    fun `skips unsupported locales and returns the first supported language without its region`() {
        LocaleList.setDefault(LocaleList.forLanguageTags("pt-BR,es-MX,fr-CH"))

        assertEquals("es", Utils.getDefaultAcceptedLanguage())
    }

    @Test
    fun `uses the adjusted locale order`() {
        setDefaultLocaleAtIndex(LocaleList.forLanguageTags("fr-CH,de-DE,it-IT"), 1)

        assertEquals("de", Utils.getDefaultAcceptedLanguage())
    }

    @Test
    fun `falls back to English when no preferred language is supported`() {
        LocaleList.setDefault(LocaleList.forLanguageTags("pt-BR,ja-JP"))

        assertEquals("en", Utils.getDefaultAcceptedLanguage())
    }

    private fun setDefaultLocaleAtIndex(locales: LocaleList, index: Int) {
        // The indexed overload is only available on the Robolectric runtime Android class.
        ReflectionHelpers.callStaticMethod<Unit>(
            LocaleList::class.java,
            "setDefault",
            ClassParameter.from(LocaleList::class.java, locales),
            ClassParameter.from(Int::class.javaPrimitiveType, index),
        )
    }
}
