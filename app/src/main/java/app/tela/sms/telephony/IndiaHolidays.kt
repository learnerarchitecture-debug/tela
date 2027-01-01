package app.tela.sms.telephony

import java.util.Calendar

/**
 * India's fixed-date national holidays, bundled on-device. Only fixed dates are
 * listed: movable festivals change every year and are never guessed. Used by
 * the opt-in "national holiday mode" quiet setting.
 */
object IndiaHolidays {

    /** One fixed-date national holiday. [month] is 0-based, like Calendar.MONTH. */
    data class NationalHoliday(
        val month: Int,
        val day: Int,
        val label: String,
    )

    val NATIONAL_HOLIDAYS: List<NationalHoliday> = listOf(
        NationalHoliday(Calendar.JANUARY, 26, "Republic Day"),
        NationalHoliday(Calendar.AUGUST, 15, "Independence Day"),
        NationalHoliday(Calendar.OCTOBER, 2, "Gandhi Jayanti"),
    )

    /** True when [epochMs] (device local time) falls on a fixed-date national holiday. */
    fun isNationalHoliday(epochMs: Long): Boolean =
        holidayAt(epochMs) != null

    /** The holiday at [epochMs], or null on any other day. */
    fun holidayAt(epochMs: Long): NationalHoliday? {
        val calendar = Calendar.getInstance().apply { timeInMillis = epochMs }
        val month = calendar.get(Calendar.MONTH)
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        return NATIONAL_HOLIDAYS.firstOrNull { it.month == month && it.day == day }
    }
}