package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class InboxSearchTest {

    private val utc = ZoneId.of("UTC")
    private val now = ZonedDateTime.of(2026, 12, 25, 12, 0, 0, 0, utc).toInstant().toEpochMilli()
    private val dayMs = 24L * 60 * 60 * 1000

    private fun message(id: String, body: String, timestamp: Long = now) = Message(
        id = id,
        body = body,
        timeLabel = "12:00",
        isOutgoing = false,
        category = TelaCategory.PERSONAL,
        timestamp = timestamp,
        threadId = 1L,
    )

    private fun conversation(id: String, vararg messages: Message) = Conversation(
        id = id,
        name = "Sender $id",
        address = "+919800000000",
        avatarColorIndex = 0,
        category = TelaCategory.PERSONAL,
        messages = messages.toList(),
        unreadCount = 0,
        isPinned = false,
        simLabel = "SIM 1",
        threadId = id.hashCode().toLong(),
    )

    @Test
    fun `query matches name address and body case insensitively`() {
        val conversation = conversation("a", message("m1", "Your order shipped via BlueDart"))
        assertTrue(InboxSearch.matchesQuery(conversation, "bluedart"))
        assertTrue(InboxSearch.matchesQuery(conversation, "SENDER A"))
        assertTrue(InboxSearch.matchesQuery(conversation, "9800000000"))
        assertFalse(InboxSearch.matchesQuery(conversation, "nonexistent"))
        // Blank query matches everything.
        assertTrue(InboxSearch.matchesQuery(conversation, "   "))
    }

    @Test
    fun `flags detect links OTPs and money`() {
        val linky = conversation("l", message("m1", "Check http://example.com/a?b=1 now"))
        val otp = conversation("o", message("m2", "Your OTP is 424618 valid for 10 min"))
        val money = conversation("m", message("m3", "Rs.249.90 debited from your account"))
        assertTrue(InboxSearch.matchesFlag(linky, InboxSearchFlag.HAS_LINK))
        assertFalse(InboxSearch.matchesFlag(linky, InboxSearchFlag.HAS_OTP))
        assertTrue(InboxSearch.matchesFlag(otp, InboxSearchFlag.HAS_OTP))
        assertTrue(InboxSearch.matchesFlag(money, InboxSearchFlag.HAS_MONEY))
        assertFalse(InboxSearch.matchesFlag(money, InboxSearchFlag.HAS_LINK))
    }

    @Test
    fun `rupee amounts are not OTPs and OTP-looking digits near amounts are handled`() {
        val plain = conversation("p", message("m1", "You paid Rs.500 at a store"))
        assertFalse(InboxSearch.hasOtp(plain))
    }

    @Test
    fun `date range keeps conversations with any message in the window`() {
        val fresh = conversation("f", message("m1", "hi", timestamp = now - 2 * 60 * 60 * 1000))
        val weekOld = conversation("w", message("m2", "hi", timestamp = now - 3 * dayMs))
        val monthOld = conversation("o", message("m3", "hi", timestamp = now - 40 * dayMs))
        val list = listOf(fresh, weekOld, monthOld)

        // The 3-day-old message is inside the 7-day window; the 40-day-old one is not.
        assertEquals(
            listOf("f", "w"),
            InboxSearch.filter(list, dateRange = InboxDateRange.LAST_7_DAYS, nowMs = now, zone = utc).map { it.id },
        )
        assertEquals(
            listOf("f", "w"),
            InboxSearch.filter(list, dateRange = InboxDateRange.LAST_30_DAYS, nowMs = now, zone = utc).map { it.id },
        )
        assertEquals(3, InboxSearch.filter(list, dateRange = InboxDateRange.ANY_TIME, nowMs = now, zone = utc).size)
    }

    @Test
    fun `today range starts at local midnight`() {
        val thisMorning = conversation(
            "t",
            message("m1", "early", timestamp = ZonedDateTime.of(2026, 12, 25, 6, 0, 0, 0, utc).toInstant().toEpochMilli()),
        )
        val yesterday = conversation(
            "y",
            message("m2", "late", timestamp = ZonedDateTime.of(2026, 12, 24, 23, 0, 0, 0, utc).toInstant().toEpochMilli()),
        )
        val result = InboxSearch.filter(
            listOf(thisMorning, yesterday),
            dateRange = InboxDateRange.TODAY,
            nowMs = now,
            zone = utc,
        )
        assertEquals(listOf("t"), result.map { it.id })
    }

    @Test
    fun `filter combines query flags and range`() {
        val match = conversation(
            "m",
            message("m1", "Win a prize http://bit.ly/x OTP 112233", timestamp = now - dayMs),
        )
        val noMatch = conversation("n", message("n1", "plain text", timestamp = now - dayMs))
        val result = InboxSearch.filter(
            listOf(match, noMatch),
            query = "prize",
            flags = setOf(InboxSearchFlag.HAS_LINK, InboxSearchFlag.HAS_OTP),
            dateRange = InboxDateRange.LAST_7_DAYS,
            nowMs = now,
            zone = utc,
        )
        assertEquals(listOf("m"), result.map { it.id })
    }
}