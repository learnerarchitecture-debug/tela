package app.tela.sms.security

import org.json.JSONArray
import org.json.JSONObject

data class BackupMessage(
    val body: String,
    val isOutgoing: Boolean,
    val timestamp: Long,
    val category: String,
    val flagReason: String?,
)

data class BackupConversation(
    val name: String,
    val address: String,
    val simLabel: String,
    val messages: List<BackupMessage>,
)

/**
 * Versioned plaintext payload for Tela backups. It is encrypted before writing to disk;
 * [decode] also accepts the old 0.1/0.2 "plain-json" snapshot shape for migration.
 */
object BackupFormat {

    const val FORMAT = "tela-backup-v2"

    fun encodePayload(conversations: List<BackupConversation>, createdAt: Long = System.currentTimeMillis()): String {
        val root = JSONObject()
        root.put("app", "Tela")
        root.put("format", FORMAT)
        root.put("createdAtEpochMs", createdAt)
        val threads = JSONArray()
        conversations.forEach { conversation ->
            val thread = JSONObject()
            thread.put("name", conversation.name)
            thread.put("address", conversation.address)
            thread.put("simLabel", conversation.simLabel)
            val messages = JSONArray()
            conversation.messages.forEach { message ->
                val item = JSONObject()
                item.put("body", message.body)
                item.put("isOutgoing", message.isOutgoing)
                item.put("timestamp", message.timestamp)
                item.put("category", message.category)
                if (message.flagReason != null) item.put("flagReason", message.flagReason)
                messages.put(item)
            }
            thread.put("messages", messages)
            threads.put(thread)
        }
        root.put("conversations", threads)
        return root.toString(2)
    }

    fun decode(json: String): List<BackupConversation> {
        val root = JSONObject(json)
        val threads = root.optJSONArray("conversations")
            ?: throw IllegalArgumentException("This file is not a Tela backup.")
        val conversations = mutableListOf<BackupConversation>()
        for (threadIndex in 0 until threads.length()) {
            val thread = threads.optJSONObject(threadIndex) ?: continue
            val address = thread.optString("address").trim()
            if (address.isEmpty()) continue
            val messagesArray = thread.optJSONArray("messages") ?: JSONArray()
            val messages = mutableListOf<BackupMessage>()
            for (messageIndex in 0 until messagesArray.length()) {
                val item = messagesArray.optJSONObject(messageIndex) ?: continue
                val body = item.optString("body")
                if (body.isBlank()) continue
                messages.add(
                    BackupMessage(
                        body = body,
                        isOutgoing = item.optBoolean("isOutgoing", false),
                        timestamp = item.optLong("timestamp", 0L),
                        category = item.optString("category", "PERSONAL"),
                        flagReason = item.optString("flagReason").takeIf { it.isNotBlank() },
                    ),
                )
            }
            if (messages.isEmpty()) continue
            conversations.add(
                BackupConversation(
                    name = thread.optString("name"),
                    address = address,
                    simLabel = thread.optString("simLabel"),
                    messages = messages,
                ),
            )
        }
        return conversations
    }
}
