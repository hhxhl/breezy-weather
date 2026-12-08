package org.breezyweather.common.options.appearance

import android.icu.text.SimpleDateFormat
import android.icu.util.Calendar
import android.icu.util.ChineseCalendar
import android.icu.util.TimeZone
import java.util.Date
import java.util.Locale

/**
 * Use authoritative lunar fields; retain ICU only for the existing MMMd
 * localized display. Never accept a formatted date with different lunar fields.
 */
internal object ChineseLunarFormatter {
    private val monthNames = arrayOf("正月", "二月", "三月", "四月", "五月", "六月", "七月", "八月", "九月", "十月", "十一月", "十二月")
    private val dayNames = arrayOf(
        "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
        "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
        "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十"
    )

    fun format(
        date: Date,
        zone: java.util.TimeZone,
        locale: Locale,
        formatter: SimpleDateFormat,
    ): String {
        val civilDay = ChineseLunarDates.civilDay(date, zone)
        val lunar = ChineseLunarDates.lookup(civilDay) ?: return formatter.format(date)
        // Use traditional Chinese month names regardless of ICU/CLDR version.
        if (locale.language == "zh" && lunar.month in 11..12) {
            return formatFields(lunar, locale)
        }
        val calendar = formatter.calendar
        if (calendar is ChineseCalendar) {
            fun matches(millis: Long): Boolean {
                calendar.timeInMillis = millis
                return calendar[Calendar.MONTH] + 1 == lunar.month &&
                    calendar[Calendar.DAY_OF_MONTH] == lunar.day &&
                    (calendar[ChineseCalendar.IS_LEAP_MONTH] != 0) == lunar.leap
            }
            if (matches(date.time)) return formatter.format(date)

            // Match the location's civil date, but avoid time-zone and
            // midnight ambiguities during ICU's formatting-only conversion.
            formatter.timeZone = TimeZone.getTimeZone("GMT+08:00")
            fun noon(day: Long): Long = day * ChineseLunarDates.MILLIS_PER_DAY + 14_400_000L
            for (offset in intArrayOf(0, -1, 1, -2, 2)) {
                val instant = noon(civilDay + offset)
                if (matches(instant)) return formatter.format(Date(instant))
            }
            for (candidate in ChineseLunarDates.representativeDays(lunar)) {
                val instant = noon(candidate)
                if (matches(instant)) return formatter.format(Date(instant))
            }
        }
        // Defensive fallback: never display an incorrect month/day even if
        // this ICU version cannot format the authoritative fields.
        return formatFields(lunar, locale)
    }

    internal fun formatFields(lunar: ChineseLunarDates.LunarDay, locale: Locale): String {
        val traditional = locale.script == "Hant" || locale.country in setOf("HK", "MO", "TW")
        val prefix = if (!lunar.leap) "" else if (traditional) "閏" else "闰"
        val month = if (locale.language == "zh") {
            when (lunar.month) {
                11 -> "冬月"
                12 -> if (traditional) "臘月" else "腊月"
                else -> monthNames[lunar.month - 1]
            }
        } else {
            monthNames[lunar.month - 1]
        }
        return prefix + month + dayNames[lunar.day - 1]
    }
}
