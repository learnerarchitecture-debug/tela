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
        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_tela)
            .setColor(BRAND_INDIGO)
            .setContentTitle(title)
            .setContentText(privateText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(privateText))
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

        val id = notificationId(threadId)
        runCatching { NotificationManagerCompat.from(context).notify(id, builder.build()) }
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
