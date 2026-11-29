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

package breezyweather.domain.weather.model

import breezyweather.domain.weather.reference.Month
import breezyweather.domain.weather.wrappers.AirQualityWrapper
import breezyweather.domain.weather.wrappers.DailyWrapper
import breezyweather.domain.weather.wrappers.HourlyWrapper
import breezyweather.domain.weather.wrappers.PollenWrapper
import breezyweather.domain.weather.wrappers.WeatherWrapper
import org.breezyweather.unit.precipitation.Precipitation.Companion.micrometers
import java.io.Serializable
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

data class Weather(
    val base: Base = Base(),
    val current: Current? = null,
    val dailyForecast: List<Daily> = emptyList(),
    val hourlyForecast: List<Hourly> = emptyList(),
    val minutelyForecast: List<Minutely> = emptyList(),
    val alertList: List<Alert> = emptyList(),
    val normals: Map<Month, Normals> = emptyMap(),
    val timeZone: TimeZone? = null,
) : Serializable {

    // These views depend on wall-clock time, not the age of this Weather instance.
    fun nextHourlyForecastAt(now: Long, full: Boolean = false): List<Hourly> =
        hourlyForecast.filter {
            it.date.time >= now - 1.hours.inWholeMilliseconds &&
                (full || it.date.time < now + 24.hours.inWholeMilliseconds)
        }

    val nextHourlyForecast: List<Hourly>
        get() = nextHourlyForecastAt(System.currentTimeMillis())

    val fullNextHourlyForecast: List<Hourly>
        get() = nextHourlyForecastAt(System.currentTimeMillis(), full = true)

    private fun dayStart(now: Long, zone: TimeZone): Calendar =
        Calendar.getInstance(zone).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    fun todayIndexAt(now: Long): Int? {
        val zone = timeZone
        val index = if (zone != null) {
            val start = dayStart(now, zone)
            val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
            dailyForecast.indexOfFirst { it.date.time >= start.timeInMillis && it.date.time < end.timeInMillis }
        } else {
            // Standalone models without location metadata retain the previous date convention.
            dailyForecast.indexOfFirst { it.date.time > now - 1.days.inWholeMilliseconds }
        }
        return index.takeIf { it >= 0 }
    }

    val todayIndex: Int?
        get() = todayIndexAt(System.currentTimeMillis())

    val today: Daily?
        get() = todayIndex?.let { dailyForecast.getOrNull(it) }

    val tomorrow: Daily?
        get() {
            val now = System.currentTimeMillis()
            val zone = timeZone
            if (zone == null) return dailyForecast.firstOrNull { it.date.time > now }
            val start = dayStart(now, zone).apply { add(Calendar.DAY_OF_YEAR, 1) }
            val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
            return dailyForecast.firstOrNull {
                it.date.time >= start.timeInMillis && it.date.time < end.timeInMillis
            }
        }

    val dailyForecastStartingToday: List<Daily>
        get() {
            val zone = timeZone
            if (zone == null) return todayIndex?.let { dailyForecast.subList(it, dailyForecast.size) }.orEmpty()
            val start = dayStart(System.currentTimeMillis(), zone).timeInMillis
            return dailyForecast.filter { it.date.time >= start }
        }

    fun isValid(pollingIntervalHours: Duration?): Boolean {
        val updateTime = base.refreshTime?.time ?: 0
        val currentTime = System.currentTimeMillis()
        return pollingIntervalHours == null ||
            (currentTime >= updateTime && currentTime - updateTime < pollingIntervalHours.inWholeMilliseconds)
    }

    fun currentAlertsAt(now: Long): List<Alert> =
        alertList.filter {
            (it.startDate == null || now >= it.startDate.time) &&
                (it.endDate == null || now < it.endDate.time)
        }

    val currentAlertList: List<Alert>
        get() = currentAlertsAt(System.currentTimeMillis())

    val minutelyForecastBy5Minutes: List<Minutely>
        get() {
            return if (minutelyForecast.any { it.minuteInterval != 5 }) {
                val newMinutelyList = mutableListOf<Minutely>()

                if (minutelyForecast.any { it.minuteInterval == 1 }) {
                    // Let’s assume 1-minute by 1-minute forecast are always 1-minute all along
                    for (i in minutelyForecast.indices step 5) {
                        newMinutelyList.add(
                            minutelyForecast[i].copy(
                                precipitationIntensity = doubleArrayOf(
                                    minutelyForecast[i].precipitationIntensity?.inMicrometers ?: 0.0,
                                    minutelyForecast.getOrNull(i + 1)?.precipitationIntensity?.inMicrometers ?: 0.0,
                                    minutelyForecast.getOrNull(i + 2)?.precipitationIntensity?.inMicrometers ?: 0.0,
                                    minutelyForecast.getOrNull(i + 3)?.precipitationIntensity?.inMicrometers ?: 0.0,
                                    minutelyForecast.getOrNull(i + 4)?.precipitationIntensity?.inMicrometers ?: 0.0
                                ).average().micrometers,
                                minuteInterval = 5
                            )
                        )
                    }
                } else {
                    // Let’s assume the other cases are divisible by 5
                    for (i in minutelyForecast.indices) {
                        if (minutelyForecast[i].minuteInterval == 5) {
                            newMinutelyList.add(minutelyForecast[i])
                        } else {
                            for (j in 0..<minutelyForecast[i].minuteInterval.div(5)) {
                                newMinutelyList.add(
                                    minutelyForecast[i].copy(
                                        date = Date(
                                            minutelyForecast[i].date.time + (j.times(5)).minutes.inWholeMilliseconds
                                        ),
                                        minuteInterval = 5
                                    )
                                )
                            }
                        }
                    }
                }
                return newMinutelyList
            } else {
                minutelyForecast
            }
        }

    fun toWeatherWrapper() = WeatherWrapper(
        current = this.current?.toCurrentWrapper(),
        dailyForecast = this.dailyForecast.map { it.toDailyWrapper() },
        hourlyForecast = this.hourlyForecast.map { it.toHourlyWrapper() },
        minutelyForecast = this.minutelyForecast,
        alertList = this.alertList,
        normals = this.normals
    )

    fun toDailyWrapperList(startDate: Date): List<DailyWrapper> {
        return this.dailyForecast
            .filter { it.date >= startDate }
            .map { it.toDailyWrapper() }
    }

    fun toHourlyWrapperList(startDate: Date): List<HourlyWrapper> {
        return this.hourlyForecast
            .filter { it.date >= startDate }
            .map { it.toHourlyWrapper() }
    }

    fun toAirQualityWrapperList(startDate: Date): AirQualityWrapper? {
        val hourlyAirQuality = hourlyForecast.filter { it.date >= startDate && it.airQuality?.isValid == true }
        val dailyAirQuality = dailyForecast.filter { it.date >= startDate && it.airQuality?.isValid == true }
        val currentAirQuality = current?.airQuality
        if (hourlyAirQuality.isEmpty() && dailyAirQuality.isEmpty()) return null

        return AirQualityWrapper(
            current = currentAirQuality,
            dailyForecast = dailyAirQuality.associate { it.date to it.airQuality!! },
            hourlyForecast = hourlyAirQuality.associate { it.date to it.airQuality!! }
        )
    }

    fun toPollenWrapperList(startDate: Date): PollenWrapper? {
        val dailyPollen = dailyForecast.filter { it.date >= startDate && it.pollen?.isValid == true }
        if (dailyPollen.isEmpty()) return null

        return PollenWrapper(
            dailyForecast = dailyPollen.associate { it.date to it.pollen!! }
        )
    }

    fun toMinutelyWrapper(): List<Minutely>? {
        val now = Date()
        return minutelyForecast
            .filter { it.date >= now }
            .let { if (it.size > 3) it else null }
    }

    fun toAlertsWrapper(): List<Alert> {
        val now = Date()
        return alertList.filter {
            it.endDate == null || it.endDate.time > now.time
        }
    }
}
