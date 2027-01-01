package app.tela.sms.telephony

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.os.Build
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import app.tela.sms.data.AdaptiveShieldProfile
import app.tela.sms.data.Conversation
import app.tela.sms.data.DeliveryState
import app.tela.sms.data.Message
import app.tela.sms.data.MessageAttachment
import app.tela.sms.data.ShieldEngine
import app.tela.sms.data.ShieldSensitivity
import app.tela.sms.data.TelaCategory
import app.tela.sms.data.dominantCategory
import app.tela.sms.security.BackupConversation
import app.tela.sms.telephony.automation.CategoryOverrideStore
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class SendReceipt(
    val rowId: Long,
    val threadId: Long,
    val subscriptionId: Int,
)

/**
 * Result of handing an MMS to the system MMS service. Tela does not write the
 * outgoing row itself: Android's MMS service persists it (sent or failed) once
 * the carrier upload finishes, because Tela is the default SMS app.
 */
data class MmsSendReceipt(
    val threadId: Long,
    val subscriptionId: Int,
)

data class SimInfo(
    val subscriptionId: Int,
    val label: String,
    val slotIndex: Int,
)

data class RestoreResult(
    val conversationsRestored: Int,
    val messagesRestored: Int,
    val duplicatesSkipped: Int,
)

data class CategoryDeleteResult(
    val messagesDeleted: Int,
    val conversationsAffected: Int,
)

/**
 * Reads and writes real SMS through Android's Telephony provider and sends
 * messages with SmsManager. No message body leaves the phone.
 */
object TelephonyRepository {

    private const val TYPE_INBOX = 1
    private const val TYPE_SENT = 2
    private const val TYPE_DRAFT = 3
    private const val TYPE_OUTBOX = 4
    private const val TYPE_FAILED = 5
    private const val TYPE_QUEUED = 6
    private const val STATUS_COMPLETE = 0
    private const val STATUS_PENDING = 64
    private const val STATUS_FAILED = 128
    private const val COLUMN_ID = "_id"
    private const val COLUMN_THREAD_ID = "thread_id"
    private const val COLUMN_ADDRESS = "address"
    private const val COLUMN_BODY = "body"
    private const val COLUMN_DATE = "date"
    private const val COLUMN_DATE_SENT = "date_sent"
    private const val COLUMN_READ = "read"
    private const val COLUMN_SEEN = "seen"
    private const val COLUMN_TYPE = "type"
    private const val COLUMN_STATUS = "status"
    private const val COLUMN_SUB_ID = "sub_id"

    private val SMS_PROJECTION = arrayOf(
        COLUMN_ID,
        COLUMN_THREAD_ID,
        COLUMN_ADDRESS,
        COLUMN_BODY,
        COLUMN_DATE,
        COLUMN_READ,
        COLUMN_TYPE,
        COLUMN_STATUS,
        COLUMN_SUB_ID,
    )

    private data class SmsRow(
        val id: Long,
        val threadId: Long,
        val address: String,
        val body: String,
        val date: Long,
        val read: Boolean,
        val type: Int,
        val subId: Int,
    )

    private data class CachedContact(val name: String?, val photoUri: String?, val savedAt: Long)

    @Volatile
    private var simCache: Pair<Long, List<SimInfo>>? = null
    private val contactCache = ConcurrentHashMap<String, CachedContact>()
    private val requestCodes = AtomicInteger(2000)
    private const val CONTACT_CACHE_TTL_MS = 60_000L
    private const val SIM_CACHE_TTL_MS = 60_000L

    fun clearCaches() {
        contactCache.clear()
        simCache = null
    }

