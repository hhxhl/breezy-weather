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
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.breezyweather.background.weather.RefreshBoundaries
import org.breezyweather.background.weather.WeatherUpdateJob
import org.breezyweather.sources.RefreshHelper
import javax.inject.Inject

/** Restores schedules and refreshes cached views at local day/night boundaries. */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var refreshHelper: RefreshHelper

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
                // Boundary alarms only redraw cached views. Do not enqueue any network work.
                if (action != ACTION_REFRESH_BOUNDARY) {
                    WeatherUpdateJob.ensureTask(appContext)
                }
                val locations = refreshHelper.loadBackgroundLocations(
                    appContext,
                    scheduleOnly = action == ACTION_CHECK_SCHEDULE
                )
                // Schedule before rendering, so a failed redraw cannot lose the next alarm.
                RefreshBoundaries.schedule(appContext, locations.firstOrNull())
                if (action != ACTION_CHECK_SCHEDULE) {
                    refreshHelper.updateWidgetIfNecessary(appContext, locations, scheduleBoundary = false)
                    refreshHelper.updateNotificationIfNecessary(appContext, locations)
                    refreshHelper.updateWallpaperIfNecessary(locations)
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
