package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageSelectionTest {

    private val now = 1_800_000_000_000L
    private val day = 24L * 60L * 60L * 1000L

    private fun message(
        id: String,
        body: String = "Hello",
        outgoing: Boolean = false,
        category: TelaCategory = TelaCategory.PERSONAL,
        timestamp: Long = now,
        isMms: Boolean = false,
        attachments: List<MessageAttachment> = emptyList(),
    ) = Message(
        id = id,
        body = body,
        timeLabel = "10:00",
        isOutgoing = outgoing,
        category = category,
        timestamp = timestamp,
        isMms = isMms,
        attachments = attachments,
    )

    private val messages = listOf(
        message("sms-1", "Your OTP is 482913", category = TelaCategory.OTP, timestamp = now - day),
        message("sms-2", "Hello, click https://example.com", timestamp = now - 10 * day),
        message("sms-3", "Sent reply", outgoing = true, timestamp = now - 40 * day),
        message(
            "mms-4",
            "Photo",
            isMms = true,
            timestamp = now - 2 * day,
            attachments = listOf(
                MessageAttachment(partId = 1, contentType = "image/jpeg"),
                MessageAttachment(partId = 2, contentType = "image/png"),
            ),
        ),
    )

    @Test
    fun `select all returns every id`() {
        assertEquals(setOf("sms-1", "sms-2", "sms-3", "mms-4"), MessageSelection.selectAll(messages))
    }

    @Test
    fun `from sender selects only incoming messages`() {
        assertEquals(setOf("sms-1", "sms-2", "mms-4"), MessageSelection.fromSender(messages))
    }

    @Test
    fun `category and type selection`() {
        assertEquals(setOf("sms-1"), MessageSelection.byCategory(messages, TelaCategory.OTP))
        assertEquals(setOf("sms-1"), MessageSelection.byType(messages, SelectionType.OTP))
        assertEquals(setOf("sms-2"), MessageSelection.byType(messages, SelectionType.LINKS))
        assertEquals(setOf("mms-4"), MessageSelection.byType(messages, SelectionType.MMS))
        assertEquals(setOf("sms-1", "sms-2", "sms-3"), MessageSelection.byType(messages, SelectionType.SMS))
        assertEquals(setOf("mms-4"), MessageSelection.byType(messages, SelectionType.ATTACHMENTS))
    }

    @Test
    fun `date range selection respects rolling windows`() {
        assertEquals(
            setOf("sms-1", "mms-4"),
            MessageSelection.byDateRange(messages, SelectionDateRange.LAST_7_DAYS, now),
        )
        assertEquals(
            setOf("sms-1", "sms-2", "mms-4"),
            MessageSelection.byDateRange(messages, SelectionDateRange.LAST_30_DAYS, now),
        )
        assertEquals(
            setOf("sms-3"),
            MessageSelection.byDateRange(messages, SelectionDateRange.OLDER_THAN_30_DAYS, now),
        )
    }

    @Test
    fun `selection summary counts sms mms attachments and stars`() {
        val selected = messages
        val summary = summarizeSelection(selected, starredIds = setOf("sms-1", "mms-4"))
        assertEquals(3, summary.smsCount)
        assertEquals(1, summary.mmsCount)
        assertEquals(2, summary.attachmentCount)
        assertEquals(2, summary.starredCount)
        assertEquals(3, summary.incomingCount)
        assertEquals(1, summary.outgoingCount)
        assertEquals(4, summary.total)

        val note = permanentDeleteNote(summary)
        assertTrue(note.contains("3 SMS and 1 MMS"))
        assertTrue(note.contains("2 MMS attachment parts"))
        assertTrue(note.contains("2 saved stars"))
        assertTrue(note.contains("cannot be undone"))
    }
}
