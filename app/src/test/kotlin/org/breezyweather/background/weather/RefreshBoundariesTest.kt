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

package org.breezyweather.background.weather

import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Astro
import breezyweather.domain.weather.model.Daily
import breezyweather.domain.weather.model.Weather
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class RefreshBoundariesTest {
    private val zone = TimeZone.getTimeZone("Asia/Shanghai")
    private fun time(day: Int, hour: Int = 0, minute: Int = 0): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(2026, Calendar.NOVEMBER, day, hour, minute)
        }.timeInMillis

    private fun location() = Location(
        timeZone = zone,
        weather = Weather(
            dailyForecast = listOf(
                Daily(Date(time(28)), sun = Astro(Date(time(28, 6, 50)), Date(time(28, 17, 15)))),
                Daily(Date(time(29)), sun = Astro(Date(time(29, 6, 51)), Date(time(29, 17, 14))))
            )
        )
    )

    @Test
    fun nextBoundaryAdvancesFromSunriseToSunsetToMidnight() {
        val location = location()
        assertEquals(time(28, 6, 50), RefreshBoundaries.nextTime(location, time(28, 1)))
        assertEquals(time(28, 17, 15), RefreshBoundaries.nextTime(location, time(28, 6, 50)))
        assertEquals(time(29), RefreshBoundaries.nextTime(location, time(28, 17, 15)))
        assertEquals(time(29, 6, 51), RefreshBoundaries.nextTime(location, time(29)))
    }

    @Test
    fun staleOrMissingSunDoesNotScheduleYesterday() {
        val location = location()
        assertNull(RefreshBoundaries.todaySun(location, time(30, 8)))
        assertEquals(time(31), RefreshBoundaries.nextTime(location, time(30, 8)))
        assertEquals(time(29), RefreshBoundaries.nextTime(location.copy(weather = null), time(28, 8)))
    }

    @Test
    fun midnightFollowsLocationTimeZoneAcrossDaylightSaving() {
        val dstZone = TimeZone.getTimeZone("America/New_York")
        val start = Calendar.getInstance(dstZone).apply {
            clear()
            set(2026, Calendar.MARCH, 8)
        }.timeInMillis
        assertEquals(start + 23 * 60 * 60 * 1000L, RefreshBoundaries.nextTime(Location(timeZone = dstZone), start))
    }
}