    /**
     * Reads SMS and (when the system stores it) MMS from the Telephony provider,
     * groups rows into threads and classifies each incoming message with Tela Shield
     * on this device. Outgoing MMS is sent through [sendMms]; downloading a missing
     * MMS from the carrier is still not implemented.
     */
    fun loadConversations(
        context: Context,
        shieldEnabled: Boolean,
        sensitivity: ShieldSensitivity = ShieldSensitivity.BALANCED,
    ): List<Conversation> {
        val resolver = context.applicationContext.contentResolver
        val cursor = resolver.query(
            Telephony.Sms.CONTENT_URI,
            SMS_PROJECTION,
            null,
            null,
            "$COLUMN_DATE ASC",
        ) ?: return emptyList()

        val rows = mutableListOf<SmsRow>()
        cursor.use { c ->
            val idIndex = c.getColumnIndex(COLUMN_ID)
            val threadIndex = c.getColumnIndex(COLUMN_THREAD_ID)
            val addressIndex = c.getColumnIndex(COLUMN_ADDRESS)
            val bodyIndex = c.getColumnIndex(COLUMN_BODY)
            val dateIndex = c.getColumnIndex(COLUMN_DATE)
            val readIndex = c.getColumnIndex(COLUMN_READ)
            val typeIndex = c.getColumnIndex(COLUMN_TYPE)
            val subIndex = c.getColumnIndex(COLUMN_SUB_ID)

            while (c.moveToNext()) {
                // One malformed provider row must never break the whole inbox.
                runCatching {
                    if (idIndex < 0 || typeIndex < 0) return@runCatching
                    val type = c.intOr(typeIndex)
                    if (type == TYPE_DRAFT) return@runCatching
                    val body = c.stringOrNull(bodyIndex).orEmpty()
                    if (body.isBlank()) return@runCatching
                    val rowId = c.longOr(idIndex)
                    if (rowId <= 0L) return@runCatching
                    val threadId = if (threadIndex < 0 || c.isNull(threadIndex)) {
                        rowId
                    } else {
                        c.longOr(threadIndex, rowId)
                    }
                    val address = c.stringOrNull(addressIndex)?.trim().orEmpty()
                    val date = c.longOr(dateIndex)
                    val read = c.intOr(readIndex) != 0
                    val subId = if (subIndex >= 0 && !c.isNull(subIndex)) {
                        c.intOr(subIndex, -1)
                    } else {
                        -1
                    }
                    rows.add(SmsRow(rowId, threadId, address, body, date, read, type, subId))
                }
            }
        }
        // Restore persisted delivery receipts for this process, and drop records whose
        // SMS row no longer exists in the provider.
        syncDeliveryRecords(context, rows.mapTo(HashSet()) { it.id })

        val sims = runCatching { activeSims(context) }.getOrDefault(emptyList())
        val now = System.currentTimeMillis()
        val adaptive = runCatching { ShieldLearning.load(context) }
            .getOrDefault(AdaptiveShieldProfile.EMPTY)
        val pinnedThreads = runCatching { ThreadPrefs.pinnedThreadIds(context) }
            .getOrDefault(emptySet())
        val blockedKeys = runCatching { SenderOverrides.blockedKeys(context) }
            .getOrDefault(emptySet())
        val trustedKeys = runCatching { SenderOverrides.trustedKeys(context) }
            .getOrDefault(emptySet())
        // Flow rule relabels (advisory). Fraud is never downgraded by an override.
        val categoryOverrides = runCatching { CategoryOverrideStore.all(context) }.getOrDefault(emptyMap())

        val threadMessages = LinkedHashMap<Long, MutableList<Message>>()
        val threadAddress = mutableMapOf<Long, String>()
        val threadSubscription = mutableMapOf<Long, Int>()

        rows.groupBy { it.threadId }.forEach { (threadId, threadRows) ->
            val address = threadRows.lastOrNull { it.address.isNotBlank() }?.address.orEmpty()
            threadAddress[threadId] = address
            threadSubscription[threadId] = threadRows.lastOrNull { it.subId >= 0 }?.subId ?: -1
            threadMessages[threadId] = threadRows.map { row ->
                runCatching {
                    toMessage(
                        row = row,
                        fallbackAddress = address,
                        shieldEnabled = shieldEnabled,
                        isContact = lookupContactName(context, address) != null,
                        trusted = SenderOverrides.normalizeKey(address).takeIf { it.isNotEmpty() }
                            ?.let { it in trustedKeys } == true,
                        adaptive = adaptive,
                        sensitivity = sensitivity,
                        now = now,
                    )
                }.getOrElse {
                    plainSmsMessage(row, now)
                }
            }.toMutableList()
        }

        runCatching { loadMmsRecords(context) }.getOrDefault(emptyList()).forEach { record ->
            val key = SenderOverrides.normalizeKey(record.senderAddress)
            if (key.isNotEmpty() && key in blockedKeys) return@forEach
            val messages = threadMessages.getOrPut(record.threadId) { mutableListOf() }
            runCatching {
                toMmsMessage(
                    record = record,
                    shieldEnabled = shieldEnabled,
                    isContact = lookupContactName(context, record.senderAddress) != null,
                    trusted = key.takeIf { it.isNotEmpty() }?.let { it in trustedKeys } == true,
                    adaptive = adaptive,
                    sensitivity = sensitivity,
                    now = now,
                )
            }.getOrNull()?.let { message ->
                messages.add(message)
                if (record.senderAddress.isNotBlank()) threadAddress[record.threadId] = record.senderAddress
                if (record.subscriptionId >= 0) threadSubscription[record.threadId] = record.subscriptionId
            }
        }

        val conversations = threadMessages.mapNotNull { (threadId, messages) ->
            val address = threadAddress[threadId].orEmpty()
            val key = SenderOverrides.normalizeKey(address)
            if (key.isNotEmpty() && key in blockedKeys) {
                return@mapNotNull null
            }
            val contact = if (address.isNotBlank()) lookupContactDetails(context, address) else null
            val contactName = contact?.first
            val latestSubId = threadSubscription[threadId] ?: -1
            val orderedMessages = messages.sortedBy { it.timestamp }
            if (orderedMessages.isEmpty()) return@mapNotNull null
            val shieldCategory = dominantCategory(orderedMessages)
            val override = categoryOverrides[threadId]
            val category = when {
                override == null -> shieldCategory
                shieldCategory == TelaCategory.FRAUD && override != TelaCategory.FRAUD -> shieldCategory
                else -> override
            }
            Conversation(
                id = "thread-$threadId",
                name = contactName ?: address.ifBlank { "Unknown sender" },
                address = address,
                avatarColorIndex = Math.floorMod(key.hashCode(), 6),
                category = category,
                messages = orderedMessages,
                unreadCount = orderedMessages.count { it.isUnread },
                isPinned = threadId in pinnedThreads,
                simLabel = simLabel(context, latestSubId, sims),
                categoryReason = orderedMessages.firstOrNull { it.flagReason != null }?.flagReason,
                threadId = threadId,
                subscriptionId = latestSubId,
                contactPhotoUri = contact?.second,
            )
        }.sortedByDescending { it.messages.lastOrNull()?.timestamp ?: 0L }

        return conversations
    }

    private fun toMessage(
        row: SmsRow,
        fallbackAddress: String,
        shieldEnabled: Boolean,
        isContact: Boolean,
        trusted: Boolean,
        adaptive: AdaptiveShieldProfile,
        sensitivity: ShieldSensitivity,
        now: Long,
    ): Message {
        val outgoing = row.type == TYPE_SENT || row.type == TYPE_OUTBOX ||
            row.type == TYPE_FAILED || row.type == TYPE_QUEUED
        var category = TelaCategory.PERSONAL
        var flagReason: String? = null
        if (!outgoing && shieldEnabled) {
            val verdict = runCatching {
                ShieldEngine.classify(
                    sender = row.address.ifBlank { fallbackAddress },
                    body = row.body,
                    isContact = isContact,
                    adaptive = adaptive,
                    sensitivity = sensitivity,
                )
            }.getOrNull()
            if (verdict != null) {
                if (trusted && verdict.category in setOf(TelaCategory.SPAM, TelaCategory.FRAUD)) {
                    // A trusted sender overrides only spam/fraud flags; OTP and transaction
                    // categories still work for their messages.
                    category = TelaCategory.PERSONAL
                } else {
                    category = verdict.category
                    if (verdict.isFlagged) flagReason = verdict.reasons.joinToString(" • ")
                }
            }
        }
        val delivery = if (outgoing) {
            runCatching { SmsDeliveryTracker.infoFor(row.id) }.getOrNull()
        } else {
            null
        }
        val providerState = when (row.type) {
            TYPE_OUTBOX, TYPE_QUEUED -> DeliveryState.SENDING
            TYPE_FAILED -> DeliveryState.FAILED
            else -> DeliveryState.SENT
        }
        val status = if (!outgoing) {
            DeliveryState.SENT
        } else {
            when {
                delivery == null -> providerState
                // The provider says the radio accepted it, but the terminal receipt was
                // lost (for example the process was killed mid-send): show Sent, not Sending.
                delivery.state == DeliveryState.SENDING && providerState != DeliveryState.SENDING ->
                    providerState
                else -> delivery.state
            }
        }
        val statusReason = if (outgoing) {
            when (status) {
                DeliveryState.FAILED -> delivery?.reason ?: "The phone could not send this SMS."
                DeliveryState.NOT_DELIVERED -> delivery?.reason ?: "Carrier reported not delivered."
                else -> null
            }
        } else {
            null
        }
        return Message(
            id = "sms-${row.id}",
            body = row.body,
            timeLabel = TelephonyFormatting.formatMessageTime(row.date, now),
            isOutgoing = outgoing,
            category = category,
            status = status,
            flagReason = flagReason,
            isUnread = !outgoing && !row.read,
            timestamp = row.date,
            threadId = row.threadId,
            statusReason = statusReason,
            deliveredAt = if (status == DeliveryState.DELIVERED) delivery?.deliveredAt else null,
            deliveryTracked = outgoing && delivery != null,
        )
    }

