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

package org.breezyweather.background.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import breezyweather.data.location.LocationRepository
import breezyweather.data.weather.WeatherRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.breezyweather.background.weather.RefreshBoundaries
import org.breezyweather.background.weather.WeatherUpdateJob
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.sources.RefreshHelper
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes

/** Restores schedules and refreshes cached views at local day/night boundaries. */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var refreshHelper: RefreshHelper
    @Inject lateinit var locationRepository: LocationRepository
    @Inject lateinit var weatherRepository: WeatherRepository

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != ACTION_CHECK_SCHEDULE &&
            action != ACTION_REFRESH_BOUNDARY
        ) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WeatherUpdateJob.ensureTask(appContext)
                val first = locationRepository.getFirstLocation(withParameters = false)?.let {
                    it.copy(weather = weatherRepository.getWeatherByLocationId(it.formattedId))
                }
                // Schedule before doing any optional work, so a failed redraw cannot lose the next alarm.
                RefreshBoundaries.schedule(appContext, first)
                if (action != ACTION_CHECK_SCHEDULE) {
                    refreshHelper.updateWidgetIfNecessary(appContext)
                    refreshHelper.updateNotificationIfNecessary(appContext)
                    refreshHelper.updateWallpaperIfNecessary(listOfNotNull(first))
                }
                if (action == ACTION_REFRESH_BOUNDARY &&
                    first != null &&
                    SettingsManager.getInstance(appContext).updateInterval.interval != null &&
                    first.weather?.isValid(5.minutes) != true
                ) {
                    // Reuse the existing worker and cache rules. No duplicate running job.
                    WeatherUpdateJob.startBoundary(appContext)
                }
            } catch (e: Exception) {
                Log.w("RefreshBoundaries", "Could not restore or refresh background views", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val ACTION_CHECK_SCHEDULE = "org.breezyweather.action.CHECK_REFRESH_SCHEDULE"
        internal const val ACTION_REFRESH_BOUNDARY = "org.breezyweather.action.REFRESH_BOUNDARY"

        fun requestScheduleCheck(context: Context) {
            context.sendBroadcast(Intent(context, BootReceiver::class.java).setAction(ACTION_CHECK_SCHEDULE))
        }
    }
}
