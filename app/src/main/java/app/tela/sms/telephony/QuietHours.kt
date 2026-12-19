package app.tela.sms.telephony

/** Pure quiet-hours logic, including ranges that cross midnight (for example 22 → 7). */
object QuietHours {

    fun isQuiet(hour: Int, startHour: Int, endHour: Int): Boolean {
        val start = startHour.coerceIn(0, 23)
        val end = endHour.coerceIn(0, 23)
        val current = hour.coerceIn(0, 23)
        if (start == end) return false
        return if (start < end) {
            current in start until end
        } else {
            current >= start || current < end
        }
    }

    fun formatHour(hour: Int): String {
        val clean = ((hour % 24) + 24) % 24
        val suffix = if (clean < 12) "AM" else "PM"
        val display = when (val value = clean % 12) {
            0 -> 12
            else -> value
        }
        return "%d:00 %s".format(display, suffix)
    }
}
