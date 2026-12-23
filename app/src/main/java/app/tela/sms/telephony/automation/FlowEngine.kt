package app.tela.sms.telephony.automation

import android.content.Context
import app.tela.sms.data.ShieldFeedback
import app.tela.sms.data.TelaCategory
import app.tela.sms.telephony.NotificationHelper
import app.tela.sms.telephony.SenderOverrides
import app.tela.sms.telephony.SenderReputationStore
import app.tela.sms.telephony.ShieldLearning
import app.tela.sms.telephony.TelephonyEvents
import app.tela.sms.telephony.TelephonyPermissions
import app.tela.sms.telephony.TelephonyRepository
import app.tela.sms.telephony.ThreadPrefs

/**
 * Evaluates the user's Flow rules against every incoming SMS. Runs on the SMS
 * receiver's background thread; all data stays on-device in encrypted storage.
 */
object FlowEngine {

    private const val RULE_NOTIFICATION_BASE = 0x7f0f1000

    private data class Applied(
        val categoryOverride: TelaCategory? = null,
        val messageDeleted: Boolean = false,
    )

    /**
     * Runs matching rules in list order. Returns true when a rule deleted the incoming
     * message, so the caller can skip its notification.
     */
    fun onIncomingSms(
        context: Context,
        threadId: Long,
        rowId: Long,
        address: String,
        body: String,
        category: TelaCategory,
        isContact: Boolean,
        contactName: String?,
        subscriptionId: Int,
    ): Boolean {
        val app = context.applicationContext
        if (!TelephonyPermissions.hasCoreSmsPermissions(app)) return false
        val rules = runCatching { RuleStore.enabled(app) }.getOrDefault(emptyList())
        if (rules.isEmpty()) return false
        val now = System.currentTimeMillis()
        var currentCategory = category
        var anyFired = false
        var messageDeleted = false
        val firedRules = mutableListOf<AutomationRule>()
        for (rule in rules) {
            if (rule.actions.isEmpty()) continue
            val currentHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            if (!RuleMatcher.matches(rule.trigger, address, body, currentCategory, isContact, contactName, currentHour)) {
                continue
            }
            if (!RuleMatcher.withinCooldown(
                    rule.lastFiredEpochMs,
                    RuleMatcher.effectiveCooldownMinutes(rule),
                    now,
                )
            ) {
                continue
            }
            val result = applyActions(
                app = app,
                rule = rule,
                threadId = threadId,
                rowId = rowId,
                address = address,
                body = body,
                currentCategory = currentCategory,
                subscriptionId = subscriptionId,
            )
            if (result.categoryOverride != null) currentCategory = result.categoryOverride
            if (result.messageDeleted) messageDeleted = true
            RuleStore.markFired(app, rule.id, now)
            firedRules += rule
            anyFired = true
        }
        if (anyFired) {
            runCatching {
                FlowHistoryStore.add(
                    app,
                    FlowHistoryEntry(
                        id = "${now}-${firedRules.firstOrNull()?.id.orEmpty()}",
                        epochMs = now,
                        ruleId = firedRules.joinToString(",") { it.id },
                        ruleName = firedRules.joinToString(", ") { it.name },
                        sender = address,
                        bodyPreview = FlowHistoryJson.preview(body),
                        categoryBefore = category.name,
                        categoryAfter = currentCategory.name,
                        actions = firedRules.flatMap { rule ->
                            rule.actions.map { action ->
                                when (action) {
                                    is RuleAction.SetCategory -> {
                                        val label = TelaCategory.entries.firstOrNull { it.name == action.category }
                                            ?.label ?: action.category
                                        "Change category to $label"
                                    }
                                    is RuleAction.Archive -> if (action.archive) "Archive conversation"
                                        else "Unarchive conversation"
                                    is RuleAction.Mute -> if (action.mute) "Mute conversation"
                                        else "Unmute conversation"
                                    is RuleAction.BlockSender -> if (action.block) "Block sender"
                                        else "Unblock sender"
                                    is RuleAction.TrustSender -> if (action.trust) "Trust sender"
                                        else "Remove trust"
                                    is RuleAction.Notify -> "Send a Flow notification"
                                    is RuleAction.AutoReply -> "Send an auto-reply SMS"
                                    is RuleAction.DeleteMessage -> if (action.delete) "Delete the incoming message"
                                        else "Keep the message"
                                }
                            }
                        }.distinct(),
                        messageDeleted = messageDeleted,
                    ),
                )
            }
            TelephonyEvents.notifyChanged()
        }
        return messageDeleted
    }

