package app.tela.sms.telephony.automation

import java.util.Calendar

/**
 * Pure recurrence math for scheduled sends, so it can be unit tested without a
 * device. Occurrences of a repeating message are anchored at its original
 * [ScheduledMessage.sendAtEpochMs]: daily repeats land on the same wall-clock
 * time each day, weekly repeats on the same weekday and time. If the phone was
 * off for several occurrences, the next one is advanced until it is in the
 * future; missed past occurrences are never sent retroactively.
 */
object ScheduledRecurrence {

    /** Safety valve: never advance more than this many occurrences in one call. */
    private const val MAX_ADVANCES = 400

    /**
     * The first occurrence strictly after [fromEpochMs], or null when the message
     * does not repeat, has no valid send time, or cannot be advanced.
     */
    fun nextSendAfter(message: ScheduledMessage, fromEpochMs: Long): Long? {
        if (message.repeat == ScheduledRepeat.NONE) return null
        if (message.sendAtEpochMs <= 0L) return null
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = message.sendAtEpochMs
        var advances = 0
        while (calendar.timeInMillis <= fromEpochMs && advances < MAX_ADVANCES) {
            when (message.repeat) {
                ScheduledRepeat.DAILY -> calendar.add(Calendar.DAY_OF_YEAR, 1)
                ScheduledRepeat.WEEKLY -> calendar.add(Calendar.WEEK_OF_YEAR, 1)
                ScheduledRepeat.NONE -> return null
            }
            advances++
        }
        return calendar.timeInMillis.takeIf { it > fromEpochMs }
    }
}