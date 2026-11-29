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

import breezyweather.data.location.LocationRepository
import breezyweather.data.weather.WeatherRepository
import breezyweather.domain.location.model.Location

/** Load only the fields needed by background views, without a persistent in-memory cache. */
internal class BackgroundWeatherData(
    private val locationRepository: LocationRepository,
    private val weatherRepository: WeatherRepository,
) {
    suspend fun load(
        limit: Int,
        includeMinutely: Boolean = false,
        scheduleOnly: Boolean = false,
    ): List<Location> = locationRepository.getXLocations(limit, withParameters = false).mapIndexed { index, location ->
        location.copy(
            weather = weatherRepository.getWeatherByLocationId(
                location.formattedId,
                withDaily = true,
                withHourly = index == 0 && !scheduleOnly,
                withMinutely = index == 0 && includeMinutely,
                withAlerts = index == 0 && !scheduleOnly,
                withNormals = false
            )
        )
    }

    // External broadcast sources may require full forecasts and source parameters.
    suspend fun loadAll(): List<Location> = locationRepository.getAllLocations().map { location ->
        location.copy(weather = weatherRepository.getWeatherByLocationId(location.formattedId))
    }
}