    private val MMS_PROJECTION = arrayOf(
        COLUMN_ID,
        COLUMN_THREAD_ID,
        "msg_box",
        "date",
        "date_sent",
        "read",
        "ct_t",
        "sub",
        COLUMN_SUB_ID,
    )

    private val MMS_PART_PROJECTION = arrayOf(
        COLUMN_ID,
        "mid",
        "ct",
        "name",
        "fn",
        "text",
    )

    /**
     * Reads MMS rows already stored by the system MMS provider. Outgoing MMS is
     * written by [sendMms] through the platform; Tela still does not download a
     * missing MMS from the carrier.
     */
    fun loadMmsRecords(context: Context, limit: Int = 1000): List<MmsRecord> {
        val app = context.applicationContext
        val resolver = app.contentResolver
        val cursor = resolver.query(
            Telephony.Mms.CONTENT_URI,
            MMS_PROJECTION,
            "msg_box <> ?",
            arrayOf(MmsMapping.MESSAGE_BOX_DRAFTS.toString()),
            "date ASC",
        ) ?: return emptyList()

        val baseRows = mutableListOf<MmsBaseRow>()
        cursor.use { c ->
            val idIndex = c.getColumnIndex(COLUMN_ID)
            val threadIndex = c.getColumnIndex(COLUMN_THREAD_ID)
            val boxIndex = c.getColumnIndex("msg_box")
            val dateIndex = c.getColumnIndex("date")
            val dateSentIndex = c.getColumnIndex("date_sent")
            val readIndex = c.getColumnIndex("read")
            val contentTypeIndex = c.getColumnIndex("ct_t")
            val subjectIndex = c.getColumnIndex("sub")
            val subIndex = c.getColumnIndex(COLUMN_SUB_ID)
            while (c.moveToNext() && baseRows.size < limit) {
                runCatching {
                    if (idIndex < 0) return@runCatching
                    val id = c.longOr(idIndex)
                    if (id <= 0L) return@runCatching
                    val box = c.intOr(boxIndex, -1)
                    if (!MmsMapping.shouldInclude(box)) return@runCatching
                    val threadId = if (threadIndex < 0 || c.isNull(threadIndex)) {
                        id
                    } else {
                        c.longOr(threadIndex, id)
                    }
                    val date = maxOf(c.longOr(dateIndex), c.longOr(dateSentIndex))
                    val read = c.intOr(readIndex) != 0
                    val contentType = c.stringOrNull(contentTypeIndex).orEmpty()
                    val subject = c.stringOrNull(subjectIndex).orEmpty()
                    val subId = if (subIndex >= 0 && !c.isNull(subIndex)) {
                        c.intOr(subIndex, -1)
                    } else {
                        -1
                    }
                    baseRows += MmsBaseRow(id, threadId, box, date, read, contentType, subject, subId)
                }
            }
        }
        if (baseRows.isEmpty()) return emptyList()

        val ids = baseRows.map { it.id }
        val partsByMessage = loadMmsParts(app, ids)
        return baseRows.map { row ->
            val participants = loadMmsParticipants(app, row.id)
            val parts = partsByMessage[row.id].orEmpty()
            val text = MmsMapping.bodyFromParts(
                textParts = parts.filter { it.isText }.mapNotNull { it.text?.takeIf { value -> value.isNotBlank() } },
                subject = row.subject,
            )
            MmsRecord(
                id = row.id,
                threadId = row.threadId,
                messageBox = row.messageBox,
                date = row.date,
                read = row.read,
                contentType = row.contentType,
                subject = row.subject,
                subscriptionId = row.subscriptionId,
                senderAddress = MmsMapping.senderAddress(participants),
                participants = participants,
                text = text,
                attachments = MmsMapping.attachments(parts),
            )
        }
    }

    private data class MmsBaseRow(
        val id: Long,
        val threadId: Long,
        val messageBox: Int,
        val date: Long,
        val read: Boolean,
        val contentType: String,
        val subject: String,
        val subscriptionId: Int,
    )

    @SuppressLint("NewApi")
    private fun loadMmsParts(context: Context, messageIds: List<Long>): Map<Long, List<MmsPartInfo>> {
        if (messageIds.isEmpty()) return emptyMap()
        val result = mutableMapOf<Long, MutableList<MmsPartInfo>>()
        messageIds.chunked(200).forEach { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            runCatching {
                context.contentResolver.query(
                    Telephony.Mms.Part.CONTENT_URI,
                    MMS_PART_PROJECTION,
                    "mid IN ($placeholders)",
                    chunk.map(Long::toString).toTypedArray(),
                    "mid ASC, seq ASC",
                )?.use { cursor ->
                    val idIndex = cursor.getColumnIndexOrThrow(COLUMN_ID)
                    val midIndex = cursor.getColumnIndexOrThrow("mid")
                    val contentTypeIndex = cursor.getColumnIndexOrThrow("ct")
                    val nameIndex = cursor.getColumnIndexOrThrow("name")
                    val filenameIndex = cursor.getColumnIndexOrThrow("fn")
                    val textIndex = cursor.getColumnIndexOrThrow("text")
                    while (cursor.moveToNext()) {
                        val part = MmsPartInfo(
                            id = cursor.getLong(idIndex),
                            messageId = cursor.getLong(midIndex),
                            contentType = cursor.getString(contentTypeIndex).orEmpty(),
                            name = cursor.getString(nameIndex)?.takeIf { it.isNotBlank() },
                            filename = cursor.getString(filenameIndex)?.takeIf { it.isNotBlank() },
                            text = cursor.getString(textIndex)?.takeIf { it.isNotBlank() },
                        )
                        result.getOrPut(part.messageId) { mutableListOf() }.add(part)
                    }
                }
            }
        }
        return result
    }

