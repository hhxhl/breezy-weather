/*
 * This file is part of Breezy Weather.
 *
 * Breezy Weather is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as published by the
 * Free Software Foundation, either version 3 of the License, or (at your
 * option) any later version.
 *
 * Breezy Weather is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Breezy Weather. If not, see <https://www.gnu.org/licenses/>.
 */

package org.breezyweather.domain.weather

import breezyweather.domain.weather.model.Alert
import breezyweather.domain.weather.model.Daily
import breezyweather.domain.weather.model.Hourly
import breezyweather.domain.weather.model.Weather
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class WeatherTimeTest {
    private fun time(zone: TimeZone, month: Int, day: Int, hour: Int = 0): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(2026, month, day, hour, 0)
        }.timeInMillis

    @Test
    fun todayChangesOnTheSameWeatherInstanceAtLocalMidnight() {
        val zone = TimeZone.getTimeZone("Asia/Shanghai")
        val first = time(zone, Calendar.NOVEMBER, 28)
        val second = time(zone, Calendar.NOVEMBER, 29)
        val weather = Weather(dailyForecast = listOf(Daily(Date(first)), Daily(Date(second))), timeZone = zone)
        assertEquals(0, weather.todayIndexAt(second - 1))
        assertEquals(1, weather.todayIndexAt(second))
        assertNull(weather.todayIndexAt(time(zone, Calendar.NOVEMBER, 30)))
    }

    @Test
    fun localDaySelectionHandlesDaylightSavingTransitions() {
        val zone = TimeZone.getTimeZone("America/New_York")
        for ((month, day) in listOf(Calendar.MARCH to 8, Calendar.NOVEMBER to 1)) {
            val first = time(zone, month, day)
            val second = time(zone, month, day + 1)
            val weather = Weather(dailyForecast = listOf(Daily(Date(first)), Daily(Date(second))), timeZone = zone)
            assertEquals(0, weather.todayIndexAt(second - 1))
            assertEquals(1, weather.todayIndexAt(second))
        }
    }

    @Test
    fun missingTodayDoesNotUseTomorrowAsToday() {
        val zone = TimeZone.getTimeZone("Asia/Tokyo")
        val tomorrow = time(zone, Calendar.NOVEMBER, 29)
        val weather = Weather(dailyForecast = listOf(Daily(Date(tomorrow))), timeZone = zone)
        assertNull(weather.todayIndexAt(time(zone, Calendar.NOVEMBER, 28, 12)))
    }

    @Test
    fun hourlyWindowAndAlertsAdvanceWithoutReplacingWeather() {
        val hour = 3_600_000L
        val now = 100 * hour
        val weather = Weather(
            hourlyForecast = listOf(Hourly(Date(now)), Hourly(Date(now + hour))),
            alertList = listOf(Alert("warning", Date(now), Date(now + hour), color = 0))
        )
        assertEquals(2, weather.nextHourlyForecastAt(now).size)
        assertEquals(1, weather.nextHourlyForecastAt(now + hour + 1).size)
        assertEquals(1, weather.currentAlertsAt(now).size)
        assertEquals(0, weather.currentAlertsAt(now + hour).size)
    }
}
