package app.tela.sms.telephony.automation

import app.tela.sms.data.ShieldEngine
import app.tela.sms.data.TelaCategory
import app.tela.sms.telephony.SenderOverrides

/**
 * Pure matching and safety logic for Flow rules. Kept free of Android Context so it
 * can be covered by JVM unit tests.
 */
object RuleMatcher {

    private val stopWordRegex = Regex("""\bstop\b""", RegexOption.IGNORE_CASE)

    private val automatedPhrases = listOf(
        "auto-reply",
        "auto reply",
        "autoreply",
        "automatic reply",
        "do not reply",
        "donotreply",
        "do-not-reply",
        "out of office",
        "unsubscribe",
        "opt out",
        "opt-out",
        "automated message",
        "this is an automated",
    )

    /** True for alphanumeric/DLT-style company sender IDs (not plain phone numbers). */
    fun isHeaderSender(sender: String): Boolean =
        sender.any { it.isLetter() } && ShieldEngine.isLikelyHeader(sender)

    /**
     * Every non-empty trigger condition must pass (AND). An invalid regex is ignored
     * rather than blocking the rule.
     */
    fun matches(
        trigger: RuleTrigger,
        sender: String,
        body: String,
        category: TelaCategory,
        isContact: Boolean,
        contactName: String? = null,
        currentHour: Int? = null,
    ): Boolean {
        if (!withinTimeWindow(trigger, currentHour)) return false
        val needle = trigger.senderContains.trim()
        if (needle.isNotEmpty()) {
            val normalizedSender = SenderOverrides.normalizeKey(sender)
            val normalizedNeedle = SenderOverrides.normalizeKey(needle)
            val matched = sender.contains(needle, ignoreCase = true) ||
                (normalizedNeedle.isNotEmpty() && normalizedSender.equals(normalizedNeedle, ignoreCase = true)) ||
                contactName?.contains(needle, ignoreCase = true) == true
            if (!matched) return false
        }
        if (trigger.senderIsHeader != null && isHeaderSender(sender) != trigger.senderIsHeader) return false
        if (trigger.isContact != null && isContact != trigger.isContact) return false
        if (trigger.category != null && !trigger.category.equals(category.name, ignoreCase = true)) return false

        val text = body.lowercase()
        val any = trigger.bodyContainsAny.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (any.isNotEmpty() && any.none { text.contains(it) }) return false
        val all = trigger.bodyContainsAll.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (all.isNotEmpty() && !all.all { text.contains(it) }) return false
        if (trigger.bodyRegex.isNotBlank()) {
            val regex = runCatching { Regex(trigger.bodyRegex, RegexOption.IGNORE_CASE) }.getOrNull()
            if (regex != null && !regex.containsMatchIn(body)) return false
        }
        return true
    }

    /**
     * True when [currentHour] falls inside the trigger's time window. A null window
     * (or a null currentHour) always matches. Windows may wrap past midnight
     * (e.g. 22 → 6).
     */
    fun withinTimeWindow(trigger: RuleTrigger, currentHour: Int?): Boolean {
        val from = trigger.activeFromHour ?: return true
        val to = trigger.activeToHour ?: return true
        if (currentHour == null) return true
        val hour = ((currentHour % 24) + 24) % 24
        return when {
            from == to -> true
            from < to -> hour in from until to
            else -> hour >= from || hour < to // wraps past midnight
        }
    }

    /** True when the rule is allowed to fire again at [nowEpochMs]. */
    fun withinCooldown(lastFiredEpochMs: Long, cooldownMinutes: Int, nowEpochMs: Long): Boolean {
        if (lastFiredEpochMs <= 0L || cooldownMinutes <= 0) return true
        return nowEpochMs - lastFiredEpochMs >= cooldownMinutes.coerceAtLeast(0) * 60_000L
    }

    /** Rules with an AutoReply action always wait at least 60 minutes between firings. */
    fun effectiveCooldownMinutes(rule: AutomationRule): Int {
        val hasAutoReply = rule.actions.any { it is RuleAction.AutoReply }
        return if (hasAutoReply) maxOf(rule.cooldownMinutes, 60) else rule.cooldownMinutes.coerceAtLeast(0)
    }

    /** Loop guard for auto-reply: never answer blocked, company, or machine senders. */
    fun canAutoReply(sender: String, body: String, isBlocked: Boolean): Boolean {
        if (isBlocked) return false
        if (sender.isBlank()) return false
        if (isHeaderSender(sender)) return false
        val text = body.lowercase()
        if (stopWordRegex.containsMatchIn(text)) return false
        if (automatedPhrases.any { text.contains(it) }) return false
        return true
    }
}
