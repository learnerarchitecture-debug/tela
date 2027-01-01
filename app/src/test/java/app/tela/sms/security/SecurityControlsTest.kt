package app.tela.sms.security

import app.tela.sms.data.TelaCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewPolicyTest {

    @Test
    fun `effective mode prefers thread override, then category, then secured`() {
        assertEquals(
            PreviewMode.SENDER_ONLY,
            PreviewPolicy.effectiveMode(PreviewMode.SENDER_ONLY, PreviewMode.HIDDEN, false),
        )
        assertEquals(
            PreviewMode.HIDDEN,
            PreviewPolicy.effectiveMode(null, PreviewMode.HIDDEN, true),
        )
        assertEquals(
            PreviewMode.SENDER_ONLY,
            PreviewPolicy.effectiveMode(null, null, true),
        )
        assertEquals(
            PreviewMode.DEFAULT,
            PreviewPolicy.effectiveMode(PreviewMode.DEFAULT, null, false),
        )
        assertEquals(
            PreviewMode.DEFAULT,
            PreviewPolicy.effectiveMode(null, PreviewMode.DEFAULT, false),
        )
    }

    @Test
    fun `default mode follows the global hide-content setting`() {
        val shown = PreviewPolicy.resolve(PreviewMode.DEFAULT, "Bank", "Your OTP is 123", hideContent = false)
        assertEquals("Bank", shown.title)
        assertEquals("Your OTP is 123", shown.body)
        assertFalse(shown.hideEntirelyOnLockScreen)

        val hidden = PreviewPolicy.resolve(PreviewMode.DEFAULT, "Bank", "text", hideContent = true)
        assertEquals("New message", hidden.body)

        val blank = PreviewPolicy.resolve(PreviewMode.DEFAULT, "Bank", "  ", hideContent = false)
        assertEquals("New message", blank.body)
    }

    @Test
    fun `sender only mode never shows the message body`() {
        val copy = PreviewPolicy.resolve(PreviewMode.SENDER_ONLY, "Bank", "secret text", hideContent = false)
        assertEquals("Bank", copy.title)
        assertEquals("New message", copy.body)
        assertEquals("Bank", copy.lockTitle)
        assertEquals("New message", copy.lockBody)
        assertFalse(copy.hideEntirelyOnLockScreen)
    }

    @Test
    fun `hidden mode masks sender and text and hides on the lock screen`() {
        val copy = PreviewPolicy.resolve(PreviewMode.HIDDEN, "Bank", "secret text", hideContent = false)
        assertEquals("Tela", copy.title)
        assertEquals("New message", copy.body)
        assertTrue(copy.hideEntirelyOnLockScreen)
        assertNull(copy.lockTitle)
        assertNull(copy.lockBody)
    }
}

class PreviewMaskStoreCodecTest {

    @Test
    fun `encode and decode round-trip non-default modes`() {
        val modes = mapOf(
            "12" to PreviewMode.HIDDEN,
            "7" to PreviewMode.SENDER_ONLY,
        )
        val encoded = PreviewMaskStore.encodeModes(modes)
        assertEquals(modes, PreviewMaskStore.decodeModes(encoded))
    }

    @Test
    fun `category modes round-trip by enum name`() {
        val encoded = PreviewMaskStore.encodeModes(
            mapOf(TelaCategory.OTP.name to PreviewMode.SENDER_ONLY),
        )
        val decoded = PreviewMaskStore.decodeModes(encoded)
        assertEquals(PreviewMode.SENDER_ONLY, decoded[TelaCategory.OTP.name])
    }

    @Test
    fun `default modes are never stored`() {
        val encoded = PreviewMaskStore.encodeModes(mapOf("12" to PreviewMode.DEFAULT))
        assertEquals(emptyMap<String, PreviewMode>(), PreviewMaskStore.decodeModes(encoded))
    }

