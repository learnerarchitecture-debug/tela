package app.tela.sms.telephony

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import app.tela.sms.MainActivity
import app.tela.sms.R
import app.tela.sms.data.OtpExtractor
import app.tela.sms.data.ShieldDigest
import app.tela.sms.data.ShieldDigestStats
import app.tela.sms.data.TelaCategory
import app.tela.sms.security.AppLockStore
import app.tela.sms.security.PreviewMaskStore
import app.tela.sms.security.PreviewMode
import app.tela.sms.security.PreviewPolicy

/** Real incoming SMS/MMS notifications with OTP and preview masking controls. */
object NotificationHelper {

    const val CHANNEL_MESSAGES = NotificationRouting.CHANNEL_MESSAGES
    const val CHANNEL_MMS = NotificationRouting.CHANNEL_MMS
    const val CHANNEL_AUTOMATION = NotificationRouting.CHANNEL_AUTOMATION
    const val CHANNEL_REMINDERS = NotificationRouting.CHANNEL_REMINDERS
    const val CHANNEL_SHIELD = NotificationRouting.CHANNEL_SHIELD
    private const val MMS_NOTIFICATION_ID = 0x7f0f0001
    private const val MMS_NOTIFICATION_TEXT =
        "Tela can't download this picture message from your carrier yet. " +
            "Open Tela to read your SMS, or send your own picture messages."
    private const val DIGEST_NOTIFICATION_ID = 0x7f0f0002
    private const val SHIELD_DIGEST_NOTIFICATION_ID = 0x7f0f0003
    private const val LEDGER_SUMMARY_NOTIFICATION_ID = 0x7f0f0004
    private const val REMINDER_NOTIFICATION_BASE = 0x7f100000
    private const val BUDGET_ALERT_NOTIFICATION_BASE = 0x7f110000
    private const val BRAND_INDIGO = 0xFF292EA6.toInt()

    fun ensureChannels(context: Context) {
        runCatching {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return@runCatching
            val messages = NotificationChannel(
                CHANNEL_MESSAGES,
                "SMS messages",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Personal messages, promotions, spam and fraud alerts"
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            }
            // Split channels so each kind of alert can be controlled independently
            // in Android's notification settings. OTP and transactions may heads-up;
            // the rest arrive quietly. Users can change any channel afterwards.
            val otp = NotificationChannel(
                NotificationRouting.CHANNEL_OTP,
                "Verification codes",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "OTP alerts with a one-tap copy action"
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            }
            val transactions = NotificationChannel(
                NotificationRouting.CHANNEL_TRANSACTIONS,
                "Transactions",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Banks, bills, orders and travel alerts"
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            }
            val mms = NotificationChannel(
                CHANNEL_MMS,
                "MMS",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Picture message notifications"
            }
            val automation = NotificationChannel(
                CHANNEL_AUTOMATION,
                "Tela Flow",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Flow rule alerts and the daily digest"
            }
            val reminders = NotificationChannel(
                CHANNEL_REMINDERS,
                "Message reminders",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Reminders you set for a conversation"
            }
            val shield = NotificationChannel(
                CHANNEL_SHIELD,
                "Tela Shield",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Count-only weekly Shield digest"
            }
            manager.createNotificationChannel(messages)
            manager.createNotificationChannel(otp)
            manager.createNotificationChannel(transactions)
            manager.createNotificationChannel(mms)
            manager.createNotificationChannel(automation)
            manager.createNotificationChannel(reminders)
            manager.createNotificationChannel(shield)
        }
    }

