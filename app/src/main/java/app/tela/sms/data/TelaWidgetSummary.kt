package app.tela.sms.data

/**
 * Count-only home-screen widget summary. It never shows message bodies, OTP
 * digits or sender names — only totals, so a glance at the home screen stays private.
 */
data class TelaWidgetSummary(
    val ready: Boolean,
    val unreadMessages: Int,
    val flaggedThreads: Int,
    val otpWaiting: Int,
    val reminders: Int,
) {
    val headline: String
        get() = when {
            !ready -> "Finish SMS setup"
            unreadMessages > 0 -> "$unreadMessages unread"
            else -> "All caught up"
        }

    val detail: String
        get() = when {
            !ready -> "Private texting, made for India."
            flaggedThreads > 0 && otpWaiting > 0 -> "$flaggedThreads flagged · $otpWaiting OTP waiting"
            flaggedThreads > 0 -> "$flaggedThreads flagged by Shield"
            otpWaiting > 0 -> "$otpWaiting OTP${if (otpWaiting == 1) "" else "s"} waiting"
            reminders > 0 -> "$reminders reminder${if (reminders == 1) "" else "s"} set"
            else -> "Private texting, made for India."
        }

    companion object {
        fun from(
            conversations: List<Conversation>,
            reminders: Int = 0,
            ready: Boolean = true,
        ): TelaWidgetSummary {
            val unread = conversations.sumOf { it.unreadCount }
            val flagged = conversations.count {
                it.category == TelaCategory.FRAUD || it.category == TelaCategory.SPAM
            }
            val otp = conversations.sumOf { conversation ->
                conversation.messages.count { message ->
                    !message.isOutgoing && message.isUnread && message.category == TelaCategory.OTP
                }
            }
            return TelaWidgetSummary(
                ready = ready,
                unreadMessages = unread,
                flaggedThreads = flagged,
                otpWaiting = otp,
                reminders = reminders.coerceAtLeast(0),
            )
        }

        fun notReady(): TelaWidgetSummary = TelaWidgetSummary(
            ready = false,
            unreadMessages = 0,
            flaggedThreads = 0,
            otpWaiting = 0,
            reminders = 0,
        )
    }
}
