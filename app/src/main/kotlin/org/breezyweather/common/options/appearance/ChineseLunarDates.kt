package org.breezyweather.common.options.appearance

import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.TimeZone

/**
 * Calendar-date data from Hong Kong Observatory via DATA.GOV.HK.
 * Same version 1 month table as Etar-Calendar; see docs/lunisolar-data.md.
 * No Android-specific date API is needed (supports API 24).
 */
internal object ChineseLunarDates {
    const val MILLIS_PER_DAY = 86_400_000L
    const val VERSION = 1
    private const val ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-_"
    // (month - 1)*4 + leap*2 + (month length - 29).
    // Initial partial month starts in 1900; the last is covered only through 2100-12-31.
    private const val MONTHS =
        "ej058CHKPSXbfi149CGLOTWbfj058DGILOSXbej158DGKPSWbfi158DHKOTWbej059CFGLOTWbej058DGLPSXafi148DHKPSXbej" +
        "0568DGLOTXbej058CHKPSXbfi149CGLMOTXafj149CGLOSXbej158DGKPSWbej158DGJKPSWbej149DGLOTWbei158DGLPSXafi1" +
        "469CHLOTXafi148DGLOTXafj058CHKORTWbfj058CHKOTWbfj149CGLOSXafj149DGILOSXafj059CHKPSWbej059CHLOTWbei14" +
        "9CFHKPTWbej049CHKPTWbfi148DGLOTWbfj0568DGKPSXbfj058CHKOTWbfj059CGLMOTWbfi158DGLOSXafi159CHKPSWbej059" +
        "CHJKPSXaej058DHKPSXbej049CHKPTWbfi148BCGLPSXbfi148DGKPSXbfi158CHKORSXbej158CHKOTWbej158DGLOSXafi158D" +
        "HKNOSXafi149DGLOTWbej058DGLPSXafi149CFGLOTXafj049CGLOTXbej148DGKPSXbej1568DGKPSXafj149CHKOTWbej149DG" +
        "LOQTWbej059CHLOSXafi149DGLOTWbej058DGJKPTWbej058CHLOTXafi149CGLOTXafj058BCGLOTWbfj058DGKPSXafj149CHK" +
        "OTUXafi159CHKOTWbej059CHKPSXafi149CHLMPSXafi149CHKPTWbej058CHKPTWbfi149CEHKPSXbfi149CGLOTWbfj058DGKP" +
        "SWbfi159ADGKPSWbfi158DHKOTWbej058DHKPQTWbej058DGLPSXafi148DGLPSXbej058CHILOTXbej058CHKPSXbej149CGLOS" +
        "Xbej158DEGLOSXbej158DGKPSWbej158DGLOTUWbej149DGLOTWbei149DGLPSXafi148DGLNOTXafi148DGLOTXafj058CHKOTX" +
        "afj149CEHKOTWbfj149CGLOSXafj149DGKPSWbcfj059CHKPSWbej059CHLOTWbei149CHLMPTWbei149CHKPTWbfi148DGLOTWb" +
        "fj058CHIKPSXbfj058CHKOTWbfj059CGLOSXafj059ADGLOSXafi159CHKPSWbej059CHKPTUWbej058DHKPSXbei149CHKPTWbf" +
        "i148DGILPSXbej148DGKPSXbfi158CHKOTWbfi158DEHKOTWbej158DGLOSXafi158DHKPSWbej0569DGLOTWbej058DGLPSXafi" +
        "149CHKPQTXafj049CGLOTXbej148DGKPSXbej158CHIKPSXafj149CHKOTWbej149DGLOSXafi149DEHKPSXafi149CHLOTWbej0" +
        "58DGLOTXYbej058CHKPTXafi149CGLOTXafj058DGKNOTWbfj058DGKPSXafj149CHKOTWafj059DEHKOTWbej059CHKPSXafi14" +
        "9CHLOTWbej0568DHKPTWbej058CHKPTWbfi149CGLMPSXbfi149CGLOSXbfi158DGKPSWbfi159CHIKPSWbfi158DGLOTWafj058" +
        "DHKPSXafi059ADGLPSXafi148DGLPSXbej058CHKPSXbfgj058CHKPSXbej149CGLOSXbej158DGKNOSXafj158DGKPSWbej158D" +
        "GLOTWafi158DHILOTWbei149DGLOTXafi058DGLPSXbej0568DGLOTXafj058CHKOTXafj149CGLOQTWbfj149CGLOSXafj149CH" +
        "KPSWbej149DGJKPSWbej059CHLOTWafi149CHLOTXafi058BCHKPTWbfi148DGKPTWbfj058CHKOTUXbfj058CHKOTWbfj059CGL" +
        "OSXafj059CHKNOSXafi159CHKPSWbej059CHKPSXafi149CFGLPSXbei149CHKPSXbfi148DGKPSXbfi158ADGKPSXbfi158CHKO" +
        "TWbfi158DGLOQTWbej158DGLOSXafi158DHKPSWbej058DHILOTWbej058DGLPSXafi149CGLPSXbej058DEGLOTXbej058DGKPS" +
        "Xbej149CHKOTUXafj149CHKOTWbej149DGLOSXafi149DGLMPSXafi149CHLOTWbej058DGLOTXafi149CEHKPTXafi149CGLOTX" +
        "afj058DGKPSXafj149ADGKPSWbfj059CHKOTWafj059DGKPQTWafj059CHKPSXafi149CHLOTWbej058CHJKPTWbej058CHKPTWb" +
        "fi149CGLOTWbfj058DEGLOSXbfi158DGKOTWbfi159CHKOTUWbfi158DGLOTWafi158DHKPSXafi059CHKNPSXafi058DGLPSXbe" +
        "j058CHKPSXbfi149CEHKOTXbej149CGKPSXbej158DGKOTWbej1569DGKPSWbej158DGLOTWafi"
    private val firstDay = epochDay(1901, 1, 1)
    private val lastDay = epochDay(2100, 12, 31)
    private val starts = LongArray(MONTHS.length).also { result ->
        var start = epochDay(1900, 12, 22)
        MONTHS.forEachIndexed { index, char ->
            result[index] = start
            start += 29 + (ALPHABET.indexOf(char) and 1)
        }
    }