    @SuppressLint("MissingPermission")
    fun notifyIncoming(
        context: Context,
        threadId: Long,
        address: String,
        contactName: String?,
        body: String,
        category: TelaCategory,
        hideContent: Boolean,
        maskOtpOnLockScreen: Boolean,
        timestamp: Long,
        rowId: Long = -1L,
    ) {
        runCatching {
            notifyIncomingInternal(
                context, threadId, address, contactName, body, category,
                hideContent, maskOtpOnLockScreen, timestamp, rowId,
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun notifyIncomingInternal(
        context: Context,
        threadId: Long,
        address: String,
        contactName: String?,
        body: String,
        category: TelaCategory,
        hideContent: Boolean,
        maskOtpOnLockScreen: Boolean,
        timestamp: Long,
        rowId: Long,
    ) {
        if (!TelephonyPermissions.canPostNotifications(context)) return
        ensureChannels(context)
        val rawTitle = contactName?.takeIf { it.isNotBlank() } ?: address.ifBlank { "New message" }
        // Per-thread and per-category preview masking, with secured threads defaulting
        // to sender-only. Resolution is local and failure-isolated so a damaged
        // preference can never drop the notification.
        val previewMode = runCatching {
            val threadMode = PreviewMaskStore.threadModes(context)[threadId]
            val categoryMode = PreviewMaskStore.categoryModes(context)[category]
            val secured = threadId in ThreadPrefs.securedThreadIds(context)
            PreviewPolicy.effectiveMode(threadMode, categoryMode, secured)
        }.getOrDefault(PreviewMode.DEFAULT)
        val copy = PreviewPolicy.resolve(previewMode, rawTitle, body, hideContent)
        val title = copy.title
        val privateText = copy.body
        val contentIntent = openThreadPendingIntent(context, threadId)

        // Modern conversational notification (MessagingStyle): the message renders as a chat
        // bubble from the sender with a timestamp, like native messaging apps. The preview
        // setting still governs whether the body or a masked "New message" is shown.
        val conversationUser = Person.Builder()
            .setName("You")
            .setKey("tela-user")
            .build()
        val senderPerson = Person.Builder()
            .setName(title)
            .setKey(
                if (previewMode == PreviewMode.HIDDEN) "tela-hidden-$threadId" else address.ifBlank { title },
            )
            .setImportant(true)
            .build()
        val conversation = NotificationCompat.MessagingStyle(conversationUser)
            .setConversationTitle(title)
            .addMessage(privateText, timestamp, senderPerson)

        // Route by Shield category: OTP and transactions get their own
        // independently controllable channels; everything else stays in messages.
        val channel = NotificationRouting.channelFor(category)
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_tela)
            .setColor(BRAND_INDIGO)
            .setColorized(true)
            .setContentTitle(title)
            .setContentText(privateText)
            .setStyle(conversation)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(
                if (copy.hideEntirelyOnLockScreen) {
                    NotificationCompat.VISIBILITY_SECRET
                } else {
                    NotificationCompat.VISIBILITY_PRIVATE
                },
            )
            .setWhen(timestamp)
            .setShowWhen(true)

        val needsPublicVersion = !copy.hideEntirelyOnLockScreen &&
            (previewMode == PreviewMode.SENDER_ONLY || (maskOtpOnLockScreen && category == TelaCategory.OTP))
        if (needsPublicVersion) {
            val publicText = if (maskOtpOnLockScreen && category == TelaCategory.OTP) {
                "New verification code"
            } else {
                copy.lockBody ?: "New message"
            }
            val publicVersion = NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_tela)
                .setColor(BRAND_INDIGO)
                .setContentTitle(copy.lockTitle ?: rawTitle)
                .setContentText(publicText)
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setWhen(timestamp)
                .build()
            builder.setPublicVersion(publicVersion)
        }

        // OTP one-tap copy: opens Tela so the clipboard write happens in the foreground
        // (Android 10+ blocks background clipboard access) and arms the clipboard guard.
        val otpCode = if (category == TelaCategory.OTP && previewMode != PreviewMode.HIDDEN) {
            OtpExtractor.codeFrom(body)
        } else {
            null
        }
        if (otpCode != null) {
            val copyIntent = Intent(context, MainActivity::class.java).apply {
                action = TelaIntentRouter.ACTION_COPY_OTP
                putExtra(TelaIntentRouter.EXTRA_OTP_CODE, otpCode)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val copyPendingIntent = PendingIntent.getActivity(
                context,
                notificationId(threadId) * 41 + 11,
                copyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                NotificationCompat.Action(
                    R.drawable.ic_stat_tela,
                    "Copy OTP",
                    copyPendingIntent,
                ),
            )
        }

        // Inline reply: only real phone numbers with personal messages get a reply box.
        // Company/service senders (DLT headers, OTP, transactions, promotions, spam,
        // fraud) never show it, so users cannot accidentally text a sender ID.
        if (previewMode != PreviewMode.HIDDEN && InlineReplyPolicy.canReply(address, category)) {
            val replyIntent = Intent(context, NotificationReplyReceiver::class.java).apply {
                action = NotificationReplyReceiver.ACTION_NOTIF_REPLY
                putExtra(NotificationReplyReceiver.EXTRA_ADDRESS, address)
                putExtra(NotificationReplyReceiver.EXTRA_THREAD_ID, threadId)
            }
            val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE
            } else {
                0
            }
            val replyPendingIntent = PendingIntent.getBroadcast(
                context,
                notificationId(threadId) * 37 + 7,
                replyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag,
            )
            val remoteInput = RemoteInput.Builder(NotificationReplyReceiver.KEY_REPLY_TEXT)
                .setLabel("Reply to $title")
                .build()
            val replyAction = NotificationCompat.Action.Builder(
                R.drawable.ic_stat_tela,
                "Reply",
                replyPendingIntent,
            )
                .addRemoteInput(remoteInput)
                .setAllowGeneratedReplies(true)
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
                .build()
            builder.addAction(replyAction)
        }

        // Quick actions work without opening Tela.
        builder.addAction(
            NotificationCompat.Action(
                R.drawable.ic_stat_tela,
                "Mark read",
                actionPendingIntent(
                    context,
                    NotificationActionReceiver.ACTION_MARK_READ,
                    threadId,
                    rowId,
                    address,
                    body,
                ),
            ),
        )
        builder.addAction(
            NotificationCompat.Action(
                R.drawable.ic_stat_tela,
                "Delete",
                actionPendingIntent(
                    context,
                    NotificationActionReceiver.ACTION_DELETE,
                    threadId,
                    rowId,
                    address,
                    body,
                ),
            ),
        )
        // Archive hides the conversation from the inbox without deleting anything.
        if (threadId > 0L) {
            builder.addAction(
                NotificationCompat.Action(
                    R.drawable.ic_stat_tela,
                    "Archive",
                    actionPendingIntent(
                        context,
                        NotificationActionReceiver.ACTION_ARCHIVE,
                        threadId,
                        rowId,
                        address,
                        body,
                    ),
                ),
            )
        }
        if (category == TelaCategory.SPAM || category == TelaCategory.FRAUD) {
            builder.addAction(
                NotificationCompat.Action(
                    R.drawable.ic_stat_tela,
                    "Not spam",
                    actionPendingIntent(
                        context,
                        NotificationActionReceiver.ACTION_NOT_SPAM,
                        threadId,
                        rowId,
                        address,
                        body,
                    ),
                ),
            )
        }

        // Panic / shred quick action: tapping it opens Tela straight into the lock
        // screen, clears the clipboard and cancels Tela's notifications.
        if (runCatching { AppLockStore.isEnabled(context) }.getOrDefault(false)) {
            val lockIntent = Intent(context, MainActivity::class.java).apply {
                action = TelaIntentRouter.ACTION_EMERGENCY_LOCK
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val lockPending = PendingIntent.getActivity(
                context,
                notificationId(threadId) * 43 + 13,
                lockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                NotificationCompat.Action(
                    R.drawable.ic_stat_tela,
                    "Lock Tela",
                    lockPending,
                ),
            )
        }

        val id = notificationId(threadId)
        runCatching { NotificationManagerCompat.from(context).notify(id, builder.build()) }
    }

    private fun actionPendingIntent(
        context: Context,
        action: String,
        threadId: Long,
        rowId: Long,
        address: String,
        body: String,
    ): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            this.action = action
            putExtra(NotificationActionReceiver.EXTRA_ROW_ID, rowId)
            putExtra(NotificationActionReceiver.EXTRA_THREAD_ID, threadId)
            putExtra(NotificationActionReceiver.EXTRA_ADDRESS, address)
            putExtra(NotificationActionReceiver.EXTRA_BODY, body)
        }
        return PendingIntent.getBroadcast(
            context,
            (notificationId(threadId) * 31 + action.hashCode()),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    @SuppressLint("MissingPermission")
    fun notifyMms(context: Context) {
        runCatching { notifyMmsInternal(context) }
    }

    @SuppressLint("MissingPermission")
    private fun notifyMmsInternal(context: Context) {
        if (!TelephonyPermissions.canPostNotifications(context)) return
        ensureChannels(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            MMS_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_MMS)
            .setSmallIcon(R.drawable.ic_stat_tela)
            .setColor(BRAND_INDIGO)
            .setContentTitle("New picture message")
            .setContentText(MMS_NOTIFICATION_TEXT)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(MMS_NOTIFICATION_TEXT),
            )
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(MMS_NOTIFICATION_ID, notification) }
    }

