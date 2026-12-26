package app.tela.sms.telephony

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Device checks for the outgoing MMS staging path. These verify the parts that
 * only exist on a real phone: the FileProvider mapping for staged PDU files and
 * the grant-target resolution. Run with `connectedDebugAndroidTest` when an
 * emulator or device is attached.
 */
@RunWith(AndroidJUnit4::class)
class MmsPduStagingInstrumentedTest {

    private fun smallPdu(): ByteArray = MmsPdu.compose(
        MmsSendRequest(
            transactionId = "instrumented-test",
            to = listOf("+919876543210"),
            dateSeconds = System.currentTimeMillis() / 1000L,
            parts = listOf(
                MmsPart(
                    contentType = "text/plain",
                    data = "hello".toByteArray(Charsets.UTF_8),
                    name = "text.txt",
                    contentId = "text.txt",
                    contentLocation = "text.txt",
                    charset = MmsPdu.CHARSET_UTF8,
                ),
            ),
        ),
    )

    @Test
    fun stagedPduFileHoldsTheComposedBytesAndIsReleased() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val pdu = smallPdu()
        val staged = MmsPduStaging.stage(context, pdu)
        try {
            assertArrayEquals(pdu, staged.file.readBytes())
            assertEquals("content", staged.uri.scheme)
            assertTrue(staged.uri.path?.contains("mms_outbox") == true)
            assertTrue(MmsPduStaging.verifyReadable(context, staged) > 0L)
        } finally {
            MmsPduStaging.release(context, staged)
        }
        assertFalse(staged.file.exists())
    }

    @Test
    fun grantTargetsAlwaysResolveAtLeastOnePackage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val targets = MmsPduStaging.grantTargets(context)
        assertTrue("expected at least one MMS grant target", targets.isNotEmpty())
        assertTrue(targets.none { it.isBlank() })
    }

    @Test
    fun cleanupStaleRemovesOldStagedFiles() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val staged = MmsPduStaging.stage(context, smallPdu())
        // Backdate the file so the stale cleanup treats it as orphaned.
        assertTrue(staged.file.setLastModified(System.currentTimeMillis() - 2 * 60 * 60 * 1000L))
        MmsPduStaging.cleanupStale(context)
        assertFalse(staged.file.exists())
    }
}