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

package breezyweather.data.location

import android.util.Log
import breezyweather.data.DatabaseHandler
import breezyweather.domain.location.model.Location

class LocationRepository(
    private val handler: DatabaseHandler,
) {

    suspend fun getLocation(formattedId: String, withParameters: Boolean = true): Location? =
        handler.await(inTransaction = withParameters) {
            val location = locationsQueries.getLocationById(formattedId, LocationMapper::mapLocation)
                .executeAsOneOrNull()
            if (withParameters && location != null) attachParameters(listOf(location)).first() else location
        }

    suspend fun getFirstLocation(withParameters: Boolean = true): Location? =
        handler.await(inTransaction = withParameters) {
            val location = locationsQueries.getFirstLocation(LocationMapper::mapLocation).executeAsOneOrNull()
            if (withParameters && location != null) attachParameters(listOf(location)).first() else location
        }

    suspend fun getXLocations(limit: Int, withParameters: Boolean = true): List<Location> =
        handler.await(inTransaction = withParameters) {
            val locations = locationsQueries.getXLocations(limit.toLong(), LocationMapper::mapLocation).executeAsList()
            if (withParameters) attachParameters(locations) else locations
        }

    suspend fun getAllLocations(withParameters: Boolean = true): List<Location> =
        handler.await(inTransaction = withParameters) {
            val locations = locationsQueries.getAllLocations(LocationMapper::mapLocation).executeAsList()
            if (withParameters) attachParameters(locations) else locations
        }

    private suspend fun attachParameters(locations: List<Location>): List<Location> {
        if (locations.isEmpty()) return locations
        // Keep below SQLite's legacy bind parameter limit, including very large city lists.
        val parameters = locations.map { it.formattedId }.chunked(400).flatMap { ids ->
            handler.awaitList {
                location_parametersQueries.getLocationParametersByLocationIds(ids)
            }
        }.groupBy { it.location_formatted_id }.mapValues { (_, rows) ->
            rows.groupBy { it.source }.mapValues { (_, sourceRows) ->
                sourceRows.associate { it.parameter to it.value_ }
            }
        }
        return locations.map { it.copy(parameters = parameters[it.formattedId].orEmpty()) }
    }

    suspend fun addAll(locations: List<Location>): List<Location> {
        return try {
            handler.await(inTransaction = true) {
                // 1. Delete every location that was removed
                locationsQueries.deleteAllNonMatchingLocations(locations.map { it.formattedId })

                // 2. Insert/Replace locations
                locations.mapIndexed { index, location ->
                    locationsQueries.insert( // Will do a replace if formattedId already exists
                        formattedId = location.formattedId,
                        listOrder = index + 1L,
                        cityId = location.cityId,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        timezone = location.timeZone,
                        customName = location.customName,
                        country = location.country,
                        countryCode = location.countryCode,
                        admin1 = location.admin1,
                        admin1Code = location.admin1Code,
                        admin2 = location.admin2,
                        admin2Code = location.admin2Code,
                        admin3 = location.admin3,
                        admin3Code = location.admin3Code,
                        admin4 = location.admin4,
                        admin4Code = location.admin4Code,
                        city = location.city,
                        district = location.district,
                        weatherSource = location.forecastSource,
                        currentSource = location.currentSource,
                        airQualitySource = location.airQualitySource,
                        pollenSource = location.pollenSource,
                        minutelySource = location.minutelySource,
                        alertSource = location.alertSource,
                        normalsSource = location.normalsSource,
                        reverseGeocodingSource = location.reverseGeocodingSource,
                        currentPosition = location.isCurrentPosition,
                        needsGeocodeRefresh = location.needsGeocodeRefresh,
                        backgroundWeatherKind = null, // TODO: Deprecated
                        backgroundDayNightType = null // TODO: Deprecated
                    )

                    replaceParameters(location.formattedId, location.parameters)

                    location
                }
            }
        } catch (e: Exception) {
            Log.e("BreezyWeather", e.toString())
            emptyList()
        }
    }

    suspend fun insertParameters(locationFormattedId: String, locationParameters: Map<String, Map<String, String>>) {
        handler.await(inTransaction = true) {
            replaceParameters(locationFormattedId, locationParameters)
        }
    }

    /** The caller provides the complete parameter snapshot for this location. */
    private suspend fun replaceParameters(
        locationFormattedId: String,
        locationParameters: Map<String, Map<String, String>>,
    ) {
        handler.await {
            location_parametersQueries.deleteParametersForLocation(locationFormattedId)
            locationParameters.forEach { (source, parameters) ->
                parameters.forEach { (parameter, value) ->
                    location_parametersQueries.insert(locationFormattedId, source, parameter, value)
                }
            }
        }
    }

    suspend fun updateParameters(
        source: String,
        parameter: String,
        values: Map<String, String>,
    ) {
        handler.await {
            values.entries.forEach { (oldValue, newValue) ->
                location_parametersQueries.updateParameters(
                    source = source,
                    parameter = parameter,
                    oldValue = oldValue,
                    newValue = newValue
                )
            }
        }
    }

    suspend fun deleteParameters(
        source: String,
        parameter: String,
        values: List<String>,
    ) {
        handler.await {
            location_parametersQueries.deleteParameters(
                source,
                parameter,
                values
            )
        }
    }

    suspend fun update(location: Location, oldFormattedId: String? = null): Boolean {
        return try {
            handler.await(inTransaction = true) {
                if (oldFormattedId != null && oldFormattedId != location.formattedId) {
                    locationsQueries.updateFormattedId(
                        oldFormattedId = oldFormattedId,
                        newFormattedId = location.formattedId
                    )
                }
                locationsQueries.update(
                    formattedId = location.formattedId,
                    cityId = location.cityId,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    timezone = location.timeZone,
                    customName = location.customName,
                    country = location.country,
                    countryCode = location.countryCode,
                    admin1 = location.admin1,
                    admin1Code = location.admin1Code,
                    admin2 = location.admin2,
                    admin2Code = location.admin2Code,
                    admin3 = location.admin3,
                    admin3Code = location.admin3Code,
                    admin4 = location.admin4,
                    admin4Code = location.admin4Code,
                    city = location.city,
                    district = location.district,
                    weatherSource = location.forecastSource,
                    currentSource = location.currentSource,
                    airQualitySource = location.airQualitySource,
                    pollenSource = location.pollenSource,
                    minutelySource = location.minutelySource,
                    alertSource = location.alertSource,
                    normalsSource = location.normalsSource,
                    reverseGeocodingSource = location.reverseGeocodingSource,
                    currentPosition = location.isCurrentPosition,
                    needsGeocodeRefresh = location.needsGeocodeRefresh,
                    backgroundWeatherKind = null, // TODO: Deprecated
                    backgroundDayNightType = null // TODO: Deprecated
                )
            }
            true
        } catch (e: Exception) {
            Log.e("BreezyWeather", e.toString())
            false
        }
    }

    suspend fun delete(formattedId: String) {
        handler.await {
            locationsQueries.deleteLocation(formattedId)
        }
    }

    suspend fun deleteAll() {
        handler.await {
            locationsQueries.deleteAll()
        }
    }
}
