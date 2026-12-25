package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ShieldDigestTest {

    private val utc = ZoneId.of("UTC")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, utc).toInstant().toEpochMilli()

    @Test
    fun `weekKey follows ISO week boundaries`() {
        assertEquals("2026-W52", ShieldDigest.weekKey(at(2026, 12, 25), utc))
        assertEquals("2026-W01", ShieldDigest.weekKey(at(2026, 1, 1), utc))
        // Monday 29 Dec 2025 belongs to ISO week 1 of 2026.
        assertEquals("2026-W01", ShieldDigest.weekKey(at(2025, 12, 29), utc))
        // Monday 30 Dec 2024 belongs to ISO week 1 of 2025.
        assertEquals("2025-W01", ShieldDigest.weekKey(at(2024, 12, 30), utc))
        // 2020 had 53 ISO weeks.
        assertEquals("2020-W53", ShieldDigest.weekKey(at(2020, 12, 31), utc))
    }

    @Test
    fun `stats counts only incoming messages inside the window`() {
        val now = at(2026, 12, 25)
        val day = 24L * 60L * 60L * 1000L
        val conversations = listOf(
            conversation(
                id = "fraud",
                category = TelaCategory.FRAUD,
                messages = listOf(
                    message("f1", now - day, TelaCategory.FRAUD),
                    message("f2", now - day, TelaCategory.FRAUD, outgoing = true),
                    message("f3", now - 8 * day, TelaCategory.FRAUD),
                ),
            ),
            conversation(
                id = "spam",
                category = TelaCategory.SPAM,
                messages = listOf(
                    message("s1", now - 2 * day, TelaCategory.SPAM),
                    message("s2", now - 3 * day, TelaCategory.SPAM),
                ),
            ),
            conversation(
                id = "alerts",
                category = TelaCategory.OTP,
                messages = listOf(
                    message("o1", now - 60_000L, TelaCategory.OTP, body = "482913 is your OTP SECRETBODY"),
                    message("t1", now - 120_000L, TelaCategory.TRANSACTIONS),
                    message("o2", now - 10 * day, TelaCategory.OTP),
                    message("o3", now - 60_000L, TelaCategory.OTP, outgoing = true, unread = true),
                ),
            ),
            conversation(id = "empty", category = TelaCategory.PERSONAL, messages = emptyList()),
            conversation(
                id = "old-fraud",
                category = TelaCategory.FRAUD,
                messages = listOf(message("old", now - 9 * day, TelaCategory.FRAUD)),
            ),
        )

        val stats = ShieldDigest.stats(conversations, now)
        assertEquals(5, stats.scanned)
        assertEquals(2, stats.flaggedThreads)
        assertEquals(1, stats.fraudThreads)
        assertEquals(1, stats.spamThreads)
        assertEquals(1, stats.otpCodes)
        assertEquals(1, stats.transactions)
        assertEquals(7, stats.days)
        assertTrue(stats.hasActivity)
    }

    @Test
    fun `empty conversations produce an inactive digest`() {
        val stats = ShieldDigest.stats(emptyList(), at(2026, 12, 25))
        assertEquals(0, stats.scanned)
        assertEquals(0, stats.flaggedThreads)
        assertFalse(stats.hasActivity)
        assertEquals("No messages scanned in the last 7 days.", ShieldDigest.summaryText(stats))
    }

    @Test
    fun `summaryText is count only and never includes bodies or senders`() {
        val now = at(2026, 12, 25)
        val conversations = listOf(
            conversation(
                id = "sensitive",
                name = "Ravi Secretname",
                category = TelaCategory.FRAUD,
                messages = listOf(
                    message(
                        id = "m1",
                        timestamp = now - 60_000L,
                        category = TelaCategory.FRAUD,
                        body = "SECRETBODY your account is blocked",
                    ),
                ),
            ),
            conversation(
                id = "otp",
                category = TelaCategory.OTP,
                messages = listOf(message("m2", now - 60_000L, TelaCategory.OTP, body = "OTP 991122")),
            ),
        )
        val stats = ShieldDigest.stats(conversations, now)
        val summary = ShieldDigest.summaryText(stats)

        assertTrue(summary.contains("2 messages scanned"))
        assertTrue(summary.contains("1 fraud thread"))
        assertTrue(summary.contains("1 OTP"))
        assertTrue(summary.contains("0 sent to cloud"))
        assertFalse(summary.contains("SECRETBODY"))
        assertFalse(summary.contains("Ravi"))
        assertFalse(summary.contains("991122"))
    }

    @Test
    fun `summaryText handles singular and plural wording`() {
        val one = ShieldDigestStats(
            scanned = 1,
            flaggedThreads = 1,
            fraudThreads = 1,
            spamThreads = 0,
            otpCodes = 1,
            transactions = 1,
        )
        val oneText = ShieldDigest.summaryText(one)
        assertTrue(oneText.contains("1 message scanned"))
        assertTrue(oneText.contains("1 fraud thread"))
        assertFalse(oneText.contains("1 fraud threads"))
        assertTrue(oneText.contains("1 OTP"))
        assertTrue(oneText.contains("1 transaction alert"))

        val many = ShieldDigestStats(
            scanned = 4,
            flaggedThreads = 4,
            fraudThreads = 2,
            spamThreads = 2,
            otpCodes = 3,
            transactions = 2,
        )
        val manyText = ShieldDigest.summaryText(many)
        assertTrue(manyText.contains("4 messages scanned"))
        assertTrue(manyText.contains("2 fraud threads"))
        assertTrue(manyText.contains("2 spam threads"))
        assertTrue(manyText.contains("3 OTPs"))
        assertTrue(manyText.contains("2 transaction alerts"))
        assertTrue(manyText.contains("0 sent to cloud"))
    }

    private fun message(
        id: String,
        timestamp: Long,
        category: TelaCategory,
        outgoing: Boolean = false,
        body: String = "body-$id",
        unread: Boolean = false,
    ): Message = Message(
        id = id,
        body = body,
        timeLabel = "10:00",
        isOutgoing = outgoing,
        category = category,
        isUnread = unread,
        timestamp = timestamp,
    )

    private fun conversation(
        id: String,
        category: TelaCategory,
        messages: List<Message>,
        name: String = "Name $id",
    ): Conversation = Conversation(
        id = id,
        name = name,
        address = "+919000000000",
        avatarColorIndex = 0,
        category = category,
        messages = messages,
        unreadCount = 0,
        isPinned = false,
        simLabel = "SIM 1",
        threadId = id.hashCode().toLong(),
    )
}