    data class LunarDay(val month: Int, val day: Int, val leap: Boolean)

    fun epochDay(year: Int, month: Int, day: Int): Long =
        GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day)
        }.timeInMillis / MILLIS_PER_DAY

    fun civilDay(date: Date, zone: TimeZone): Long {
        val calendar = GregorianCalendar(zone).apply { time = date }
        return epochDay(calendar[Calendar.YEAR], calendar[Calendar.MONTH] + 1, calendar[Calendar.DAY_OF_MONTH])
    }

    fun lookup(day: Long): LunarDay? {
        if (day !in firstDay..lastDay) return null
        val found = starts.binarySearch(day)
        val index = if (found >= 0) found else -found - 2
        val code = ALPHABET.indexOf(MONTHS[index])
        return LunarDay(code / 4 + 1, (day - starts[index] + 1).toInt(), (code and 2) != 0)
    }

    // Only used when the ICU formatter cannot represent the correct lunar
    // fields at the requested instant. MMMd contains no year, so a verified
    // representative date with the same fields can preserve CLDR formatting.
    fun representativeDays(value: LunarDay): Sequence<Long> = sequence {
        MONTHS.forEachIndexed { index, char ->
            val code = ALPHABET.indexOf(char)
            if (code / 4 + 1 == value.month && ((code and 2) != 0) == value.leap &&
                value.day <= 29 + (code and 1)
            ) {
                val day = starts[index] + value.day - 1
                if (day in firstDay..lastDay) yield(day)
            }
        }
    }
}
