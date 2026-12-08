package org.breezyweather.common.options.appearance

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class ChineseLunarDatesTest {
    private fun day(y: Int, m: Int, d: Int) = ChineseLunarDates.epochDay(y, m, d)

    @Test
    fun authoritativeDates() {
        ChineseLunarDates.lookup(day(1901, 1, 1)) shouldBe ChineseLunarDates.LunarDay(11, 11, false)
        ChineseLunarDates.lookup(day(2025, 7, 25)) shouldBe ChineseLunarDates.LunarDay(6, 1, true)
        ChineseLunarDates.lookup(day(2027, 2, 5)) shouldBe ChineseLunarDates.LunarDay(12, 29, false)
        ChineseLunarDates.lookup(day(2027, 2, 6)) shouldBe ChineseLunarDates.LunarDay(1, 1, false)
        ChineseLunarDates.lookup(day(2030, 2, 2)) shouldBe ChineseLunarDates.LunarDay(12, 30, false)
        ChineseLunarDates.lookup(day(2030, 2, 3)) shouldBe ChineseLunarDates.LunarDay(1, 1, false)
        ChineseLunarDates.lookup(day(2033, 12, 22)) shouldBe ChineseLunarDates.LunarDay(11, 1, true)
        ChineseLunarDates.lookup(day(2100, 12, 31)) shouldBe ChineseLunarDates.LunarDay(12, 1, false)
        ChineseLunarDates.lookup(day(1900, 12, 31)) shouldBe null
        ChineseLunarDates.lookup(day(2101, 1, 1)) shouldBe null
    }

    @Test
    fun traditionalChineseMonthNames() {
        val simplified = Locale.SIMPLIFIED_CHINESE
        val traditional = Locale.TRADITIONAL_CHINESE
        val winter = requireNotNull(ChineseLunarDates.lookup(day(1901, 1, 1)))
        val yearEnd = requireNotNull(ChineseLunarDates.lookup(day(2027, 2, 5)))
        val leapWinter = requireNotNull(ChineseLunarDates.lookup(day(2033, 12, 22)))
        ChineseLunarFormatter.formatFields(winter, simplified) shouldBe "冬月十一"
        ChineseLunarFormatter.formatFields(yearEnd, simplified) shouldBe "腊月廿九"
        ChineseLunarFormatter.formatFields(yearEnd, traditional) shouldBe "臘月廿九"
        ChineseLunarFormatter.formatFields(leapWinter, simplified) shouldBe "闰冬月初一"
        ChineseLunarFormatter.formatFields(leapWinter, traditional) shouldBe "閏冬月初一"
        ChineseLunarFormatter.formatFields(ChineseLunarDates.LunarDay(2, 1, false), simplified) shouldBe "二月初一"
        ChineseLunarFormatter.formatFields(yearEnd, Locale.ENGLISH) shouldBe "十二月廿九"
    }

    @Test
    fun locationCivilDate() {
        val instant = Date(day(2027, 2, 6) * ChineseLunarDates.MILLIS_PER_DAY)
        ChineseLunarDates.civilDay(instant, TimeZone.getTimeZone("Asia/Shanghai")) shouldBe day(2027, 2, 6)
        ChineseLunarDates.civilDay(instant, TimeZone.getTimeZone("America/Phoenix")) shouldBe day(2027, 2, 5)
    }

    @Test
    fun allDaysAreConsecutive() {
        val range = day(1901, 1, 1)..day(2100, 12, 31)
        var previous: ChineseLunarDates.LunarDay? = null
        var count = 0
        for (d in range) {
            val current = requireNotNull(ChineseLunarDates.lookup(d))
            (current.day in 1..30) shouldBe true
            previous?.let {
                if (current.day == 1) {
                    (it.day in 29..30) shouldBe true
                    current.month shouldBe (if (current.leap) it.month else it.month % 12 + 1)
                } else {
                    current.month shouldBe it.month
                    current.leap shouldBe it.leap
                    current.day shouldBe it.day + 1
                }
            }
            previous = current
            count++
        }
        count shouldBe 73049
    }
}
