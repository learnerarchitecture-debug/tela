package app.tela.sms.telephony

import app.tela.sms.data.DeliveryState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeliveryReportsTest {

    // ---- Tracker state machine -------------------------------------------------

    @Test
    fun singlePartGoesSendingSentDeliveredWithTimestamps() {
        val rowId = 9_100_001L
        SmsDeliveryTracker.register(rowId, 1, now = 1_000L)
        assertDelivery(rowId, DeliveryState.SENDING)
        assertEquals(1_000L, SmsDeliveryTracker.infoFor(rowId)!!.sentAt)

        assertEquals(DeliveryState.SENT, SmsDeliveryTracker.markSentPart(rowId, 0, true, now = 2_000L))
        assertDelivery(rowId, DeliveryState.SENT)
        assertEquals(2_000L, SmsDeliveryTracker.infoFor(rowId)!!.updatedAt)
        assertNull(SmsDeliveryTracker.infoFor(rowId)!!.deliveredAt)

        assertEquals(DeliveryState.DELIVERED, SmsDeliveryTracker.markDeliveredPart(rowId, 0, true, now = 3_000L))
        val info = SmsDeliveryTracker.infoFor(rowId)!!
        assertEquals(DeliveryState.DELIVERED, info.state)
        assertEquals(3_000L, info.deliveredAt)
        assertEquals(3_000L, info.updatedAt)
        assertNull(info.reason)
    }

    @Test
    fun carrierDeliveryFailureShowsNotDeliveredWithReason() {
        val rowId = 9_100_002L
        SmsDeliveryTracker.register(rowId, 1, now = 1_000L)
        SmsDeliveryTracker.markSentPart(rowId, 0, true, now = 2_000L)

        val state = SmsDeliveryTracker.markDeliveredPart(
            rowId = rowId,
            partIndex = 0,
            ok = false,
            reason = "Recipient unavailable",
            now = 3_000L,
        )
        assertEquals(DeliveryState.NOT_DELIVERED, state)
        val info = SmsDeliveryTracker.infoFor(rowId)!!
        assertEquals(DeliveryState.NOT_DELIVERED, info.state)
        assertEquals("Recipient unavailable", info.reason)
        assertNull(info.deliveredAt)
        assertEquals(3_000L, info.updatedAt)
    }

    @Test
    fun multipartNeedsEveryDeliveryReportAndAnyFailureIsNotDelivered() {
        val rowId = 9_100_003L
        SmsDeliveryTracker.register(rowId, 2, now = 1_000L)
        SmsDeliveryTracker.markSentPart(rowId, 0, true, now = 2_000L)
        SmsDeliveryTracker.markSentPart(rowId, 1, true, now = 2_000L)
        assertEquals(DeliveryState.SENT, SmsDeliveryTracker.markDeliveredPart(rowId, 0, true, now = 3_000L))

        val failed = SmsDeliveryTracker.markDeliveredPart(rowId, 1, false, reason = "Expired", now = 4_000L)
        assertEquals(DeliveryState.NOT_DELIVERED, failed)
        val info = SmsDeliveryTracker.infoFor(rowId)!!
        assertNull(info.deliveredAt)
        assertEquals("Expired", info.reason)

        // A late successful part report must not flip a failed delivery back to delivered/sent.
        assertEquals(DeliveryState.NOT_DELIVERED, SmsDeliveryTracker.markDeliveredPart(rowId, 0, true, now = 5_000L))
        assertEquals(DeliveryState.NOT_DELIVERED, SmsDeliveryTracker.stateFor(rowId))
    }

    @Test
    fun multipartRecordsDeliveryTimestampOnlyWhenAllPartsAreConfirmed() {
        val rowId = 9_100_004L
        SmsDeliveryTracker.register(rowId, 2, now = 1_000L)
        SmsDeliveryTracker.markSentPart(rowId, 0, true, now = 2_000L)
        SmsDeliveryTracker.markSentPart(rowId, 1, true, now = 2_000L)
        assertEquals(DeliveryState.SENT, SmsDeliveryTracker.markDeliveredPart(rowId, 0, true, now = 3_000L))
        assertNull(SmsDeliveryTracker.infoFor(rowId)!!.deliveredAt)
        assertEquals(DeliveryState.DELIVERED, SmsDeliveryTracker.markDeliveredPart(rowId, 1, true, now = 3_500L))
        val info = SmsDeliveryTracker.infoFor(rowId)!!
        assertEquals(3_500L, info.deliveredAt)
        assertNull(info.reason)
    }

    @Test
    fun deliveryReportArrivingBeforeSentReportWaitsForSentThenDelivers() {
        val rowId = 9_100_005L
        SmsDeliveryTracker.register(rowId, 2, now = 1_000L)
        // Delivered reports for both parts arrive before the sent reports (rare but allowed).
        assertEquals(DeliveryState.SENDING, SmsDeliveryTracker.markDeliveredPart(rowId, 0, true, now = 2_000L))
        assertEquals(DeliveryState.SENDING, SmsDeliveryTracker.markDeliveredPart(rowId, 1, true, now = 2_100L))
        assertEquals(DeliveryState.SENDING, SmsDeliveryTracker.markSentPart(rowId, 0, true, now = 2_200L))
        val state = SmsDeliveryTracker.markSentPart(rowId, 1, true, now = 2_500L)
        assertEquals(DeliveryState.DELIVERED, state)
        assertEquals(2_500L, SmsDeliveryTracker.infoFor(rowId)!!.deliveredAt)
    }

    @Test
    fun sentFailureSetsReasonAndNeverBecomesDelivered() {
        val rowId = 9_100_006L
        SmsDeliveryTracker.register(rowId, 1, now = 1_000L)
        val failed = SmsDeliveryTracker.markSentPart(
            rowId = rowId,
            partIndex = 0,
            ok = false,
            reason = DeliveryFailureReason.forSentResult(4),
            now = 2_000L,
        )
        assertEquals(DeliveryState.FAILED, failed)
        assertEquals("No mobile network service", SmsDeliveryTracker.infoFor(rowId)!!.reason)
        assertNull(SmsDeliveryTracker.infoFor(rowId)!!.deliveredAt)

        val second = 9_100_007L
        SmsDeliveryTracker.register(second, 2, now = 1_000L)
        assertEquals(
            DeliveryState.FAILED,
            SmsDeliveryTracker.markSentPart(second, 0, true, now = 2_000L).let {
                SmsDeliveryTracker.markSentPart(second, 1, false, reason = "Radio is off (airplane mode?)", now = 3_000L)
            },
        )
        assertEquals("Radio is off (airplane mode?)", SmsDeliveryTracker.infoFor(second)!!.reason)
    }

    @Test
    fun explicitFailureMarksAllPartsFailed() {
        val rowId = 9_100_008L
        SmsDeliveryTracker.register(rowId, 2, now = 1_000L)
        SmsDeliveryTracker.markSentPart(rowId, 0, true, now = 1_500L)
        val state = SmsDeliveryTracker.markFailed(rowId, "The phone could not send this SMS.", now = 2_000L)
        assertEquals(DeliveryState.FAILED, state)
        assertEquals(listOf(PartOutcome.FAILED, PartOutcome.FAILED), SmsDeliveryTracker.infoFor(rowId)!!.sentParts)
        assertEquals("The phone could not send this SMS.", SmsDeliveryTracker.infoFor(rowId)!!.reason)
    }

    @Test
    fun hydrateRestoresWithoutOverwritingFresherState() {
        val rowId = 9_100_009L
        SmsDeliveryTracker.clearRow(rowId)
        val persisted = DeliveryInfo(
            state = DeliveryState.DELIVERED,
            totalParts = 1,
            sentParts = listOf(PartOutcome.OK),
            deliveredParts = listOf(PartOutcome.OK),
            sentAt = 1_000L,
            deliveredAt = 2_000L,
            updatedAt = 2_000L,
        )
        SmsDeliveryTracker.hydrate(mapOf(rowId to persisted))
        assertDelivery(rowId, DeliveryState.DELIVERED)
        assertEquals(2_000L, SmsDeliveryTracker.infoFor(rowId)!!.deliveredAt)

        // A fresh in-memory send for the same id wins over stale hydrated data.
        val other = 9_100_010L
        SmsDeliveryTracker.register(other, 1, now = 5_000L)
        SmsDeliveryTracker.hydrate(mapOf(other to persisted))
        assertDelivery(other, DeliveryState.SENDING)

        SmsDeliveryTracker.clearRow(rowId)
        assertNull(SmsDeliveryTracker.stateFor(rowId))
    }

    @Test
    fun unknownDeliveredReceiptForMissingRecordBehavesSensibly() {
        val ok = 9_100_011L
        assertEquals(DeliveryState.DELIVERED, SmsDeliveryTracker.markDeliveredPart(ok, 0, true, now = 1_000L))
        assertEquals(listOf(PartOutcome.OK), SmsDeliveryTracker.infoFor(ok)!!.sentParts)

        val failed = 9_100_012L
        assertEquals(
            DeliveryState.NOT_DELIVERED,
            SmsDeliveryTracker.markDeliveredPart(failed, 0, false, reason = "Carrier reported not delivered (code 99)", now = 1_000L),
        )
        assertEquals("Carrier reported not delivered (code 99)", SmsDeliveryTracker.infoFor(failed)!!.reason)
    }

    // ---- Result-code reasons ---------------------------------------------------

    @Test
    fun sentResultCodesMapToPlainEnglishReasons() {
        assertEquals("Network rejected the message", DeliveryFailureReason.forSentResult(1))
        assertEquals("Radio is off (airplane mode?)", DeliveryFailureReason.forSentResult(2))
        assertEquals("Invalid message data", DeliveryFailureReason.forSentResult(3))
        assertEquals("No mobile network service", DeliveryFailureReason.forSentResult(4))
        assertEquals("Message queue limit exceeded", DeliveryFailureReason.forSentResult(5))
        assertEquals("Blocked by fixed dialling numbers", DeliveryFailureReason.forSentResult(6))
        assertEquals("Short code could not be queued", DeliveryFailureReason.forSentResult(11))
        assertEquals("Short code is not allowed", DeliveryFailureReason.forSentResult(12))
        assertEquals("Network could not send the SMS (code 77)", DeliveryFailureReason.forSentResult(77))
    }

    @Test
    fun deliveryStatusCodesMapToPlainEnglishReasons() {
        assertEquals("Network congestion", DeliveryFailureReason.forDeliveryStatus(32))
        assertEquals("Recipient busy", DeliveryFailureReason.forDeliveryStatus(33))
        assertEquals("No response from recipient", DeliveryFailureReason.forDeliveryStatus(34))
        assertEquals("Recipient did not answer", DeliveryFailureReason.forDeliveryStatus(35))
        assertEquals("Recipient unavailable", DeliveryFailureReason.forDeliveryStatus(36))
        assertEquals("Message rejected by network", DeliveryFailureReason.forDeliveryStatus(64))
        assertEquals(
            "Carrier reported not delivered (code 5)",
            DeliveryFailureReason.forDeliveryStatus(5),
        )
    }

    // ---- Pure state computation ------------------------------------------------

    @Test
    fun stateLogicCoversAllTransitions() {
        assertEquals(
            DeliveryState.SENDING,
            DeliveryStateLogic.compute(
                listOf(PartOutcome.OK, PartOutcome.PENDING),
                listOf(PartOutcome.PENDING, PartOutcome.PENDING),
            ),
        )
        assertEquals(
            DeliveryState.SENT,
            DeliveryStateLogic.compute(
                listOf(PartOutcome.OK, PartOutcome.OK),
                listOf(PartOutcome.OK, PartOutcome.PENDING),
            ),
        )
        assertEquals(
            DeliveryState.DELIVERED,
            DeliveryStateLogic.compute(
                listOf(PartOutcome.OK, PartOutcome.OK),
                listOf(PartOutcome.OK, PartOutcome.OK),
            ),
        )
        assertEquals(
            DeliveryState.NOT_DELIVERED,
            DeliveryStateLogic.compute(
                listOf(PartOutcome.OK, PartOutcome.OK),
                listOf(PartOutcome.OK, PartOutcome.FAILED),
            ),
        )
        assertEquals(
            DeliveryState.FAILED,
            DeliveryStateLogic.compute(
                listOf(PartOutcome.OK, PartOutcome.FAILED),
                listOf(PartOutcome.OK, PartOutcome.OK),
            ),
        )
    }

    // ---- JSON persistence codec ------------------------------------------------

    @Test
    fun codecRoundTripsDeliveredNotDeliveredFailedAndPending() {
        val records = mapOf(
            101L to DeliveryInfo(
                state = DeliveryState.DELIVERED,
                totalParts = 2,
                sentParts = listOf(PartOutcome.OK, PartOutcome.OK),
                deliveredParts = listOf(PartOutcome.OK, PartOutcome.OK),
                sentAt = 1_000L,
                deliveredAt = 2_500L,
                updatedAt = 2_500L,
            ),
            102L to DeliveryInfo(
                state = DeliveryState.NOT_DELIVERED,
                totalParts = 1,
                sentParts = listOf(PartOutcome.OK),
                deliveredParts = listOf(PartOutcome.FAILED),
                sentAt = 1_000L,
                reason = "Recipient unavailable",
                updatedAt = 3_000L,
            ),
            103L to DeliveryInfo(
                state = DeliveryState.FAILED,
                totalParts = 1,
                sentParts = listOf(PartOutcome.FAILED),
                deliveredParts = listOf(PartOutcome.PENDING),
                sentAt = 1_000L,
                reason = "No mobile network service",
                updatedAt = 4_000L,
            ),
            104L to DeliveryInfo(
                state = DeliveryState.SENDING,
                totalParts = 3,
                sentParts = listOf(PartOutcome.OK, PartOutcome.PENDING, PartOutcome.PENDING),
                deliveredParts = listOf(PartOutcome.PENDING, PartOutcome.PENDING, PartOutcome.PENDING),
                sentAt = 5_000L,
                updatedAt = 5_000L,
            ),
        )
        val decoded = DeliveryReportJson.decode(DeliveryReportJson.encode(records))
        assertEquals(records, decoded)
    }

    @Test
    fun codecHandlesCorruptAndUnknownInput() {
        assertTrue(DeliveryReportJson.decode(null).isEmpty())
        assertTrue(DeliveryReportJson.decode("").isEmpty())
        assertTrue(DeliveryReportJson.decode("not json").isEmpty())
        assertTrue(DeliveryReportJson.decode("[]").isEmpty())
        assertTrue(DeliveryReportJson.decode("""{"v":99,"records":{}}""").isEmpty())
        assertTrue(DeliveryReportJson.decode("""{"v":1,"records":"oops"}""").isEmpty())

        val mixed = """
            {
              "v": 1,
              "records": {
                "-5": {"parts": 1, "sent": [1], "delivered": [1]},
                "abc": {"parts": 1, "sent": [1], "delivered": [1]},
                "201": "not-an-object",
                "202": {"parts": 999, "sent": [1, 9, 2], "delivered": "bad", "reason": 42, "updatedAt": 10},
                "203": {"parts": 0, "sent": [1], "delivered": [1], "updatedAt": 5}
              }
            }
        """.trimIndent()
        val decoded = DeliveryReportJson.decode(mixed)
        assertEquals(setOf(202L, 203L), decoded.keys)

        val clamped = decoded[202L]!!
        assertEquals(DeliveryReportJson.MAX_PARTS, clamped.totalParts)
        assertEquals(PartOutcome.OK, clamped.sentParts[0])
        assertEquals(PartOutcome.PENDING, clamped.sentParts[1])
        assertEquals(PartOutcome.FAILED, clamped.sentParts[2])
        assertEquals(DeliveryState.FAILED, clamped.state)
        assertTrue(clamped.deliveredParts.all { it == PartOutcome.PENDING })

        val single = decoded[203L]!!
        assertEquals(1, single.totalParts)
        assertEquals(DeliveryState.DELIVERED, single.state)
    }

    @Test
    fun codecNormalizesInconsistentRecordAndSanitizesReason() {
        val raw = DeliveryInfo(
            state = DeliveryState.DELIVERED, // inconsistent with parts below; recomputed
            totalParts = 2,
            sentParts = listOf(PartOutcome.OK, PartOutcome.OK),
            deliveredParts = listOf(PartOutcome.OK, PartOutcome.FAILED),
            sentAt = -50L,
            deliveredAt = 9_999L,
            reason = "x".repeat(500),
            updatedAt = -1L,
        )
        val decoded = DeliveryReportJson.decode(DeliveryReportJson.encode(mapOf(7L to raw)))[7L]!!
        assertEquals(DeliveryState.NOT_DELIVERED, decoded.state)
        assertEquals(2, decoded.sentParts.size)
        assertEquals(2, decoded.deliveredParts.size)
        assertNull(decoded.deliveredAt)
        assertNotNull(decoded.reason)
        assertEquals(120, decoded.reason!!.length)
        assertEquals(0L, decoded.sentAt)
        assertEquals(0L, decoded.updatedAt)

        // Short/extra part arrays are padded or truncated to the declared part count.
        val short = DeliveryInfo(
            state = DeliveryState.SENT,
            totalParts = 2,
            sentParts = listOf(PartOutcome.OK),
            deliveredParts = listOf(PartOutcome.OK, PartOutcome.OK, PartOutcome.OK),
            updatedAt = 5L,
        )
        val shortDecoded = DeliveryReportJson.decode(DeliveryReportJson.encode(mapOf(8L to short)))[8L]!!
        assertEquals(2, shortDecoded.sentParts.size)
        assertEquals(PartOutcome.PENDING, shortDecoded.sentParts[1])
        assertEquals(2, shortDecoded.deliveredParts.size)
        assertEquals(DeliveryState.SENDING, shortDecoded.state)
    }

    @Test
    fun codecCapsRecordCountToNewestEntries() {
        val records = (1L..(DeliveryReportJson.MAX_RECORDS + 25)).associateWith { id ->
            DeliveryInfo(
                state = DeliveryState.DELIVERED,
                sentParts = listOf(PartOutcome.OK),
                deliveredParts = listOf(PartOutcome.OK),
                sentAt = id,
                deliveredAt = id,
                updatedAt = id,
            )
        }
        val decoded = DeliveryReportJson.decode(DeliveryReportJson.encode(records))
        assertEquals(DeliveryReportJson.MAX_RECORDS, decoded.size)
        assertFalse(decoded.containsKey(1L))
        assertTrue(decoded.containsKey(DeliveryReportJson.MAX_RECORDS + 25L))
        assertEquals(26L, decoded.keys.min())
    }

    private fun assertDelivery(rowId: Long, expected: DeliveryState) {
        assertEquals(expected, SmsDeliveryTracker.stateFor(rowId))
    }
}
