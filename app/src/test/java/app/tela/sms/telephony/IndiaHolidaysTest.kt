package app.tela.sms.telephony

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class IndiaHolidaysTest {

    private fun at(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            set(year, month - 1, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun `the three fixed national holidays are detected`() {
        assertTrue(IndiaHolidays.isNationalHoliday(at(2027, 1, 26)))
        assertTrue(IndiaHolidays.isNationalHoliday(at(2027, 8, 15)))
        assertTrue(IndiaHolidays.isNationalHoliday(at(2027, 10, 2)))
    }

    @Test
    fun `ordinary days are not holidays`() {
        assertFalse(IndiaHolidays.isNationalHoliday(at(2027, 1, 25)))
        assertFalse(IndiaHolidays.isNationalHoliday(at(2027, 1, 27)))
        assertFalse(IndiaHolidays.isNationalHoliday(at(2027, 8, 14)))
        assertFalse(IndiaHolidays.isNationalHoliday(at(2027, 10, 3)))
        assertFalse(IndiaHolidays.isNationalHoliday(at(2027, 3, 14)))
    }

    @Test
    fun `holiday labels are returned for the holiday and null otherwise`() {
        assertEquals("Republic Day", IndiaHolidays.holidayAt(at(2027, 1, 26))?.label)
        assertEquals("Independence Day", IndiaHolidays.holidayAt(at(2027, 8, 15))?.label)
        assertEquals("Gandhi Jayanti", IndiaHolidays.holidayAt(at(2027, 10, 2))?.label)
        assertNull(IndiaHolidays.holidayAt(at(2027, 6, 15)))
    }

    @Test
    fun `the bundled list only contains fixed national holidays`() {
        assertEquals(3, IndiaHolidays.NATIONAL_HOLIDAYS.size)
        val monthsAndDays = IndiaHolidays.NATIONAL_HOLIDAYS.map { "${it.month}-${it.day}" }.toSet()
        assertEquals(setOf("0-26", "7-15", "9-2"), monthsAndDays)
        assertTrue(IndiaHolidays.NATIONAL_HOLIDAYS.all { it.label.isNotBlank() })
    }
}