    private fun applyActions(
        app: Context,
        rule: AutomationRule,
        threadId: Long,
        rowId: Long,
        address: String,
        body: String,
        currentCategory: TelaCategory,
        subscriptionId: Int,
    ): Applied {
        var categoryOverride: TelaCategory? = null
        var messageDeleted = false
        for (action in rule.actions) {
            when (action) {
                is RuleAction.SetCategory -> {
                    val target = TelaCategory.entries.firstOrNull { it.name == action.category } ?: continue
                    // Safety: a rule may re-label messages but never downgrade a FRAUD flag.
                    if (currentCategory == TelaCategory.FRAUD && target != TelaCategory.FRAUD) continue
                    if (threadId > 0L) CategoryOverrideStore.set(app, threadId, target)
                    categoryOverride = target
                }
                is RuleAction.Archive -> {
                    if (threadId > 0L) ThreadPrefs.setArchived(app, threadId, action.archive)
                }
                is RuleAction.Mute -> {
                    if (threadId > 0L) ThreadPrefs.setMuted(app, threadId, action.mute)
                }
                is RuleAction.BlockSender -> {
                    if (action.block) {
                        SenderOverrides.block(app, address)
                        runCatching { ShieldLearning.recordFeedback(app, address, ShieldFeedback.BLOCKED, body) }
                        runCatching { SenderReputationStore.recordBlock(app, address) }
                        if (threadId > 0L) NotificationHelper.cancel(app, threadId)
                    } else {
                        SenderOverrides.unblock(app, address)
                    }
                }
                is RuleAction.TrustSender -> {
                    if (action.trust) {
                        SenderOverrides.trust(app, address)
                        runCatching { ShieldLearning.recordFeedback(app, address, ShieldFeedback.TRUSTED, body) }
                        runCatching { SenderReputationStore.recordTrust(app, address) }
                    } else {
                        SenderOverrides.removeTrust(app, address)
                    }
                }
                is RuleAction.Notify -> {
                    NotificationHelper.notifyRule(
                        context = app,
                        notificationId = RULE_NOTIFICATION_BASE + (rule.id.hashCode() and 0x0FFF),
                        title = action.title.ifBlank { rule.name.ifBlank { "Tela Flow" } },
                        text = if (action.bodyPreview) body else "New message matched a Tela Flow rule.",
                    )
                }
                is RuleAction.AutoReply -> {
                    val blocked = SenderOverrides.isBlocked(app, address)
                    if (!RuleMatcher.canAutoReply(address, body, blocked)) continue
                    if (!TelephonyPermissions.isDefaultSmsApp(app) ||
                        !TelephonyPermissions.hasCoreSmsPermissions(app)
                    ) {
                        continue
                    }
                    val replyText = action.templateId
                        ?.let { id -> TemplateStore.all(app).firstOrNull { it.id == id }?.body }
                        ?.takeIf { it.isNotBlank() }
                        ?: action.literalText.trim()
                    if (replyText.isBlank()) continue
                    runCatching {
                        TelephonyRepository.sendSms(
                            context = app,
                            address = address,
                            body = replyText,
                            existingThreadId = threadId.takeIf { it > 0L },
                            requestedSubscriptionId = subscriptionId,
                        )
                    }
                }
                is RuleAction.DeleteMessage -> {
                    if (action.delete && rowId > 0L) {
                        runCatching { TelephonyRepository.deleteMessage(app, rowId) }
                        if (threadId > 0L) NotificationHelper.cancel(app, threadId)
                        messageDeleted = true
                    }
                }
            }
        }
        return Applied(categoryOverride = categoryOverride, messageDeleted = messageDeleted)
    }
}