    @Test
    fun `decode tolerates garbage input`() {
        assertEquals(emptyMap<String, PreviewMode>(), PreviewMaskStore.decodeModes(null))
        assertEquals(emptyMap<String, PreviewMode>(), PreviewMaskStore.decodeModes(""))
        assertEquals(emptyMap<String, PreviewMode>(), PreviewMaskStore.decodeModes("not json"))
        assertEquals(
            emptyMap<String, PreviewMode>(),
            PreviewMaskStore.decodeModes("""{"12":"NOPE"}"""),
        )
    }
}

class FailedUnlockLogTest {

    @Test
    fun `encode and decode round-trip total and entries`() {
        val log = FailedUnlockLog.Log(
            total = 3,
            entries = listOf(
                FailedUnlockLog.Entry(1_000L, "pin"),
                FailedUnlockLog.Entry(2_000L, "category"),
            ),
        )
        val decoded = FailedUnlockLog.decode(FailedUnlockLog.encode(log))
        assertEquals(3, decoded.total)
        assertEquals(2, decoded.entries.size)
        assertEquals("pin", decoded.entries[0].method)
        assertEquals(2_000L, decoded.lastEntry?.timestampMs)
    }

    @Test
    fun `decode caps stored entries and keeps the most recent`() {
        val entries = (1..30).map { FailedUnlockLog.Entry(it.toLong(), "pin") }
        val decoded = FailedUnlockLog.decode(FailedUnlockLog.encode(FailedUnlockLog.Log(1, entries)))
        assertEquals(20, decoded.entries.size)
        assertEquals(30L, decoded.entries.last().timestampMs)
        assertTrue(decoded.total >= 20)
    }

    @Test
    fun `method tags are truncated to a short label`() {
        val decoded = FailedUnlockLog.decode(
            FailedUnlockLog.encode(
                FailedUnlockLog.Log(1, listOf(FailedUnlockLog.Entry(5L, "x".repeat(80)))),
            ),
        )
        assertEquals(24, decoded.entries.single().method.length)
    }

    @Test
    fun `decode tolerates garbage input`() {
        val empty = FailedUnlockLog.Log(0, emptyList())
        assertEquals(empty, FailedUnlockLog.decode(null))
        assertEquals(empty, FailedUnlockLog.decode(""))
        assertEquals(empty, FailedUnlockLog.decode("not json"))
    }
}

class KeyAliasRotationTest {

    @Test
    fun `vault alias rotates to a fresh prefixed alias`() {
        val next = SecureStore.nextKeyAlias("tela_vault_aes_v1", now = 1_234L)
        assertTrue(next.startsWith("tela_vault_aes_"))
        assertNotEquals("tela_vault_aes_v1", next)
        assertTrue(next.contains("1234"))
    }

    @Test
    fun `backup alias rotates to a fresh prefixed alias`() {
        val next = DeviceKeyCrypto.nextAlias("tela_backup_device_key_v1", now = 99L)
        assertTrue(next.startsWith("tela_backup_device_key_"))
        assertNotEquals("tela_backup_device_key_v1", next)
        assertTrue(next.contains("99"))
    }

    @Test
    fun `backup envelope carries its key alias through json`() {
        val envelope = BackupCodec.Envelope(
            scope = "device",
            iv = "iv-data",
            ciphertext = "cipher-data",
            keyAlias = "tela_backup_device_key_v1_r123",
        )
        val parsed = BackupCodec.parse(BackupCodec.toJson(envelope))
        assertEquals("tela_backup_device_key_v1_r123", parsed.keyAlias)
    }

    @Test
    fun `legacy backup envelopes without an alias parse as null`() {
        val legacy = BackupCodec.parse(
            """{"app":"Tela","format":"tela-backup-encrypted-v1","alg":"AES-256-GCM",""" +
                """"scope":"device","iv":"a","ciphertext":"b","createdAtEpochMs":1}""",
        )
        assertNull(legacy.keyAlias)
    }
}
