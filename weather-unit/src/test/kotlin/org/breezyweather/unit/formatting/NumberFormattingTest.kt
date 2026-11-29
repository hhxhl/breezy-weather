/*
 * This file is part of Breezy Weather.
 *
 * Breezy Weather is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as published by the
 * Free Software Foundation, version 3 of the License.
 *
 * Breezy Weather is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Breezy Weather. If not, see <https://www.gnu.org/licenses/>.
 */

package org.breezyweather.unit.formatting

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.util.Locale

/**
 * TODO: Add instrumented tests for NumberFormatter and NumberFormat
 * TODO: Thousand separator tests
 */
class NumberFormattingTest {
    @Test
    fun `Format with leading sign`() = runTest {
        7.3.format(
            decimals = 1,
            locale = Locale.Builder().setLanguage("en").setRegion("US").build(),
            showSign = true
        ) shouldBe "+7.3"
        (-7.3).format(
            decimals = 1,
            locale = Locale.Builder().setLanguage("en").setRegion("US").build(),
            showSign = true
        ) shouldBe "-7.3"
    }
}
