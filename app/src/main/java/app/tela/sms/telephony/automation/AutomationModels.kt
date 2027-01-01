package app.tela.sms.telephony.automation

/** A reusable SMS snippet. Stored encrypted in SecureStore. */
data class MessageTemplate(
    val id: String,
    val name: String,
    val body: String,
)

enum class ScheduledStatus { PENDING, SENT, FAILED, CANCELLED }

/** How often a scheduled message repeats after a successful send. */
enum class ScheduledRepeat {
    NONE,
    DAILY,
    WEEKLY;

    val label: String
        get() = when (this) {
            NONE -> "Does not repeat"
            DAILY -> "Daily"
            WEEKLY -> "Weekly"
        }
}

/** A message the user asked Tela Flow to send later. */
data class ScheduledMessage(
    val id: String,
    val address: String,
    val body: String,
    val sendAtEpochMs: Long,
    val subscriptionId: Int = -1,
    val status: ScheduledStatus = ScheduledStatus.PENDING,
    /** Recurrence after a successful send; the next occurrence is queued only then. */
    val repeat: ScheduledRepeat = ScheduledRepeat.NONE,
)

/** Per-contact Do Not Disturb window. [addressKey] is SenderOverrides.normalizeKey(address). */
data class ContactDnd(
    val addressKey: String,
    val startHour: Int,
    val endHour: Int,
    val enabled: Boolean = true,
)

/** Conditions for a Flow rule. Every non-empty field must match (AND). */
data class RuleTrigger(
    val senderContains: String = "",
    /** null = any sender, true = alphanumeric/DLT style header, false = phone number. */
    val senderIsHeader: Boolean? = null,
    val bodyContainsAny: List<String> = emptyList(),
    val bodyContainsAll: List<String> = emptyList(),
    /** Optional regex, matched case-insensitively. Invalid patterns are ignored. */
    val bodyRegex: String = "",
    /** TelaCategory name, or null for any category. */
    val category: String? = null,
    val isContact: Boolean? = null,
    /** Inclusive start hour (0–23) for a time window, or null for no window. */
    val activeFromHour: Int? = null,
    /** Exclusive end hour (0–23) for a time window, or null for no window. */
    val activeToHour: Int? = null,
)

/** What a Flow rule does when it matches. */
sealed class RuleAction {
    data class SetCategory(val category: String) : RuleAction()
    data class Archive(val archive: Boolean = true) : RuleAction()
    data class Mute(val mute: Boolean = true) : RuleAction()
    data class BlockSender(val block: Boolean = true) : RuleAction()
    data class TrustSender(val trust: Boolean = true) : RuleAction()
    data class Notify(val title: String = "Tela Flow", val bodyPreview: Boolean = true) : RuleAction()
    data class AutoReply(val templateId: String? = null, val literalText: String = "") : RuleAction()
    data class DeleteMessage(val delete: Boolean = true) : RuleAction()
}

/** A user-defined if/then rule evaluated on every incoming SMS. */
data class AutomationRule(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val trigger: RuleTrigger = RuleTrigger(),
    val actions: List<RuleAction> = emptyList(),
    /** Minimum gap between firings for the same rule. 0 = every match. */
    val cooldownMinutes: Int = 0,
    val lastFiredEpochMs: Long = 0L,
)
