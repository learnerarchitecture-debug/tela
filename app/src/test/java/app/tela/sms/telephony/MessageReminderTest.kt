package app.tela.sms.telephony

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class MessageReminderTest {

    private lateinit var previousLocale: Locale
    private val utc = ZoneId.of("UTC")

    @Before
    fun setUp() {
        previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @After
    fun tearDown() {
        Locale.setDefault(previousLocale)
    }

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, utc).toInstant().toEpochMilli()

    @Test
    fun `json round trip keeps all reminder fields`() {
        val reminders = listOf(
            MessageReminder(
                id = "r1",
                threadId = 42L,
                label = "Follow up on payment",
                remindAtEpochMs = 1_800_000_000_000L,
            ),
            MessageReminder(
                id = "r2",
                threadId = 7L,
                label = "Call back",
                remindAtEpochMs = 1_800_000_100_000L,
                snoozedUntilEpochMs = 1_800_000_200_000L,
                notifiedAtEpochMs = 1_800_000_150_000L,
            ),
        )
        val decoded = MessageReminderJson.decode(MessageReminderJson.encode(reminders))
        assertEquals(reminders, decoded)
    }

    @Test
    fun `json decode accepts older records without notifiedAt`() {
        val raw = """[{"id":"old","threadId":9,"label":"Ping back","remindAt":1766000000000}]"""
        val decoded = MessageReminderJson.decode(raw)
        assertEquals(1, decoded.size)
        assertEquals("old", decoded[0].id)
        assertEquals(9L, decoded[0].threadId)
        assertEquals("Ping back", decoded[0].label)
        assertEquals(1766000000000L, decoded[0].remindAtEpochMs)
        assertNull(decoded[0].snoozedUntilEpochMs)
        assertNull(decoded[0].notifiedAtEpochMs)
        assertTrue(decoded[0].isPending)
        assertFalse(decoded[0].isNotified)
    }

    @Test
    fun `json decode is defensive about bad input`() {
        assertTrue(MessageReminderJson.decode(null).isEmpty())
        assertTrue(MessageReminderJson.decode("").isEmpty())
        assertTrue(MessageReminderJson.decode("not json").isEmpty())
        assertTrue(MessageReminderJson.decode("[1, 2, 3]").isEmpty())
        assertTrue(MessageReminderJson.decode("""[{"id":"  ","label":"x","remindAt":1}]""").isEmpty())

        val defaults = MessageReminderJson.decode(
            """[{"id":"blank","threadId":1,"label":"   ","remindAt":123,"notifiedAt":null}]""",
        )
        assertEquals("Message reminder", defaults[0].label)
        assertNull(defaults[0].notifiedAtEpochMs)
        assertTrue(defaults[0].isPending)
    }

    @Test
    fun `reminder flags reflect pending due notified and snoozed state`() {
        val now = System.currentTimeMillis()
        val future = MessageReminder("a", 1L, "Later", now + 60_000L)
        assertTrue(future.isPending)
        assertFalse(future.isNotified)
        assertFalse(future.isDue)
        assertFalse(future.isSnoozed)

        val due = MessageReminder("b", 1L, "Now", now - 60_000L)
        assertTrue(due.isPending)
        assertTrue(due.isDue)
        assertFalse(due.isNotified)

        val notified = MessageReminder(
            id = "c",
            threadId = 1L,
            label = "Done",
            remindAtEpochMs = now - 120_000L,
            notifiedAtEpochMs = now - 60_000L,
        )
        assertTrue(notified.isNotified)
        assertFalse(notified.isPending)
        assertFalse(notified.isDue)

        val snoozed = MessageReminder(
            id = "d",
            threadId = 1L,
            label = "Snoozed",
            remindAtEpochMs = now + 10 * 60_000L,
            snoozedUntilEpochMs = now + 10 * 60_000L,
        )
        assertTrue(snoozed.isSnoozed)

        val pastSnooze = MessageReminder(
            id = "e",
            threadId = 1L,
            label = "Old snooze",
            remindAtEpochMs = now - 60_000L,
            snoozedUntilEpochMs = now - 60_000L,
        )
        assertFalse(pastSnooze.isSnoozed)
        assertTrue(pastSnooze.isDue)
    }

    @Test
    fun `presets produce expected times`() {
        val now = at(2026, 12, 25, 20, 0)
        val hour = 60L * 60L * 1000L
        val day = 24L * hour

        assertEquals(now + hour, ReminderScheduler.timeFor(ReminderPreset.IN_1_HOUR, now, utc))
        assertEquals(now + 3 * hour, ReminderScheduler.timeFor(ReminderPreset.IN_3_HOURS, now, utc))
        assertEquals(now + 3 * day, ReminderScheduler.timeFor(ReminderPreset.IN_3_DAYS, now, utc))
        assertEquals(now + 7 * day, ReminderScheduler.timeFor(ReminderPreset.IN_1_WEEK, now, utc))
        assertEquals(
            at(2026, 12, 26, 9, 0),
            ReminderScheduler.timeFor(ReminderPreset.TOMORROW_MORNING, now, utc),
        )

        val earlyMorning = at(2026, 12, 25, 1, 30)
        assertEquals(
            at(2026, 12, 26, 9, 0),
            ReminderScheduler.timeFor(ReminderPreset.TOMORROW_MORNING, earlyMorning, utc),
        )
        assertEquals(5, ReminderPreset.entries.size)
    }

    @Test
    fun `formatTime labels today tomorrow yesterday and dates`() {
        val now = at(2026, 12, 25, 12, 0)
        assertEquals("Today, 9:05 AM", ReminderScheduler.formatTime(at(2026, 12, 25, 9, 5), now, utc))
        assertEquals("Tomorrow, 8:00 AM", ReminderScheduler.formatTime(at(2026, 12, 26, 8, 0), now, utc))
        assertEquals("Yesterday, 9:40 PM", ReminderScheduler.formatTime(at(2026, 12, 24, 21, 40), now, utc))
        assertEquals("10 Dec, 8:15 AM", ReminderScheduler.formatTime(at(2026, 12, 10, 8, 15), now, utc))
    }
}