    @SuppressLint("NewApi")
    private fun loadMmsParticipants(context: Context, messageId: Long): List<String> {
        val uri = Telephony.Mms.Addr.getAddrUriForMessage(messageId.toString())
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf("address", "type"),
                null,
                null,
                null,
            )?.use { cursor ->
                val addressIndex = cursor.getColumnIndexOrThrow("address")
                val typeIndex = cursor.getColumnIndexOrThrow("type")
                val rows = mutableListOf<Pair<Int, String>>()
                while (cursor.moveToNext()) {
                    val address = cursor.getString(addressIndex)?.trim().orEmpty()
                    if (address.isBlank()) continue
                    val type = if (!cursor.isNull(typeIndex)) cursor.getInt(typeIndex) else 0
                    rows += type to address
                }
                // Prefer the sender type (137), then recipients (151/153), then any address.
                rows.sortedBy { (type, _) ->
                    when (type) {
                        137 -> 0
                        151 -> 1
                        153 -> 2
                        else -> 3
                    }
                }.map { it.second }.distinct()
            }.orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun toMmsMessage(
        record: MmsRecord,
        shieldEnabled: Boolean,
        isContact: Boolean,
        trusted: Boolean,
        adaptive: AdaptiveShieldProfile,
        sensitivity: ShieldSensitivity,
        now: Long,
    ): Message {
        val outgoing = MmsMapping.isOutgoing(record.messageBox)
        var category = TelaCategory.PERSONAL
        var flagReason: String? = null
        if (!outgoing && shieldEnabled) {
            val verdict = runCatching {
                ShieldEngine.classify(
                    sender = record.senderAddress,
                    body = record.text.ifBlank { record.subject },
                    isContact = isContact,
                    adaptive = adaptive,
                    sensitivity = sensitivity,
                )
            }.getOrNull()
            if (verdict != null) {
                if (trusted && verdict.category in setOf(TelaCategory.SPAM, TelaCategory.FRAUD)) {
                    category = TelaCategory.PERSONAL
                } else {
                    category = verdict.category
                    if (verdict.isFlagged) flagReason = verdict.reasons.joinToString(" • ")
                }
            }
        }
        val body = record.text.ifBlank {
            if (record.hasAttachments()) MmsMapping.previewFallback(record.messageBox) else ""
        }
        val status = if (outgoing) {
            MmsMapping.deliveryStateFor(record.messageBox)
        } else {
            DeliveryState.SENT
        }
        return Message(
            id = "mms-${record.id}",
            body = body,
            timeLabel = TelephonyFormatting.formatMessageTime(record.date, now),
            isOutgoing = outgoing,
            category = category,
            status = status,
            statusReason = if (outgoing) MmsMapping.failureReasonFor(record.messageBox) else null,
            flagReason = flagReason,
            isUnread = !outgoing && !record.read,
            timestamp = record.date,
            threadId = record.threadId,
            isMms = true,
            attachments = record.attachments,
            mmsContentType = record.contentType.takeIf { it.isNotBlank() },
            participants = record.participants,
        )
    }

    private fun MmsRecord.hasAttachments(): Boolean = attachments.isNotEmpty()

    /** Last-resort mapping so a real SMS row still renders if an optional feature fails. */
    private fun plainSmsMessage(row: SmsRow, now: Long): Message {
        val outgoing = row.type == TYPE_SENT || row.type == TYPE_OUTBOX ||
            row.type == TYPE_FAILED || row.type == TYPE_QUEUED
        return Message(
            id = "sms-${row.id}",
            body = row.body,
            timeLabel = runCatching { TelephonyFormatting.formatMessageTime(row.date, now) }
                .getOrDefault(""),
            isOutgoing = outgoing,
            category = TelaCategory.PERSONAL,
            status = when (row.type) {
                TYPE_OUTBOX, TYPE_QUEUED -> DeliveryState.SENDING
                TYPE_FAILED -> DeliveryState.FAILED
                else -> DeliveryState.SENT
            },
            isUnread = !outgoing && !row.read,
            timestamp = row.date,
            threadId = row.threadId,
        )
    }

    private fun Cursor.intOr(index: Int, default: Int = 0): Int =
        if (index >= 0 && !isNull(index)) {
            runCatching { getInt(index) }.getOrDefault(default)
        } else {
            default
        }

    private fun Cursor.longOr(index: Int, default: Long = 0L): Long =
        if (index >= 0 && !isNull(index)) {
            runCatching { getLong(index) }.getOrDefault(default)
        } else {
            default
        }

    private fun Cursor.stringOrNull(index: Int): String? =
        if (index >= 0 && !isNull(index)) {
            runCatching { getString(index) }.getOrNull()
        } else {
            null
        }

    private fun syncDeliveryRecords(context: Context, existingRowIds: Set<Long>) {
        runCatching {
            val app = context.applicationContext
            val stored = DeliveryReportStore.all(app)
            if (stored.isEmpty()) return@runCatching
            SmsDeliveryTracker.hydrate(stored)
            val stale = stored.keys.filter { it !in existingRowIds }
            if (stale.isNotEmpty()) {
                stale.forEach(SmsDeliveryTracker::clearRow)
                DeliveryReportStore.remove(app, stale)
            }
        }
    }

    private fun clearDeliveryRecords(context: Context, rowIds: Collection<Long>) {
        val ids = rowIds.filter { it > 0L }.distinct()
        if (ids.isEmpty()) return
        ids.forEach(SmsDeliveryTracker::clearRow)
        runCatching { DeliveryReportStore.remove(context.applicationContext, ids) }
    }

    /** Inserts one incoming SMS into the provider as the default SMS app. */
    fun insertIncoming(
        context: Context,
        address: String,
        body: String,
        timestamp: Long,
        subscriptionId: Int,
    ): Long {
        val app = context.applicationContext
        val threadId = Telephony.Threads.getOrCreateThreadId(app, address)
        val values = ContentValues().apply {
            put(COLUMN_ADDRESS, address)
            put(COLUMN_BODY, body)
            put(COLUMN_DATE, timestamp)
            put(COLUMN_DATE_SENT, timestamp)
            put(COLUMN_READ, 0)
            put(COLUMN_SEEN, 0)
            put(COLUMN_TYPE, TYPE_INBOX)
            put(COLUMN_STATUS, -1)
            put(COLUMN_THREAD_ID, threadId)
            if (subscriptionId >= 0) put(COLUMN_SUB_ID, subscriptionId)
        }
        val uri = app.contentResolver.insert(Telephony.Sms.CONTENT_URI, values)
            ?: throw IllegalStateException("Could not save the incoming SMS.")
        contactCache.remove(SenderOverrides.normalizeKey(address))
        return uri.lastPathSegment?.toLongOrNull() ?: -1L
    }

    /**
     * Saves an outgoing row in the provider and hands the message to SmsManager.
     * PendingIntents update the row and [SmsDeliveryTracker] with real sent and
     * delivery reports.
     */
    fun sendSms(
        context: Context,
        address: String,
        body: String,
        existingThreadId: Long?,
        requestedSubscriptionId: Int,
    ): SendReceipt {
        val app = context.applicationContext
        if (!TelephonyPermissions.isDefaultSmsApp(app) || !TelephonyPermissions.hasCoreSmsPermissions(app)) {
            throw IllegalStateException("Set Tela as your default SMS app and allow SMS permissions first.")
        }
        if (address.isBlank()) throw IllegalArgumentException("Add a phone number before sending.")
        if (body.isBlank()) throw IllegalArgumentException("Message is empty.")

        val subId = resolveSubscriptionId(app, requestedSubscriptionId)
        val manager = smsManagerFor(app, subId)
        val parts = manager.divideMessage(body)
        if (parts.isNullOrEmpty()) throw IllegalArgumentException("Message is empty.")
        val threadId = existingThreadId ?: Telephony.Threads.getOrCreateThreadId(app, address)
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put(COLUMN_ADDRESS, address)
            put(COLUMN_BODY, body)
            put(COLUMN_DATE, now)
            put(COLUMN_DATE_SENT, now)
            put(COLUMN_READ, 1)
            put(COLUMN_SEEN, 1)
            put(COLUMN_TYPE, TYPE_OUTBOX)
            put(COLUMN_STATUS, STATUS_PENDING)
            put(COLUMN_THREAD_ID, threadId)
            if (subId >= 0) put(COLUMN_SUB_ID, subId)
        }
        val uri = app.contentResolver.insert(Telephony.Sms.CONTENT_URI, values)
            ?: throw IllegalStateException("Could not save the outgoing SMS.")
        val rowId = uri.lastPathSegment?.toLongOrNull()
            ?: throw IllegalStateException("Could not save the outgoing SMS.")
        SmsDeliveryTracker.register(rowId, parts.size, now)
        runCatching {
            SmsDeliveryTracker.infoFor(rowId)?.let { DeliveryReportStore.put(app, rowId, it) }
        }

