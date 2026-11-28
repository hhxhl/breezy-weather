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

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Astro
import org.breezyweather.background.receiver.BootReceiver
import java.util.Calendar
import java.util.TimeZone

/** One wall-clock alarm shared by widgets and the live wallpaper. No exact alarm permission needed. */
object RefreshBoundaries {

    private const val REQUEST_CODE = 144

    private fun dayStart(zone: TimeZone, now: Long): Calendar =
        Calendar.getInstance(zone).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    fun todaySun(location: Location, now: Long): Astro? {
        val start = dayStart(location.timeZone, now)
        val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        return location.weather?.dailyForecast?.firstOrNull {
            it.date.time >= start.timeInMillis && it.date.time < end.timeInMillis
        }?.sun
    }

    /** Earliest future midnight, sunrise or sunset in the primary location's time zone. */
    fun nextTime(location: Location?, now: Long = System.currentTimeMillis()): Long {
        val midnight = dayStart(location?.timeZone ?: TimeZone.getDefault(), now).apply {
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        val sun = location?.let { todaySun(it, now) }
        return listOfNotNull(midnight, sun?.riseDate?.time, sun?.setDate?.time)
            .filter { it > now && it <= midnight }
            .minOrNull() ?: midnight
    }

    fun schedule(context: Context, location: Location?) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, BootReceiver::class.java).setAction(BootReceiver.ACTION_REFRESH_BOUNDARY)
        val pendingIntent = PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (location == null) {
            manager.cancel(pendingIntent)
            return
        }
        val next = nextTime(location)
        // Only one inexact alarm is outstanding; Android may defer delivery during idle.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pendingIntent)
        } else {
            manager.set(AlarmManager.RTC_WAKEUP, next, pendingIntent)
        }
    }
}
