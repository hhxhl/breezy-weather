/*
 * This file is part of Breezy Weather.
 *
 * Breezy Weather is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as published by the
 * Free Software Foundation, version 3 of the License.
 *
 * Breezy Weather is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser
 * General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Breezy Weather. If not, see <https://www.gnu.org/licenses/>.
 */

package org.breezyweather.remoteviews.presenters

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import breezyweather.domain.location.model.Location
import org.breezyweather.R
import org.breezyweather.background.receiver.NotificationReceiver
import org.breezyweather.background.receiver.widget.WidgetSplitForecastProvider
import org.breezyweather.common.extensions.formatMeasure
import org.breezyweather.common.extensions.getFormattedMediumDayAndMonth
import org.breezyweather.common.extensions.getHour
import org.breezyweather.common.extensions.getWeek
import org.breezyweather.common.options.NotificationTextColor
import org.breezyweather.common.source.PollenIndexSource
import org.breezyweather.domain.location.model.getPlace
import org.breezyweather.domain.location.model.isDaylight
import org.breezyweather.domain.settings.ConfigStore
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.weather.model.getWeek
import org.breezyweather.domain.weather.model.isToday
import org.breezyweather.remoteviews.Widgets
import org.breezyweather.ui.theme.resource.ResourceHelper
import org.breezyweather.ui.theme.resource.ResourcesProviderFactory
import org.breezyweather.unit.formatting.UnitWidth
import java.util.Date

object SplitForecastWidgetIMP : AbstractRemoteViewsPresenter() {
    private const val APPEARANCE_INITIALIZED_KEY = "split_forecast_appearance_initialized"

    /** The previous version saved 'none' / 'light' without exposing color settings.
     *  Preserve the original Material You card when upgrading those widgets.
     */
    fun ensureAppearanceDefaults(context: Context) {
        val store = ConfigStore(context, context.getString(R.string.sp_widget_split_forecast_setting))
        if (!store.getBoolean(APPEARANCE_INITIALIZED_KEY, false)) {
            store.edit()
                .putString(context.getString(R.string.key_card_style), "auto")
                .putString(context.getString(R.string.key_text_color), "auto")
                .putBoolean(APPEARANCE_INITIALIZED_KEY, true)
                .apply()
        }
    }

    fun isInUse(context: Context): Boolean = AppWidgetManager.getInstance(context)
        .getAppWidgetIds(ComponentName(context, WidgetSplitForecastProvider::class.java)).isNotEmpty()

    fun updateWidgetView(context: Context, location: Location?, pollenIndexSource: PollenIndexSource?) {
        ensureAppearanceDefaults(context)
        val config = getWidgetConfig(context, context.getString(R.string.sp_widget_split_forecast_setting))
        AppWidgetManager.getInstance(context).updateAppWidget(
            ComponentName(context, WidgetSplitForecastProvider::class.java),
            getRemoteViews(
                context, location, config.cardStyle, config.cardAlpha, config.textColor, config.textSize,
                config.hideSubtitle, config.subtitleData, pollenIndexSource
            )
        )
    }