        try {
            if (parts.size == 1) {
                manager.sendTextMessage(
                    address,
                    null,
                    body,
                    receiptPendingIntent(app, SmsStatusReceiver.ACTION_SMS_SENT, rowId, 0),
                    receiptPendingIntent(app, SmsStatusReceiver.ACTION_SMS_DELIVERED, rowId, 0),
                )
            } else {
                val sentIntents = ArrayList<PendingIntent>(parts.size)
                val deliveryIntents = ArrayList<PendingIntent>(parts.size)
                parts.indices.forEach { index ->
                    sentIntents.add(receiptPendingIntent(app, SmsStatusReceiver.ACTION_SMS_SENT, rowId, index))
                    deliveryIntents.add(receiptPendingIntent(app, SmsStatusReceiver.ACTION_SMS_DELIVERED, rowId, index))
                }
                manager.sendMultipartTextMessage(address, null, parts, sentIntents, deliveryIntents)
            }
        } catch (error: Exception) {
            SmsDeliveryTracker.markFailed(rowId, "The phone could not send this SMS.", now)
            runCatching {
                SmsDeliveryTracker.infoFor(rowId)?.let { DeliveryReportStore.put(app, rowId, it) }
            }
            markRowFailed(app, rowId)
            throw IllegalStateException(error.message ?: "The phone could not send this SMS.", error)
        }
        return SendReceipt(rowId = rowId, threadId = threadId, subscriptionId = subId)
    }

    private fun receiptPendingIntent(
        context: Context,
        action: String,
        rowId: Long,
        partIndex: Int,
    ): PendingIntent {
        val intent = Intent(context, SmsStatusReceiver::class.java).apply {
            this.action = action
            putExtra(SmsStatusReceiver.EXTRA_ROW_ID, rowId)
            putExtra(SmsStatusReceiver.EXTRA_PART_INDEX, partIndex)
        }
        val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        return PendingIntent.getBroadcast(
            context,
            requestCodes.incrementAndGet(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag,
        )
    }

    private fun markRowFailed(context: Context, rowId: Long) {
        val values = ContentValues().apply {
            put(COLUMN_TYPE, TYPE_FAILED)
            put(COLUMN_STATUS, STATUS_FAILED)
        }
        runCatching {
            context.contentResolver.update(
                Telephony.Sms.CONTENT_URI,
                values,
                "$COLUMN_ID = ?",
                arrayOf(rowId.toString()),
            )
        }
    }

    /**
     * Composes an MMS (optional text plus prepared photo parts) and hands it to
     * Android's system MMS service with [SmsManager.sendMultimediaMessage]. Tela
     * never talks to the carrier MMSC itself: the platform reads the staged PDU,
     * uploads it over the carrier's MMS APN and persists the outgoing row here
     * (sent or failed) because Tela is the default SMS app.
     *
     * [MmsStatusReceiver] receives the send report, cleans up the staged file and
     * refreshes open screens. Throws [IllegalStateException] / [IllegalArgumentException]
     * with a plain-English reason the caller can show.
     */
    fun sendMms(
        context: Context,
        address: String,
        body: String,
        attachments: List<MmsAttachmentPrep.Prepared> = emptyList(),
        requestedSubscriptionId: Int,
    ): MmsSendReceipt {
        val app = context.applicationContext
        if (!TelephonyPermissions.isDefaultSmsApp(app) || !TelephonyPermissions.hasCoreSmsPermissions(app)) {
            throw IllegalStateException("Set Tela as your default SMS app and allow SMS permissions first.")
        }
        val recipient = address.trim()
        if (recipient.isEmpty()) throw IllegalArgumentException("Add a phone number before sending.")
        val text = body.trim()
        if (text.isEmpty() && attachments.isEmpty()) {
            throw IllegalArgumentException("Message is empty.")
        }

        val subId = resolveSubscriptionId(app, requestedSubscriptionId)
        val request = MmsSendRequest(
            transactionId = UUID.randomUUID().toString().replace("-", ""),
            to = listOf(recipient),
            from = null,
            subject = null,
            dateSeconds = System.currentTimeMillis() / 1000L,
            parts = buildMmsParts(text, attachments),
        )
        val pdu = runCatching { MmsPdu.compose(request) }.getOrElse { error ->
            throw IllegalStateException(
                error.message ?: "The phone could not compose this MMS.",
                error,
            )
        }
        val staged = runCatching { MmsPduStaging.stage(app, pdu) }.getOrElse { error ->
            throw IllegalStateException(
                error.message ?: "The phone could not prepare this MMS.",
                error,
            )
        }
        runCatching { MmsPduStaging.verifyReadable(app, staged) }.onFailure { error ->
            MmsPduStaging.release(app, staged)
            throw IllegalStateException(
                error.message ?: "The phone could not prepare this MMS.",
                error,
            )
        }
        try {
            smsManagerFor(app, subId).sendMultimediaMessage(
                app,
                staged.uri,
                null,
                null,
                mmsReceiptPendingIntent(app, staged),
            )
        } catch (error: Exception) {
            MmsPduStaging.release(app, staged)
            throw IllegalStateException(
                error.message ?: "The phone could not send this MMS.",
                error,
            )
        }
        val threadId = Telephony.Threads.getOrCreateThreadId(app, recipient)
        return MmsSendReceipt(threadId = threadId, subscriptionId = subId)
    }

    private fun buildMmsParts(
        text: String,
        attachments: List<MmsAttachmentPrep.Prepared>,
    ): List<MmsPart> = buildList {
        if (text.isNotEmpty()) {
            add(
                MmsPart(
                    contentType = "text/plain",
                    data = text.toByteArray(Charsets.UTF_8),
                    name = "text.txt",
                    contentId = "text.txt",
                    contentLocation = "text.txt",
                    charset = MmsPdu.CHARSET_UTF8,
                ),
            )
        }
        attachments.forEach { attachment ->
            add(
                MmsPart(
                    contentType = attachment.contentType,
                    data = attachment.bytes,
                    name = attachment.name,
                    contentId = attachment.name,
                    contentLocation = attachment.name,
                ),
            )
        }
    }

    private fun mmsReceiptPendingIntent(
        context: Context,
        staged: MmsPduStaging.Staged,
    ): PendingIntent {
        val intent = Intent(context, MmsStatusReceiver::class.java).apply {
            action = MmsStatusReceiver.ACTION_MMS_SENT
            putExtra(MmsStatusReceiver.EXTRA_PDU_PATH, staged.file.absolutePath)
        }
        val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        return PendingIntent.getBroadcast(
            context,
            requestCodes.incrementAndGet(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag,
        )
    }

    /** Text and attachment bytes of a stored MMS, used to resend a failed message. */
    data class MmsResendContent(
        val body: String,
        val attachments: List<MmsAttachmentPrep.Prepared>,
    )

    /**
     * Reads a stored MMS back out of the provider so a failed send can be retried
     * with the same text and photos. Returns null when the row or its parts are
     * gone, in which case the caller should tell the user instead of pretending.
     */
    fun loadMmsForResend(context: Context, messageId: Long): MmsResendContent? {
        if (messageId <= 0L) return null
        val app = context.applicationContext
        val record = runCatching { loadMmsRecords(app) }.getOrDefault(emptyList())
            .firstOrNull { it.id == messageId }
            ?: return null
        val attachments = record.attachments.mapNotNull { attachment ->
            val bytes = runCatching {
                app.contentResolver.openInputStream(MmsParts.partUri(attachment.partId))
                    ?.use { it.readBytes() }
            }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                null
            } else {
                MmsAttachmentPrep.Prepared(
                    bytes = bytes,
                    contentType = attachment.contentType.ifBlank { "application/octet-stream" },
                    name = attachment.name?.takeIf { it.isNotBlank() } ?: "photo.jpg",
                )
            }
        }
        if (record.text.isBlank() && attachments.isEmpty()) return null
        return MmsResendContent(body = record.text, attachments = attachments)
    }

    @Suppress("DEPRECATION")
    private fun smsManagerFor(context: Context, subscriptionId: Int): SmsManager {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val base = context.getSystemService(SmsManager::class.java) ?: SmsManager.getDefault()
            if (subscriptionId >= 0) base.createForSubscriptionId(subscriptionId) else base
        } else {
            if (subscriptionId >= 0) {
                SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
            } else {
                SmsManager.getDefault()
            }
        }
    }

    private fun resolveSubscriptionId(context: Context, requested: Int): Int {
        val sims = activeSims(context)
        if (requested >= 0 && (sims.isEmpty() || sims.any { it.subscriptionId == requested })) {
            return requested
        }
        return TelephonyPermissions.defaultSmsSubscriptionId(context)
    }

    fun markThreadRead(context: Context, threadId: Long) {
        val values = ContentValues().apply {
            put(COLUMN_READ, 1)
            put(COLUMN_SEEN, 1)
        }
        context.applicationContext.contentResolver.update(
            Telephony.Sms.CONTENT_URI,
            values,
            "$COLUMN_THREAD_ID = ? AND $COLUMN_READ = 0",
            arrayOf(threadId.toString()),
        )
        runCatching {
            context.applicationContext.contentResolver.update(
                Telephony.Mms.CONTENT_URI,
                values,
                "$COLUMN_THREAD_ID = ? AND read = 0",
                arrayOf(threadId.toString()),
            )
        }
    }

    fun deleteThread(context: Context, threadId: Long): Int {
        val app = context.applicationContext
        val rowIds = mutableListOf<Long>()
        runCatching {
            app.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf(COLUMN_ID),
                "$COLUMN_THREAD_ID = ?",
                arrayOf(threadId.toString()),
                null,
            )?.use { cursor ->
                while (cursor.moveToNext()) rowIds += cursor.getLong(0)
            }
        }
        val deleted = app.contentResolver.delete(
            Telephony.Sms.CONTENT_URI,
            "$COLUMN_THREAD_ID = ?",
            arrayOf(threadId.toString()),
        )
        clearDeliveryRecords(app, rowIds)
        val mmsRowIds = mutableListOf<Long>()
        runCatching {
            app.contentResolver.query(
                Telephony.Mms.CONTENT_URI,
                arrayOf(COLUMN_ID),
                "$COLUMN_THREAD_ID = ?",
                arrayOf(threadId.toString()),
                null,
            )?.use { cursor ->
                while (cursor.moveToNext()) mmsRowIds += cursor.getLong(0)
            }
        }
        val mmsDeleted = deleteMmsMessages(app, mmsRowIds)
        return deleted + mmsDeleted
    }

    /** Deletes one SMS row (used by notification actions and OTP auto-delete). */
    fun deleteMessage(context: Context, rowId: Long): Int {
        if (rowId <= 0L) return 0
        val app = context.applicationContext
        clearDeliveryRecords(app, listOf(rowId))
        return app.contentResolver.delete(
            Telephony.Sms.CONTENT_URI,
            "$COLUMN_ID = ?",
            arrayOf(rowId.toString()),
        )
    }

    /** Deletes many SMS rows in safe SQLite-sized chunks. */
    fun deleteMessages(context: Context, rowIds: Collection<Long>): Int {
        val ids = rowIds.filter { it > 0L }.distinct()
        if (ids.isEmpty()) return 0
        val app = context.applicationContext
        val resolver = app.contentResolver
        clearDeliveryRecords(app, ids)
        var deleted = 0
        ids.chunked(500).forEach { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            deleted += resolver.delete(
                Telephony.Sms.CONTENT_URI,
                "$COLUMN_ID IN ($placeholders)",
                chunk.map(Long::toString).toTypedArray(),
            )
        }
        return deleted
    }

    /**
     * Deletes MMS rows from the system MMS provider, including their part rows
     * (and the stored part files), their address rows and any local copy Tela made
     * of a part for opening. Returns the number of message rows deleted.
     *
     * The MMS part and addr URIs are flagged NewApi by lint, but the provider has
     * served these paths since API 19; the rest of the MMS read path suppresses the
     * same check.
     */
    @SuppressLint("NewApi")
    fun deleteMmsMessages(context: Context, rowIds: Collection<Long>): Int {
        val ids = rowIds.filter { it > 0L }.distinct()
        if (ids.isEmpty()) return 0
        val app = context.applicationContext
        val resolver = app.contentResolver
        val partIds = mutableListOf<Long>()
        ids.chunked(200).forEach { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            runCatching {
                resolver.query(
                    Telephony.Mms.Part.CONTENT_URI,
                    arrayOf(COLUMN_ID),
                    "mid IN ($placeholders)",
                    chunk.map(Long::toString).toTypedArray(),
                    null,
                )?.use { cursor ->
                    val index = cursor.getColumnIndexOrThrow(COLUMN_ID)
                    while (cursor.moveToNext()) partIds += cursor.getLong(index)
                }
            }
        }
        var deleted = 0
        ids.forEach { id ->
            runCatching {
                resolver.delete(
                    Telephony.Mms.Part.CONTENT_URI,
                    "mid = ?",
                    arrayOf(id.toString()),
                )
            }
            runCatching {
                resolver.delete(
                    Telephony.Mms.Addr.getAddrUriForMessage(id.toString()),
                    null,
                    null,
                )
            }
            deleted += runCatching {
                resolver.delete(
                    Telephony.Mms.CONTENT_URI,
                    "$COLUMN_ID = ?",
                    arrayOf(id.toString()),
                )
            }.getOrDefault(0)
        }
        MmsParts.clearPartCache(app, partIds)
        return deleted
    }

    /**
     * Restores messages from an encrypted Clean Slate backup into the Telephony
     * provider. Existing rows with the same address, body, timestamp and direction
     * are skipped so importing a backup twice does not duplicate messages.
     */
    fun restoreConversations(
        context: Context,
        conversations: List<BackupConversation>,
    ): RestoreResult {
        val app = context.applicationContext
        if (!TelephonyPermissions.isDefaultSmsApp(app) || !TelephonyPermissions.hasCoreSmsPermissions(app)) {
            throw IllegalStateException("Set Tela as your default SMS app and allow SMS permissions before restoring.")
        }
        val existing = existingMessageSignatures(app)
        var restoredThreads = 0
        var restoredMessages = 0
        var duplicates = 0
        conversations.forEach { conversation ->
            val address = conversation.address.trim()
            if (address.isEmpty()) return@forEach
            var threadRestored = false
            val threadId = Telephony.Threads.getOrCreateThreadId(app, address)
            conversation.messages.forEach { message ->
                if (message.body.isBlank()) return@forEach
                val timestamp = if (message.timestamp > 0L) message.timestamp else System.currentTimeMillis()
                val signature = messageSignature(address, message.body, timestamp, message.isOutgoing)
                if (!existing.add(signature)) {
                    duplicates++
                    return@forEach
                }
                val values = ContentValues().apply {
                    put(COLUMN_ADDRESS, address)
                    put(COLUMN_BODY, message.body)
                    put(COLUMN_DATE, timestamp)
                    put(COLUMN_DATE_SENT, timestamp)
                    put(COLUMN_READ, 1)
                    put(COLUMN_SEEN, 1)
                    put(COLUMN_TYPE, if (message.isOutgoing) TYPE_SENT else TYPE_INBOX)
                    put(COLUMN_STATUS, STATUS_COMPLETE)
                    put(COLUMN_THREAD_ID, threadId)
                }
                val inserted = runCatching { app.contentResolver.insert(Telephony.Sms.CONTENT_URI, values) }
                    .getOrNull() != null
                if (inserted) {
                    restoredMessages++
                    threadRestored = true
                }
            }
            if (threadRestored) restoredThreads++
        }
        clearCaches()
        return RestoreResult(
            conversationsRestored = restoredThreads,
            messagesRestored = restoredMessages,
            duplicatesSkipped = duplicates,
        )
    }

    private fun existingMessageSignatures(context: Context): MutableSet<String> {
        val signatures = mutableSetOf<String>()
        runCatching {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf(COLUMN_ADDRESS, COLUMN_BODY, COLUMN_DATE, COLUMN_TYPE),
                null,
                null,
                null,
            )?.use { cursor ->
                val addressIndex = cursor.getColumnIndexOrThrow(COLUMN_ADDRESS)
                val bodyIndex = cursor.getColumnIndexOrThrow(COLUMN_BODY)
                val dateIndex = cursor.getColumnIndexOrThrow(COLUMN_DATE)
                val typeIndex = cursor.getColumnIndexOrThrow(COLUMN_TYPE)
                while (cursor.moveToNext()) {
                    val address = cursor.getString(addressIndex).orEmpty()
                    val body = cursor.getString(bodyIndex).orEmpty()
                    val date = cursor.getLong(dateIndex)
                    val outgoing = cursor.getInt(typeIndex) in setOf(
                        TYPE_SENT, TYPE_OUTBOX, TYPE_FAILED, TYPE_QUEUED,
                    )
                    signatures += messageSignature(address, body, date, outgoing)
                }
            }
        }
        return signatures
    }

    private fun messageSignature(address: String, body: String, timestamp: Long, outgoing: Boolean): String =
        "${SenderOverrides.normalizeKey(address)}|$timestamp|$outgoing|$body"

    /**
     * Selective Clean Slate: deletes incoming SMS that Shield classifies into one of
     * [categories]. Used for OTP-only cleanup and spam/promotion cleanup.
     */
    fun deleteIncomingByCategory(
        context: Context,
        categories: Set<TelaCategory>,
        shieldEnabled: Boolean,
        beforeMs: Long? = null,
        sensitivity: ShieldSensitivity = ShieldSensitivity.BALANCED,
    ): CategoryDeleteResult {
        if (categories.isEmpty()) return CategoryDeleteResult(0, 0)
        if (!shieldEnabled && categories.any { it != TelaCategory.OTP }) {
            return CategoryDeleteResult(0, 0)
        }
        val app = context.applicationContext
        val cursor = app.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(COLUMN_ID, COLUMN_THREAD_ID, COLUMN_ADDRESS, COLUMN_BODY, COLUMN_DATE),
            "$COLUMN_TYPE = ?",
            arrayOf(TYPE_INBOX.toString()),
            null,
        ) ?: return CategoryDeleteResult(0, 0)
        val adaptive = runCatching { ShieldLearning.load(app) }
            .getOrDefault(AdaptiveShieldProfile.EMPTY)
        val trustedKeys = runCatching { SenderOverrides.trustedKeys(app) }
            .getOrDefault(emptySet())
        val matchedIds = mutableListOf<Long>()
        val threadIds = mutableSetOf<Long>()
        cursor.use { c ->
            val idIndex = c.getColumnIndex(COLUMN_ID)
            val threadIndex = c.getColumnIndex(COLUMN_THREAD_ID)
            val addressIndex = c.getColumnIndex(COLUMN_ADDRESS)
            val bodyIndex = c.getColumnIndex(COLUMN_BODY)
            val dateIndex = c.getColumnIndex(COLUMN_DATE)
            while (c.moveToNext()) {
                runCatching {
                    if (idIndex < 0) return@runCatching
                    if (beforeMs != null && c.longOr(dateIndex) > beforeMs) return@runCatching
                    val address = c.stringOrNull(addressIndex).orEmpty()
                    val body = c.stringOrNull(bodyIndex).orEmpty()
                    if (body.isBlank()) return@runCatching
                    val isContact = lookupContactName(app, address) != null
                    var category = TelaCategory.PERSONAL
                    if (shieldEnabled || TelaCategory.OTP in categories) {
                        category = runCatching {
                            ShieldEngine.classify(
                                sender = address,
                                body = body,
                                isContact = isContact,
                                adaptive = adaptive,
                                sensitivity = sensitivity,
                            ).category
                        }.getOrDefault(TelaCategory.PERSONAL)
                        if (category in setOf(TelaCategory.SPAM, TelaCategory.FRAUD) &&
                            SenderOverrides.normalizeKey(address) in trustedKeys
                        ) {
                            category = TelaCategory.PERSONAL
                        }
                    }
                    if (category in categories) {
                        matchedIds += c.longOr(idIndex)
                        if (threadIndex >= 0 && !c.isNull(threadIndex)) {
                            threadIds += c.longOr(threadIndex)
                        }
                    }
                }
            }
        }
        val deleted = deleteMessages(app, matchedIds) + deleteIncomingMmsByCategory(
            context = app,
            categories = categories,
            shieldEnabled = shieldEnabled,
            beforeMs = beforeMs,
            trustedKeys = trustedKeys,
            adaptive = adaptive,
            sensitivity = sensitivity,
        ).let { result ->
            threadIds += result.affectedThreadIds
            result.messagesDeleted
        }
        return CategoryDeleteResult(
            messagesDeleted = deleted,
            conversationsAffected = threadIds.size,
        )
    }

    private data class MmsCategoryDelete(
        val messagesDeleted: Int,
        val affectedThreadIds: Set<Long>,
    )

    private fun deleteIncomingMmsByCategory(
        context: Context,
        categories: Set<TelaCategory>,
        shieldEnabled: Boolean,
        beforeMs: Long?,
        trustedKeys: Set<String>,
        adaptive: AdaptiveShieldProfile,
        sensitivity: ShieldSensitivity,
    ): MmsCategoryDelete {
        if (categories.isEmpty()) return MmsCategoryDelete(0, emptySet())
        val app = context.applicationContext
        val records = runCatching { loadMmsRecords(app) }.getOrDefault(emptyList())
        val matchedIds = mutableListOf<Long>()
        val threadIds = mutableSetOf<Long>()
        records.forEach { record ->
            if (MmsMapping.isOutgoing(record.messageBox)) return@forEach
            if (beforeMs != null && record.date > beforeMs) return@forEach
            if (record.text.isBlank() && record.subject.isBlank() && record.attachments.isEmpty()) return@forEach
            val key = SenderOverrides.normalizeKey(record.senderAddress)
            var category = TelaCategory.PERSONAL
            if (shieldEnabled || TelaCategory.OTP in categories) {
                category = runCatching {
                    ShieldEngine.classify(
                        sender = record.senderAddress,
                        body = record.text.ifBlank { record.subject },
                        isContact = lookupContactName(app, record.senderAddress) != null,
                        adaptive = adaptive,
                        sensitivity = sensitivity,
                    ).category
                }.getOrDefault(TelaCategory.PERSONAL)
                if (category in setOf(TelaCategory.SPAM, TelaCategory.FRAUD) && key in trustedKeys) {
                    category = TelaCategory.PERSONAL
                }
            }
            if (category in categories) {
                matchedIds += record.id
                threadIds += record.threadId
            }
        }
        if (matchedIds.isEmpty()) return MmsCategoryDelete(0, emptySet())
        val deleted = deleteMmsMessages(app, matchedIds)
        return MmsCategoryDelete(deleted, threadIds)
    }

    /** Clean Slate: permanently removes all SMS and MMS rows from the Telephony store. */
    fun deleteAllMessages(context: Context): Int {
        val app = context.applicationContext
        val resolver = app.contentResolver
        val smsDeleted = resolver.delete(Telephony.Sms.CONTENT_URI, null, null)
        runCatching { resolver.delete(Telephony.Mms.CONTENT_URI, null, null) }
        MmsParts.clearAll(app)
        SmsDeliveryTracker.clear()
        runCatching { DeliveryReportStore.clear(app) }
        return smsDeleted
    }

    fun lookupContactName(context: Context, address: String): String? =
        lookupContactDetails(context, address)?.first

    private fun lookupContactDetails(context: Context, address: String): Pair<String?, String?>? {
        val trimmed = address.trim()
        if (trimmed.isEmpty() || !TelephonyPermissions.canReadContacts(context)) return null
        val key = SenderOverrides.normalizeKey(trimmed)
        if (key.isEmpty()) return null
        val now = System.currentTimeMillis()
        contactCache[key]?.let { cached ->
            if (now - cached.savedAt < CONTACT_CACHE_TTL_MS) {
                return if (cached.name == null && cached.photoUri == null) null else cached.name to cached.photoUri
            }
        }
        val details = try {
            val uri = ContactsContract.PhoneLookup.CONTENT_FILTER_URI.buildUpon()
                .appendPath(trimmed)
                .build()
            context.applicationContext.contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.PhoneLookup.DISPLAY_NAME,
                    ContactsContract.PhoneLookup.PHOTO_URI,
                ),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = if (cursor.isNull(0)) null else cursor.getString(0)?.takeIf { it.isNotBlank() }
                    val photo = if (cursor.isNull(1)) null else cursor.getString(1)?.takeIf { it.isNotBlank() }
                    if (name != null || photo != null) name to photo else null
                } else null
            }
        } catch (error: SecurityException) {
            return null
        } catch (error: Exception) {
            null
        }
        contactCache[key] = CachedContact(details?.first, details?.second, now)
        return details
    }

    @SuppressLint("MissingPermission")
    fun activeSims(context: Context, forceRefresh: Boolean = false): List<SimInfo> {
        val now = System.currentTimeMillis()
        val cached = simCache
        if (!forceRefresh && cached != null && now - cached.first < SIM_CACHE_TTL_MS) return cached.second
        val loaded = runCatching {
            val manager = context.applicationContext.getSystemService(SubscriptionManager::class.java)
                ?: return@runCatching emptyList()
            val infos = manager.activeSubscriptionInfoList ?: emptyList()
            infos.mapIndexed { index, info ->
                val slot = if (info.simSlotIndex >= 0) info.simSlotIndex else index
                val carrier = runCatching { info.carrierName?.toString()?.trim() }
                    .getOrNull()
                    .orEmpty()
                    .ifEmpty {
                        runCatching { info.displayName?.toString()?.trim() }.getOrNull().orEmpty()
                    }
                SimInfo(
                    subscriptionId = info.subscriptionId,
                    label = if (carrier.isEmpty()) "SIM ${slot + 1}" else "$carrier • SIM ${slot + 1}",
                    slotIndex = slot,
                )
            }
        }.getOrDefault(emptyList())
        simCache = now to loaded
        return loaded
    }

    fun simLabel(context: Context, subscriptionId: Int, sims: List<SimInfo> = activeSims(context)): String {
        if (subscriptionId >= 0) {
            sims.firstOrNull { it.subscriptionId == subscriptionId }?.let { return it.label }
            if (sims.isEmpty()) return "SIM"
            return "Default SIM"
        }
        return if (sims.size == 1) sims.first().label else "Default SIM"
    }

    fun defaultSimLabel(context: Context): String {
        val subId = TelephonyPermissions.defaultSmsSubscriptionId(context)
        return simLabel(context, subId)
    }
}