    /** Notification posted by a Flow rule's "Notify" action. Never includes hidden bodies. */
    @SuppressLint("MissingPermission")
    fun notifyRule(context: Context, notificationId: Int, title: String, text: String) {
        runCatching { notifyRuleInternal(context, notificationId, title, text) }
    }

    @SuppressLint("MissingPermission")
    private fun notifyRuleInternal(context: Context, notificationId: Int, title: String, text: String) {
        if (!TelephonyPermissions.canPostNotifications(context)) return
        ensureChannels(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_AUTOMATION)
            .setSmallIcon(R.drawable.ic_stat_tela)
            .setColor(BRAND_INDIGO)
            .setContentTitle(title.ifBlank { "Tela Flow" })
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notificationId, notification) }
    }

    /** Count-only daily digest: never includes message bodies or sender names. */
    @SuppressLint("MissingPermission")
    fun notifyDigest(context: Context, unread: Int, flagged: Int, otps: Int) {
        runCatching { notifyDigestInternal(context, unread, flagged, otps) }
    }

    @SuppressLint("MissingPermission")
    private fun notifyDigestInternal(context: Context, unread: Int, flagged: Int, otps: Int) {
        if (!TelephonyPermissions.canPostNotifications(context)) return
        ensureChannels(context)
        val summary = buildString {
            append("$unread unread")
            if (flagged > 0) append(" • $flagged flagged by Shield")
            if (otps > 0) append(" • $otps OTP${if (otps == 1) "" else "s"} waiting")
        }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            DIGEST_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_AUTOMATION)
            .setSmallIcon(R.drawable.ic_stat_tela)
            .setColor(BRAND_INDIGO)
            .setContentTitle("Your Tela digest")
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(DIGEST_NOTIFICATION_ID, notification) }
    }

    /** Count-only weekly Shield digest notification. Never includes bodies or sender names. */
    @SuppressLint("MissingPermission")
    fun notifyShieldDigest(context: Context, stats: ShieldDigestStats) {
        runCatching {
            if (!TelephonyPermissions.canPostNotifications(context)) return
            ensureChannels(context)
            val summary = ShieldDigest.summaryText(stats)
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                SHIELD_DIGEST_NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_SHIELD)
                .setSmallIcon(R.drawable.ic_stat_tela)
                .setColor(BRAND_INDIGO)
                .setContentTitle("Tela Shield weekly digest")
                .setContentText(summary)
                .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .build()
            NotificationManagerCompat.from(context)
                .notify(SHIELD_DIGEST_NOTIFICATION_ID, notification)
        }
    }

    /**
     * Count-only monthly Ledger summary. Includes transaction counts for the previous
     * month — never amounts, merchants or message bodies. Off by default.
     */
    @SuppressLint("MissingPermission")
    fun notifyLedgerSummary(
        context: Context,
        monthLabel: String,
        totalCount: Int,
        spendCount: Int,
        incomeCount: Int,
    ) {
        runCatching {
            if (!TelephonyPermissions.canPostNotifications(context)) return
            ensureChannels(context)
            val summary = buildString {
                append("Tela Ledger: $totalCount transaction")
                append(if (totalCount == 1) "" else "s").append(" in $monthLabel")
                append(" (").append(spendCount).append(" spend")
                if (incomeCount > 0) append(", ").append(incomeCount).append(" income")
                append("). Open Tela to see details. 0 sent to cloud.")
            }
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                LEDGER_SUMMARY_NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_AUTOMATION)
                .setSmallIcon(R.drawable.ic_stat_tela)
                .setColor(BRAND_INDIGO)
                .setContentTitle("Your Tela Ledger summary")
                .setContentText(summary)
                .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .build()
            NotificationManagerCompat.from(context)
                .notify(LEDGER_SUMMARY_NOTIFICATION_ID, notification)
        }
    }

    /**
     * Opt-in budget threshold alert (80% or 100% of a monthly category budget).
     * The amounts come from the user's own parsed SMS; nothing is uploaded and
     * the same category never alerts twice for the same state in one month.
     */
    @SuppressLint("MissingPermission")
    fun notifyBudgetAlert(context: Context, title: String, text: String, categoryOrdinal: Int) {
        runCatching {
            if (!TelephonyPermissions.canPostNotifications(context)) return
            ensureChannels(context)
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val notificationId = BUDGET_ALERT_NOTIFICATION_BASE + categoryOrdinal.coerceIn(0, 15)
            val contentIntent = PendingIntent.getActivity(
                context,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_AUTOMATION)
                .setSmallIcon(R.drawable.ic_stat_tela)
                .setColor(BRAND_INDIGO)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .build()
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    /** Reminder notification with Done and Snooze 10 min actions. */
    @SuppressLint("MissingPermission")
    fun notifyReminder(context: Context, reminder: MessageReminder) {
        runCatching {
            if (!TelephonyPermissions.canPostNotifications(context)) return
            ensureChannels(context)
            val app = context.applicationContext
            val label = reminder.label.ifBlank { "Message reminder" }
            val contentIntent = if (reminder.threadId > 0L) {
                openThreadPendingIntent(app, reminder.threadId)
            } else {
                val launchIntent = Intent(app, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                PendingIntent.getActivity(
                    app,
                    reminderNotificationId(reminder.id),
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }
            val doneIntent = reminderActionPendingIntent(
                app,
                ReminderActionReceiver.ACTION_REMINDER_DONE,
                reminder.id,
            )
            val snoozeIntent = reminderActionPendingIntent(
                app,
                ReminderActionReceiver.ACTION_REMINDER_SNOOZE,
                reminder.id,
            )
            val notification = NotificationCompat.Builder(app, CHANNEL_REMINDERS)
                .setSmallIcon(R.drawable.ic_stat_tela)
                .setColor(BRAND_INDIGO)
                .setContentTitle("Message reminder")
                .setContentText(label)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText("$label\nTap to open Tela. This reminder is stored only on this phone."),
                )
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .addAction(
                    NotificationCompat.Action(
                        R.drawable.ic_stat_tela,
                        "Snooze 10 min",
                        snoozeIntent,
                    ),
                )
                .addAction(
                    NotificationCompat.Action(
                        R.drawable.ic_stat_tela,
                        "Done",
                        doneIntent,
                    ),
                )
                .build()
            NotificationManagerCompat.from(app)
                .notify(reminderNotificationId(reminder.id), notification)
        }
    }

    fun cancelReminder(context: Context, id: String) {
        runCatching {
            NotificationManagerCompat.from(context.applicationContext)
                .cancel(reminderNotificationId(id))
        }
    }

    private fun reminderActionPendingIntent(
        context: Context,
        action: String,
        id: String,
    ): PendingIntent {
        val intent = Intent(context, ReminderActionReceiver::class.java).apply {
            this.action = action
            putExtra(ReminderScheduler.EXTRA_REMINDER_ID, id)
        }
        return PendingIntent.getBroadcast(
            context,
            reminderNotificationId(id) + action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun reminderNotificationId(id: String): Int =
        REMINDER_NOTIFICATION_BASE or (id.hashCode() and 0x0000FFFF)

    fun cancel(context: Context, threadId: Long) {
        runCatching { NotificationManagerCompat.from(context).cancel(notificationId(threadId)) }
    }

    fun cancelAll(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancelAll() }
    }

    private fun notificationId(threadId: Long): Int {
        val id = (threadId and 0x7fffffffL).toInt()
        return if (id == 0) 1 else id
    }

    private fun openThreadPendingIntent(context: Context, threadId: Long): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "app.tela.sms.action.OPEN_THREAD"
            putExtra(TelaIntentRouter.EXTRA_OPEN_THREAD_ID, threadId)
            putExtra(TelaIntentRouter.EXTRA_FROM_NOTIFICATION, true)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            notificationId(threadId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
