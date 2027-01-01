package app.tela.sms.telephony

import app.tela.sms.data.Message
import app.tela.sms.data.TelaCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class ConversationDateGroupsTest {

    private fun message(id: String, timestamp: Long) = Message(
        id = id,
        body = "Hi",
        timeLabel = "10:00",
        isOutgoing = false,
        category = TelaCategory.PERSONAL,
        timestamp = timestamp,
    )

    @Test
    fun `empty input returns no groups`() {
        assertTrue(ConversationDateGroups.group(emptyList(), now = 1_800_000_000_000L, zone = ZoneOffset.UTC).isEmpty())
    }

    @Test
    fun `messages are grouped by calendar day in order with labels`() {
        val zone = ZoneOffset.UTC
        val day = 24L * 60L * 60L * 1000L
        val todayStart = java.time.LocalDate.of(2027, 1, 15).atStartOfDay(zone).toInstant().toEpochMilli()
        val now = todayStart + 12L * 60L * 60L * 1000L
        val messages = listOf(
            message("old-1", todayStart - 3 * day + 1000L),
            message("yesterday-1", todayStart - day + 1000L),
            message("today-1", todayStart + 1000L),
            message("today-2", todayStart + 2000L),
        )
        val groups = ConversationDateGroups.group(messages, now = now, zone = zone)
        assertEquals(3, groups.size)
        assertEquals(listOf("old-1"), groups[0].messages.map { it.id })
        assertTrue(groups[0].label.contains("2027"))
        assertEquals(listOf("yesterday-1"), groups[1].messages.map { it.id })
        assertEquals("YESTERDAY", groups[1].label)
        assertEquals(listOf("today-1", "today-2"), groups[2].messages.map { it.id })
        assertEquals("TODAY", groups[2].label)
    }

    @Test
    fun `empty timestamp messages group under messages label`() {
        val groups = ConversationDateGroups.group(listOf(message("a", 0L)), now = 1L, zone = ZoneOffset.UTC)
        assertEquals(1, groups.size)
        assertEquals("MESSAGES", groups.single().label)
        assertEquals(0L, groups.single().dayKey)
    }
}
