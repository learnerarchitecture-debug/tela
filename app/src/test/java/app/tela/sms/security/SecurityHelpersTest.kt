package app.tela.sms.security

import app.tela.sms.telephony.DraftStore
import app.tela.sms.telephony.ThreadPrefs
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    @Test
    fun `pin validation enforces four to six digits`() {
        assertTrue(PinHasher.isValidPin("1234"))
        assertTrue(PinHasher.isValidPin("123456"))
        assertFalse(PinHasher.isValidPin("123"))
        assertFalse(PinHasher.isValidPin("1234567"))
        assertFalse(PinHasher.isValidPin("12a4"))
        assertFalse(PinHasher.isValidPin(""))
    }

    @Test
    fun `salted hash verifies and rejects wrong pins`() {
        val saltA = PinHasher.generateSalt()
        val saltB = PinHasher.generateSalt()
        assertNotEquals(saltA.toList(), saltB.toList())

        val encodedSalt = PinHasher.encodeSalt(saltA)
        val hash = PinHasher.hash("246810", saltA)
        assertTrue(PinHasher.verify("246810", encodedSalt, hash))
        assertFalse(PinHasher.verify("246811", encodedSalt, hash))
        assertFalse(PinHasher.verify("246810", PinHasher.encodeSalt(saltB), hash))
        assertFalse(PinHasher.verify("246810", "not-base64", hash))
        assertFalse(PinHasher.verify("246810", encodedSalt, "corrupted"))
    }
}

class BackupCryptoTest {

    @Test
    fun `passphrase encryption roundtrips unicode backup payloads`() {
        val plaintext = """{"app":"Tela","body":"नमस्ते ₹500 😀"}""".toByteArray(Charsets.UTF_8)
        val payload = BackupCrypto.encryptWithPassphrase(plaintext, "correct horse battery".toCharArray())
        assertTrue(payload.saltBase64.isNotEmpty())
        assertTrue(payload.ivBase64.isNotEmpty())
        assertTrue(payload.ciphertextBase64.isNotEmpty())

        val decrypted = BackupCrypto.decryptWithPassphrase(payload, "correct horse battery".toCharArray())
        assertEquals(String(plaintext, Charsets.UTF_8), String(decrypted, Charsets.UTF_8))
    }

    @Test
    fun `wrong passphrase and tampered ciphertext fail authentication`() {
        val payload = BackupCrypto.encryptWithPassphrase(
            "secret sms backup".toByteArray(),
            "my-strong-passphrase".toCharArray(),
        )
        assertThrows(Exception::class.java) {
            BackupCrypto.decryptWithPassphrase(payload, "wrong-passphrase".toCharArray())
        }

        val tampered = payload.copy(
            ciphertextBase64 = payload.ciphertextBase64.dropLast(2) + "AA",
        )
        assertThrows(Exception::class.java) {
            BackupCrypto.decryptWithPassphrase(tampered, "my-strong-passphrase".toCharArray())
        }
    }

    @Test
    fun `empty passphrase is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupCrypto.encryptWithPassphrase("data".toByteArray(), charArrayOf())
        }
    }
}

class BackupFormatTest {

    @Test
    fun `v2 payload roundtrips conversations and messages`() {
        val conversations = listOf(
            BackupConversation(
                name = "HDFC Bank",
                address = "VM-HDFCBK",
                simLabel = "Jio • SIM 1",
                messages = listOf(
                    BackupMessage(
                        body = "Rs. 500 debited from A/c XX1234",
                        isOutgoing = false,
                        timestamp = 1_700_000_000_000L,
                        category = "TRANSACTIONS",
                        flagReason = null,
                    ),
                    BackupMessage(
                        body = "Received, thanks",
                        isOutgoing = true,
                        timestamp = 1_700_000_060_000L,
                        category = "PERSONAL",
                        flagReason = "test reason",
                    ),
                ),
            ),
        )
        val encoded = BackupFormat.encodePayload(conversations, createdAt = 42L)
        val root = JSONObject(encoded)
        assertEquals("Tela", root.getString("app"))
        assertEquals("tela-backup-v2", root.getString("format"))
        assertEquals(42L, root.getLong("createdAtEpochMs"))

        val decoded = BackupFormat.decode(encoded)
        assertEquals(conversations, decoded)
    }

    @Test
    fun `legacy plain json snapshot shape is still decodable`() {
        val legacy = """
            {
              "app": "Tela",
              "format": "plain-json",
              "threads": [],
              "conversations": [
                {
                  "id": "thread-1",
                  "name": "Ayush",
                  "address": "+91 98765 43210",
                  "category": "PERSONAL",
                  "simLabel": "Default SIM",
                  "threadId": 1,
                  "messages": [
                    {
                      "id": "sms-1",
                      "body": "Hello from old backup",
                      "timeLabel": "10:00",
                      "isOutgoing": false,
                      "category": "PERSONAL",
                      "status": "SENT",
                      "timestamp": 123456789
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val decoded = BackupFormat.decode(legacy)
        assertEquals(1, decoded.size)
        assertEquals("+91 98765 43210", decoded[0].address)
        assertEquals(1, decoded[0].messages.size)
        assertEquals("Hello from old backup", decoded[0].messages[0].body)
        assertEquals(123456789L, decoded[0].messages[0].timestamp)
    }

    @Test
    fun `payload without conversations is rejected`() {
        assertThrows(Exception::class.java) {
            BackupFormat.decode("""{"app":"Tela","format":"other"}""")
        }
    }
}

class BackupCodecEnvelopeTest {

    @Test
    fun `envelope serialization identifies device and passphrase scopes`() {
        val device = BackupCodec.Envelope(scope = "device", iv = "iv-data", ciphertext = "cipher-data")
        val deviceJson = BackupCodec.toJson(device)
        assertFalse(BackupCodec.needsPassphrase(deviceJson))
        val parsedDevice = BackupCodec.parse(deviceJson)
        assertEquals("device", parsedDevice.scope)
        assertEquals("iv-data", parsedDevice.iv)
        assertEquals("cipher-data", parsedDevice.ciphertext)

        val pass = BackupCodec.Envelope(
            scope = "passphrase",
            iv = "iv-data",
            ciphertext = "cipher-data",
            salt = "salt-data",
        )
        val passJson = BackupCodec.toJson(pass)
        assertTrue(BackupCodec.needsPassphrase(passJson))
        assertEquals("salt-data", BackupCodec.parse(passJson).salt)
    }

    @Test
    fun `plain or unknown envelopes are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.parse("""{"app":"Tela","format":"plain-json"}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.parse("""{"app":"Other","format":"tela-backup-encrypted-v1"}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.parse(
                """{"app":"Tela","format":"tela-backup-encrypted-v1","alg":"AES-256-GCM","scope":"device","iv":"","ciphertext":"x"}""",
            )
        }
        assertFalse(BackupCodec.needsPassphrase("not json"))
    }
}

class LocalStorePureHelpersTest {

    @Test
    fun `draft store encode decode keeps non blank drafts only`() {
        val encoded = DraftStore.encode(mapOf("9876543210" to "Half written", "VM-HDFCBK" to ""))
        val decoded = DraftStore.decode(encoded)
        assertEquals(mapOf("9876543210" to "Half written"), decoded)
        assertEquals(emptyMap<String, String>(), DraftStore.decode("garbage"))
        assertEquals(emptyMap<String, String>(), DraftStore.decode(null))
    }

    @Test
    fun `thread preference ids filter invalid and non positive values`() {
        assertEquals(setOf(1L, 42L), ThreadPrefs.parseIds(setOf("1", "42", "0", "-5", "abc", "")))
    }
}