    /** All split-widget rendering lives here; the Material You presenter is untouched. */
    fun getRemoteViews(
        context: Context,
        location: Location?,
        cardStyle: String?,
        cardAlpha: Int,
        textColor: String?,
        textSize: Int,
        hideSubtitle: Boolean,
        subtitleData: String?,
        pollenIndexSource: PollenIndexSource?,
    ): RemoteViews {
        // This widget follows Android's actual theme, independently of Breezy Weather's
        // location-based theme setting. Keep explicit card/text color choices unchanged.
        val style = cardStyle ?: "auto"
        val textSetting = textColor ?: "auto"
        val iconColor = when {
            textSetting == "dark" || (textSetting == "auto" && style == "light") -> NotificationTextColor.DARK
            textSetting == "light" || (textSetting == "auto" && style == "dark") -> NotificationTextColor.LIGHT
            else -> NotificationTextColor.GREY
        }
        val views = buildForecastViews(context, location, iconColor)
        val cardId = R.id.widget_split_forecast_card
        views.setViewVisibility(cardId, if (style == "none") View.GONE else View.VISIBLE)
        if (style != "none") {
            views.setImageViewResource(
                cardId,
                when (style) {
                    "light" -> R.drawable.split_widget_background_light
                    "dark" -> R.drawable.split_widget_background_dark
                    else -> R.drawable.split_widget_background
                }
            )
        }
        // Keep alpha on the independent background view so replacing its drawable
        // cannot reset the configured opacity. Reset the old image alpha on reapply.
        views.setInt(cardId, "setImageAlpha", 255)
        views.setFloat(cardId, "setAlpha", cardAlpha.coerceIn(0, 100) / 100f)

        applyAppearance(context, views, style, textSetting, textSize)
        applyAirQuality(views, context, location, pollenIndexSource)

        if (location != null) {
            val date = Date()
            views.setTextViewText(
                R.id.widget_split_forecast_date,
                date.getFormattedMediumDayAndMonth(location, context) + " " + date.getWeek(location, context)
            )
            views.setTextViewText(
                R.id.widget_split_forecast_subtitle,
                DayWeekWidgetIMP.getTimeText(
                    context, location, "split", subtitleData,
                    SettingsManager.getInstance(context).getTemperatureUnit(context), pollenIndexSource
                )
            )
        }
        views.setViewVisibility(
            R.id.widget_split_forecast_subtitle, if (hideSubtitle) View.GONE else View.VISIBLE
        )

        // Bind clicks even before the first weather download. Clear the old root
        // and subtitle listeners in case the launcher reapplies an existing widget.
        views.setOnClickPendingIntent(android.R.id.background, null)
        views.setOnClickPendingIntent(R.id.widget_split_forecast_subtitle, null)
        views.setOnClickPendingIntent(
            R.id.widget_split_forecast_refresh_area,
            NotificationReceiver.refreshSplitForecastPendingBroadcast(context)
        )
        views.setOnClickPendingIntent(
            R.id.widget_split_forecast_calendar_area,
            getCalendarPendingIntent(context, Widgets.SPLIT_FORECAST_PENDING_INTENT_CODE_CALENDAR)
        )
        views.setOnClickPendingIntent(
            R.id.widget_split_forecast_weather_area,
            getWeatherPendingIntent(context, location, Widgets.SPLIT_FORECAST_PENDING_INTENT_CODE_WEATHER)
        )
        return views
    }

    private fun applyAirQuality(
        views: RemoteViews,
        context: Context,
        location: Location?,
        pollenIndexSource: PollenIndexSource?,
    ) {
        // Use DayWeek's existing AQI display formatting; don't duplicate its calculation.
        val aqi = location?.takeIf { it.weather?.current?.airQuality?.isIndexValid == true }?.let {
            DayWeekWidgetIMP.getTimeText(
                context, it, "split", "aqi",
                SettingsManager.getInstance(context).getTemperatureUnit(context), pollenIndexSource
            )
        }
        if (aqi.isNullOrBlank()) {
            views.setViewVisibility(R.id.widget_split_forecast_air_quality, View.GONE)
        } else {
            views.setTextViewText(
                R.id.widget_split_forecast_air_quality,
                "AQI " + aqi
            )
            views.setViewVisibility(R.id.widget_split_forecast_air_quality, View.VISIBLE)
        }
    }

