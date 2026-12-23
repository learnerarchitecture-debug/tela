package app.tela.sms.telephony.automation

/**
 * Pre-built starter rules the user can import. Nothing runs until the user enables a
 * pack and saves it as their own rule. Pure data — no cloud, no auto-enable.
 */
object RulePacks {

    data class PackRule(
        val name: String,
        val description: String,
        val trigger: RuleTrigger,
        val actions: List<RuleAction>,
    )

    data class Pack(
        val id: String,
        val title: String,
        val description: String,
        val rules: List<PackRule>,
    )

    val packs = listOf(
        Pack(
            id = "bank-fraud-guard",
            title = "Bank fraud guard",
            description = "Flags and mutes messages that look like bank/KYC/OTP fraud.",
            rules = listOf(
                PackRule(
                    name = "Mute fraud",
                    description = "When Shield says Fraud, mute the conversation so it stays quiet.",
                    trigger = RuleTrigger(category = "FRAUD"),
                    actions = listOf(RuleAction.Mute(true)),
                ),
            ),
        ),
        Pack(
            id = "delivery-tracker",
            title = "Delivery tracker",
            description = "Keeps delivery and shipment messages visible and notifies you.",
            rules = listOf(
                PackRule(
                    name = "Notify on delivery",
                    description = "Alert me when a message mentions delivery or shipment.",
                    trigger = RuleTrigger(bodyContainsAny = listOf("out for delivery", "shipment", "dispatched")),
                    actions = listOf(RuleAction.Notify("Delivery update", true)),
                ),
            ),
        ),
        Pack(
            id = "promo-cleaner",
            title = "Promo cleaner",
            description = "Archives and mutes promotional messages so your inbox stays clean.",
            rules = listOf(
                PackRule(
                    name = "Archive promotions",
                    description = "Archive and mute messages Shield labels Promotions.",
                    trigger = RuleTrigger(category = "PROMOTIONS"),
                    actions = listOf(RuleAction.Archive(true), RuleAction.Mute(true)),
                ),
            ),
        ),
        Pack(
            id = "otp-keep",
            title = "OTP keep-safe",
            description = "Makes sure OTP messages are never auto-deleted by other rules.",
            rules = listOf(
                PackRule(
                    name = "Notify on OTP",
                    description = "Alert me when a one-time code arrives.",
                    trigger = RuleTrigger(category = "OTP"),
                    actions = listOf(RuleAction.Notify("OTP received", false)),
                ),
            ),
        ),
    )

    fun packById(id: String): Pack? = packs.firstOrNull { it.id == id }

    /** Converts a pack rule into a concrete AutomationRule with a fresh id. */
    fun toAutomationRule(packRule: PackRule): AutomationRule = AutomationRule(
        id = java.util.UUID.randomUUID().toString(),
        name = packRule.name,
        enabled = false, // user must enable it explicitly
        trigger = packRule.trigger,
        actions = packRule.actions,
    )
}
