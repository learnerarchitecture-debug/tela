package app.tela.sms.telephony

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import app.tela.sms.MainActivity
import app.tela.sms.R
import app.tela.sms.data.TelaCategory

/** Real incoming SMS/MMS notifications with OTP and preview masking controls. */
object NotificationHelper {

    const val CHANNEL_MESSAGES = "tela_messages"
    const val CHANNEL_MMS = "tela_mms"
    private const val MMS_NOTIFICATION_ID = 0x7f0f0001
    private const val BRAND_INDIGO = 0xFF292EA6.toInt()

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val messages = NotificationChannel(
            CHANNEL_MESSAGES,
            "SMS messages",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Incoming SMS and verification codes"
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        val mms = NotificationChannel(
            CHANNEL_MMS,
            "MMS",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Picture message notifications"
        }
        manager.createNotificationChannel(messages)
        manager.createNotificationChannel(mms)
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
        if (!TelephonyPermissions.canPostNotifications(context)) return
        ensureChannels(context)
        val title = contactName?.takeIf { it.isNotBlank() } ?: address.ifBlank { "New message" }
        val privateText = when {
            hideContent -> "New message"
            body.isBlank() -> "New message"
            else -> body
        }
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
            .setKey(address.ifBlank { title })
            .setImportant(true)
            .build()
        val conversation = NotificationCompat.MessagingStyle(conversationUser)
            .setConversationTitle(title)
            .addMessage(privateText, timestamp, senderPerson)

        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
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
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setWhen(timestamp)
            .setShowWhen(true)

        if (maskOtpOnLockScreen && category == TelaCategory.OTP) {
            val maskedText = if (hideContent) "New message" else "New verification code"
            val publicVersion = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
                .setSmallIcon(R.drawable.ic_stat_tela)
                .setColor(BRAND_INDIGO)
                .setContentTitle(title)
                .setContentText(maskedText)
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setWhen(timestamp)
                .build()
            builder.setPublicVersion(publicVersion)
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
            .setContentText("MMS viewing isn't supported in this build yet. Open Tela to check your SMS.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("MMS viewing isn't supported in this build yet. Open Tela to check your SMS."),
            )
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(MMS_NOTIFICATION_ID, notification) }
    }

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