    private fun applyAppearance(
        context: Context,
        views: RemoteViews,
        style: String,
        textSetting: String,
        textSize: Int,
    ) {
        val (primary, secondary) = when {
            textSetting == "dark" || (textSetting == "auto" && style == "light") ->
                R.color.split_widget_fixed_dark_text to R.color.split_widget_fixed_dark_secondary
            textSetting == "light" || (textSetting == "auto" && style == "dark") ->
                R.color.split_widget_fixed_light_text to R.color.split_widget_fixed_light_secondary
            else -> R.color.split_widget_text to R.color.split_widget_secondary
        }
        fun setTextColor(id: Int, color: Int) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // The launcher resolves system colors and night resources on application.
                views.setColorStateList(id, "setTextColor", color)
            } else {
                // Keep the legacy fallback isolated from the Android 12+ resource path.
                val configuration = Configuration(context.resources.configuration).apply {
                    uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                        (Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK)
                }
                views.setTextColor(id, ContextCompat.getColor(context.createConfigurationContext(configuration), color))
            }
        }
        val primaryIds = intArrayOf(
            R.id.widget_material_you_forecast_currentTemperature,
            R.id.widget_material_you_forecast_weatherText,
            R.id.widget_split_forecast_air_quality,
            R.id.widget_material_you_forecast_hour_1, R.id.widget_material_you_forecast_hour_2,
            R.id.widget_material_you_forecast_hour_3, R.id.widget_material_you_forecast_hour_4,
            R.id.widget_material_you_forecast_hour_5,
            R.id.widget_material_you_forecast_hourlyTemperature_1,
            R.id.widget_material_you_forecast_hourlyTemperature_2,
            R.id.widget_material_you_forecast_hourlyTemperature_3,
            R.id.widget_material_you_forecast_hourlyTemperature_4,
            R.id.widget_material_you_forecast_hourlyTemperature_5,
            R.id.widget_material_you_forecast_week_1, R.id.widget_material_you_forecast_week_2,
            R.id.widget_material_you_forecast_week_3, R.id.widget_material_you_forecast_week_4,
            R.id.widget_material_you_forecast_week_5,
            R.id.widget_material_you_forecast_dayTemperature_1,
            R.id.widget_material_you_forecast_dayTemperature_2,
            R.id.widget_material_you_forecast_dayTemperature_3,
            R.id.widget_material_you_forecast_dayTemperature_4,
            R.id.widget_material_you_forecast_dayTemperature_5,
            R.id.widget_split_forecast_temp_separator_1, R.id.widget_split_forecast_temp_separator_2,
            R.id.widget_split_forecast_temp_separator_3, R.id.widget_split_forecast_temp_separator_4,
            R.id.widget_split_forecast_temp_separator_5
        )
        primaryIds.forEach { setTextColor(it, primary) }
        val accent = when {
            primary == R.color.split_widget_fixed_dark_text -> R.color.split_widget_accent_light
            primary == R.color.split_widget_fixed_light_text -> R.color.split_widget_accent_dark
            else -> R.color.split_widget_accent
        }
        setTextColor(R.id.widget_material_you_forecast_city, accent)
        val secondaryIds = intArrayOf(
            R.id.widget_split_forecast_date,
            R.id.widget_split_forecast_subtitle,
            R.id.widget_material_you_forecast_nightTemperature_1,
            R.id.widget_material_you_forecast_nightTemperature_2,
            R.id.widget_material_you_forecast_nightTemperature_3,
            R.id.widget_material_you_forecast_nightTemperature_4,
            R.id.widget_material_you_forecast_nightTemperature_5
        )
        secondaryIds.forEach { setTextColor(it, secondary) }

        // Reuse Breezy Weather's original widget-wide text size percentage.
        // Keep the current large temperature on its XML AutoSize (20-36sp) so it
        // can shrink to fit narrow columns and negative temperatures.
        val scale = textSize.coerceIn(50, 250) / 100f
        fun scaleText(id: Int, size: Int) {
            val value = TypedValue()
            context.resources.getValue(size, value, true)
            views.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, TypedValue.complexToFloat(value.data) * scale)
        }
        scaleText(R.id.widget_material_you_forecast_city, R.dimen.split_widget_text_large)
        scaleText(R.id.widget_material_you_forecast_weatherText, R.dimen.split_widget_text_medium)
        scaleText(R.id.widget_split_forecast_air_quality, R.dimen.split_widget_text_medium)
        scaleText(R.id.widget_split_forecast_date, R.dimen.split_widget_text_medium)
        scaleText(R.id.widget_split_forecast_subtitle, R.dimen.split_widget_text_medium)

        val labelIds = intArrayOf(
            R.id.widget_material_you_forecast_hour_1,
            R.id.widget_material_you_forecast_hour_2,
            R.id.widget_material_you_forecast_hour_3,
            R.id.widget_material_you_forecast_hour_4,
            R.id.widget_material_you_forecast_hour_5,
            R.id.widget_material_you_forecast_week_1,
            R.id.widget_material_you_forecast_week_2,
            R.id.widget_material_you_forecast_week_3,
            R.id.widget_material_you_forecast_week_4,
            R.id.widget_material_you_forecast_week_5
        )
        labelIds.forEach { scaleText(it, R.dimen.split_widget_text_medium) }
        val hourlyTemperatures = intArrayOf(
            R.id.widget_material_you_forecast_hourlyTemperature_1,
            R.id.widget_material_you_forecast_hourlyTemperature_2,
            R.id.widget_material_you_forecast_hourlyTemperature_3,
            R.id.widget_material_you_forecast_hourlyTemperature_4,
            R.id.widget_material_you_forecast_hourlyTemperature_5
        )
        hourlyTemperatures.forEach { scaleText(it, R.dimen.split_widget_text_large) }
        val dailyTemperatures = intArrayOf(
            R.id.widget_material_you_forecast_dayTemperature_1,
            R.id.widget_material_you_forecast_dayTemperature_2,
            R.id.widget_material_you_forecast_dayTemperature_3,
            R.id.widget_material_you_forecast_dayTemperature_4,
            R.id.widget_material_you_forecast_dayTemperature_5,
            R.id.widget_material_you_forecast_nightTemperature_1,
            R.id.widget_material_you_forecast_nightTemperature_2,
            R.id.widget_material_you_forecast_nightTemperature_3,
            R.id.widget_material_you_forecast_nightTemperature_4,
            R.id.widget_material_you_forecast_nightTemperature_5,
            R.id.widget_split_forecast_temp_separator_1,
            R.id.widget_split_forecast_temp_separator_2,
            R.id.widget_split_forecast_temp_separator_3,
            R.id.widget_split_forecast_temp_separator_4,
            R.id.widget_split_forecast_temp_separator_5
        )
        dailyTemperatures.forEach { scaleText(it, R.dimen.split_widget_text_small) }
    }

    private fun buildForecastViews(
        context: Context,
        location: Location?,
        iconColor: NotificationTextColor,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_split_forecast)
        val weather = location?.weather ?: return views
        val dayTime = location.isDaylight
        val provider = ResourcesProviderFactory.newInstance
        val settings = SettingsManager.getInstance(context)
        val temperatureUnit = settings.getTemperatureUnit(context)
        val monochrome = settings.isWidgetUsingMonochromeIcons

        // Match the main screen: mark locations provided by device positioning only.
        views.setTextViewText(
            R.id.widget_material_you_forecast_city,
            (if (location.isCurrentPosition) "⊙ " else "") + location.getPlace(context)
        )

        weather.current?.weatherCode?.let {
            views.setViewVisibility(R.id.widget_material_you_forecast_currentIcon, View.VISIBLE)
            views.setImageViewUri(
                R.id.widget_material_you_forecast_currentIcon,
                ResourceHelper.getWidgetNotificationIconUri(provider, it, dayTime, monochrome, iconColor)
            )
        } ?: views.setViewVisibility(R.id.widget_material_you_forecast_currentIcon, View.INVISIBLE)

        views.setTextViewText(
            R.id.widget_material_you_forecast_currentTemperature,
            weather.current?.temperature?.temperature?.formatMeasure(
                context, temperatureUnit, valueWidth = UnitWidth.NARROW, unitWidth = UnitWidth.NARROW
            )
        )
        views.setTextViewText(R.id.widget_material_you_forecast_weatherText, weather.current?.weatherText)

        val hours = arrayOf(
            intArrayOf(R.id.widget_material_you_forecast_hour_1, R.id.widget_material_you_forecast_hourlyIcon_1, R.id.widget_material_you_forecast_hourlyTemperature_1),
            intArrayOf(R.id.widget_material_you_forecast_hour_2, R.id.widget_material_you_forecast_hourlyIcon_2, R.id.widget_material_you_forecast_hourlyTemperature_2),
            intArrayOf(R.id.widget_material_you_forecast_hour_3, R.id.widget_material_you_forecast_hourlyIcon_3, R.id.widget_material_you_forecast_hourlyTemperature_3),
            intArrayOf(R.id.widget_material_you_forecast_hour_4, R.id.widget_material_you_forecast_hourlyIcon_4, R.id.widget_material_you_forecast_hourlyTemperature_4),
            intArrayOf(R.id.widget_material_you_forecast_hour_5, R.id.widget_material_you_forecast_hourlyIcon_5, R.id.widget_material_you_forecast_hourlyTemperature_5)
        )
        hours.forEachIndexed { i, ids ->
            // Same five 2-hour increments as the previous split widget.
            val hourly = weather.nextHourlyForecast.getOrNull(i * 2)
            views.setTextViewText(ids[0], hourly?.date?.getHour(location, context))
            hourly?.weatherCode?.let {
                views.setViewVisibility(ids[1], View.VISIBLE)
                views.setImageViewUri(
                    ids[1],
                    ResourceHelper.getWidgetNotificationIconUri(
                        provider, it, hourly?.isDaylight ?: dayTime, monochrome, iconColor
                    )
                )
            } ?: views.setViewVisibility(ids[1], View.INVISIBLE)
            views.setTextViewText(
                ids[2],
                hourly?.temperature?.temperature?.formatMeasure(
                    context, temperatureUnit, valueWidth = UnitWidth.NARROW, unitWidth = UnitWidth.NARROW
                )
            )
        }

        val days = arrayOf(
            intArrayOf(R.id.widget_material_you_forecast_week_1, R.id.widget_material_you_forecast_dayIcon_1, R.id.widget_material_you_forecast_dayTemperature_1, R.id.widget_material_you_forecast_nightTemperature_1),
            intArrayOf(R.id.widget_material_you_forecast_week_2, R.id.widget_material_you_forecast_dayIcon_2, R.id.widget_material_you_forecast_dayTemperature_2, R.id.widget_material_you_forecast_nightTemperature_2),
            intArrayOf(R.id.widget_material_you_forecast_week_3, R.id.widget_material_you_forecast_dayIcon_3, R.id.widget_material_you_forecast_dayTemperature_3, R.id.widget_material_you_forecast_nightTemperature_3),
            intArrayOf(R.id.widget_material_you_forecast_week_4, R.id.widget_material_you_forecast_dayIcon_4, R.id.widget_material_you_forecast_dayTemperature_4, R.id.widget_material_you_forecast_nightTemperature_4),
            intArrayOf(R.id.widget_material_you_forecast_week_5, R.id.widget_material_you_forecast_dayIcon_5, R.id.widget_material_you_forecast_dayTemperature_5, R.id.widget_material_you_forecast_nightTemperature_5)
        )
        val useDayIcon = AbstractRemoteViewsPresenter.isWeekIconDaytime(
            settings.widgetWeekIconMode, dayTime
        )
        days.forEachIndexed { i, ids ->
            val daily = weather.dailyForecastStartingToday.getOrNull(i)
            views.setTextViewText(
                ids[0],
                daily?.let {
                    if (it.isToday(location)) context.getString(R.string.daily_today_short)
                    else it.getWeek(location, context)
                }
            )
            (if (useDayIcon) daily?.day?.weatherCode else daily?.night?.weatherCode)?.let {
                views.setViewVisibility(ids[1], View.VISIBLE)
                views.setImageViewUri(
                    ids[1], ResourceHelper.getWidgetNotificationIconUri(
                        provider, it, useDayIcon, monochrome, iconColor
                    )
                )
            } ?: views.setViewVisibility(ids[1], View.INVISIBLE)
            views.setTextViewText(
                ids[2],
                daily?.day?.temperature?.temperature?.formatMeasure(
                    context, temperatureUnit, valueWidth = UnitWidth.NARROW, unitWidth = UnitWidth.NARROW
                )
            )
            views.setTextViewText(
                ids[3],
                daily?.night?.temperature?.temperature?.formatMeasure(
                    context, temperatureUnit, valueWidth = UnitWidth.NARROW, unitWidth = UnitWidth.NARROW
                )
            )
        }

        return views
    }
}
