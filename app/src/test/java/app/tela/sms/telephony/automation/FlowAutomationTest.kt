package app.tela.sms.telephony.automation

import app.tela.sms.data.TelaCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleMatcherTest {

    private val personal = TelaCategory.PERSONAL

    @Test
    fun headerDetectionDistinguishesCompanyHeadersFromNumbers() {
        assertTrue(RuleMatcher.isHeaderSender("VM-HDFCBK"))
        assertTrue(RuleMatcher.isHeaderSender("AD-SHOP"))
        assertTrue(RuleMatcher.isHeaderSender("TELECOM"))
        // A pure phone number must never be treated as a company header even though
        // ShieldEngine.isLikelyHeader also matches digit runs.
        assertFalse(RuleMatcher.isHeaderSender("9876543210"))
        assertFalse(RuleMatcher.isHeaderSender("+91 98765 43210"))
        assertFalse(RuleMatcher.isHeaderSender("51234"))
        assertFalse(RuleMatcher.isHeaderSender("+919876543210"))
    }

    @Test
    fun emptyTriggerMatchesEverything() {
        assertTrue(
            RuleMatcher.matches(
                trigger = RuleTrigger(),
                sender = "9876543210",
                body = "Anything",
                category = personal,
                isContact = false,
            ),
        )
    }

    @Test
    fun senderContainsMatchesRawNumberNormalizedNumberAndContactName() {
        val byDigits = RuleTrigger(senderContains = "9876543210")
        assertTrue(verify(byDigits, sender = "+91 98765 43210"))
        assertTrue(verify(byDigits, sender = "98765 43210"))
        assertTrue(verify(byDigits, sender = "+919876543210"))

        val byPartial = RuleTrigger(senderContains = "43210")
        assertTrue(verify(byPartial, sender = "+91 98765 43210"))

        val byName = RuleTrigger(senderContains = "Aarav")
        assertTrue(
            RuleMatcher.matches(
                trigger = byName,
                sender = "9876543210",
                body = "hi",
                category = personal,
                isContact = true,
                contactName = "Aarav Sharma",
            ),
        )
        assertFalse(verify(byName, sender = "9876543210"))
    }

    @Test
    fun senderIsHeaderAndIsContactFilters() {
        val headerOnly = RuleTrigger(senderIsHeader = true)
        assertTrue(verify(headerOnly, sender = "VM-HDFCBK"))
        assertFalse(verify(headerOnly, sender = "9876543210"))

        val numberOnly = RuleTrigger(senderIsHeader = false)
        assertTrue(verify(numberOnly, sender = "+91 98765 43210"))
        assertFalse(verify(numberOnly, sender = "VM-HDFCBK"))

        val contactOnly = RuleTrigger(isContact = true)
        assertTrue(
            RuleMatcher.matches(
                trigger = contactOnly,
                sender = "9876543210",
                body = "hi",
                category = personal,
                isContact = true,
            ),
        )
        assertFalse(
            RuleMatcher.matches(
                trigger = contactOnly,
                sender = "9876543210",
                body = "hi",
                category = personal,
                isContact = false,
            ),
        )
    }

    @Test
    fun categoryFilterComparesName() {
        val trigger = RuleTrigger(category = TelaCategory.PROMOTIONS.name)
        assertTrue(verify(trigger, sender = "AD-SHOP", category = TelaCategory.PROMOTIONS))
        assertFalse(verify(trigger, sender = "AD-SHOP", category = TelaCategory.TRANSACTIONS))
        val lower = RuleTrigger(category = "promotions")
        assertTrue(verify(lower, sender = "AD-SHOP", category = TelaCategory.PROMOTIONS))
    }

    @Test
    fun bodyContainsAnyAllAndRegexAreCaseInsensitive() {
        val any = RuleTrigger(bodyContainsAny = listOf("offer", "sale"))
        assertTrue(verify(any, sender = "AD-SHOP", body = "MEGA SALE today"))
        assertFalse(verify(any, sender = "AD-SHOP", body = "Your OTP is 1234"))

        val all = RuleTrigger(bodyContainsAll = listOf("flat", "off"))
        assertTrue(verify(all, sender = "AD-SHOP", body = "FLAT 50% OFF"))
        assertFalse(verify(all, sender = "AD-SHOP", body = "Flat tire"))

        val regex = RuleTrigger(bodyRegex = """\b\d{4,8}\b""")
        assertTrue(verify(regex, sender = "9876543210", body = "Code 482913 now"))
        assertFalse(verify(regex, sender = "9876543210", body = "No digits here"))

        // Invalid regex is ignored instead of blocking the rule.
        val invalidRegex = RuleTrigger(bodyRegex = "(unclosed[")
        assertTrue(verify(invalidRegex, sender = "9876543210", body = "anything"))
    }

    @Test
    fun allTriggerConditionsMustMatch() {
        val trigger = RuleTrigger(
            senderIsHeader = true,
            bodyContainsAll = listOf("offer"),
            category = TelaCategory.PROMOTIONS.name,
        )
        assertTrue(verify(trigger, sender = "AD-SHOP", body = "Special offer", category = TelaCategory.PROMOTIONS))
        assertFalse(verify(trigger, sender = "9876543210", body = "Special offer", category = TelaCategory.PROMOTIONS))
        assertFalse(verify(trigger, sender = "AD-SHOP", body = "Hello", category = TelaCategory.PROMOTIONS))
        assertFalse(verify(trigger, sender = "AD-SHOP", body = "Special offer", category = TelaCategory.SPAM))
    }

    @Test
    fun cooldownMath() {
        val now = 1_000_000_000_000L
        assertTrue(RuleMatcher.withinCooldown(0L, 60, now))
        assertTrue(RuleMatcher.withinCooldown(now, 0, now + 1_000L))
        assertFalse(RuleMatcher.withinCooldown(now, 60, now + 59 * 60_000L))
        assertTrue(RuleMatcher.withinCooldown(now, 60, now + 60 * 60_000L))
        assertTrue(RuleMatcher.withinCooldown(now, 60, now + 61 * 60_000L))
    }

    @Test
    fun autoReplyRulesAlwaysWaitAtLeastAnHour() {
        val autoReply = AutomationRule(
            id = "r1",
            name = "Reply",
            actions = listOf(RuleAction.AutoReply(literalText = "In a meeting")),
        )
        assertEquals(60, RuleMatcher.effectiveCooldownMinutes(autoReply.copy(cooldownMinutes = 0)))
        assertEquals(60, RuleMatcher.effectiveCooldownMinutes(autoReply.copy(cooldownMinutes = 15)))
        assertEquals(120, RuleMatcher.effectiveCooldownMinutes(autoReply.copy(cooldownMinutes = 120)))

        val archiveOnly = autoReply.copy(actions = listOf(RuleAction.Archive(true)), cooldownMinutes = 15)
        assertEquals(15, RuleMatcher.effectiveCooldownMinutes(archiveOnly))
    }

    @Test
    fun autoReplyLoopGuards() {
        assertTrue(RuleMatcher.canAutoReply("9876543210", "Are you free for lunch?", isBlocked = false))
        assertFalse(RuleMatcher.canAutoReply("9876543210", "Call me", isBlocked = true))
        assertFalse(RuleMatcher.canAutoReply("VM-HDFCBK", "Your OTP is 1234", isBlocked = false))
        assertFalse(RuleMatcher.canAutoReply("AD-SHOP", "Big offer", isBlocked = false))
        assertFalse(RuleMatcher.canAutoReply("", "Hello", isBlocked = false))
        assertFalse(RuleMatcher.canAutoReply("9876543210", "Reply STOP to opt out", isBlocked = false))
        assertFalse(RuleMatcher.canAutoReply("9876543210", "stop", isBlocked = false))
        assertFalse(RuleMatcher.canAutoReply("9876543210", "This is an automatic reply", isBlocked = false))
        assertFalse(RuleMatcher.canAutoReply("9876543210", "Out of office until Monday", isBlocked = false))
        assertFalse(RuleMatcher.canAutoReply("9876543210", "Do not reply to this SMS", isBlocked = false))
    }

    private fun verify(
        trigger: RuleTrigger,
        sender: String,
        body: String = "Hello",
        category: TelaCategory = personal,
        isContact: Boolean = false,
        contactName: String? = null,
    ): Boolean = RuleMatcher.matches(trigger, sender, body, category, isContact, contactName)
}

class AutomationJsonTest {

    @Test
    fun templatesRoundTripAndSkipInvalidEntries() {
        val templates = listOf(
            MessageTemplate(id = "t1", name = "Driving", body = "Driving, will call later."),
            MessageTemplate(id = "t2", name = "", body = "Reached home safely."),
        )
        val decoded = AutomationJson.decodeTemplates(AutomationJson.encodeTemplates(templates))
        assertEquals(2, decoded.size)
        assertEquals(templates[0], decoded[0])
        assertEquals("Reached home safely.", decoded[1].name)

        val withJunk = """[{"id":"","name":"x","body":"y"},{"id":"ok","name":"n","body":""},"bad",{"id":"good","body":"Hi"}]"""
        val cleaned = AutomationJson.decodeTemplates(withJunk)
        assertEquals(1, cleaned.size)
        assertEquals("good", cleaned[0].id)
        assertEquals("Hi", cleaned[0].name)
        assertTrue(AutomationJson.decodeTemplates("not json").isEmpty())
        assertTrue(AutomationJson.decodeTemplates(null).isEmpty())
    }

    @Test
    fun scheduledMessagesRoundTripAndSkipInvalid() {
        val messages = listOf(
            ScheduledMessage(
                id = "s1",
                address = "+91 98765 43210",
                body = "Happy birthday!",
                sendAtEpochMs = 1_800_000_000_000L,
                subscriptionId = 2,
                status = ScheduledStatus.PENDING,
            ),
            ScheduledMessage(
                id = "s2",
                address = "12345",
                body = "Reminder",
                sendAtEpochMs = 1_700_000_000_000L,
                status = ScheduledStatus.SENT,
            ),
        )
        val decoded = AutomationJson.decodeScheduled(AutomationJson.encodeScheduled(messages))
        assertEquals(messages, decoded)
        assertTrue(AutomationJson.decodeScheduled("not json").isEmpty())

        val withInvalid = """[{"id":"x","address":"1","body":"b","sendAtEpochMs":0},{"id":"y","address":"","body":"b","sendAtEpochMs":5},{"id":"z","address":"1","body":"b","sendAtEpochMs":5,"status":"BOGUS"}]"""
        val cleaned = AutomationJson.decodeScheduled(withInvalid)
        assertEquals(1, cleaned.size)
        assertEquals("z", cleaned[0].id)
        assertEquals(ScheduledStatus.PENDING, cleaned[0].status)
    }

    @Test
    fun scheduledRepeatRoundTripsAndFallsBackForOlderRows() {
        val messages = listOf(
            ScheduledMessage(
                id = "s1",
                address = "1",
                body = "b",
                sendAtEpochMs = 5L,
                repeat = ScheduledRepeat.DAILY,
            ),
            ScheduledMessage(
                id = "s2",
                address = "1",
                body = "b",
                sendAtEpochMs = 5L,
                repeat = ScheduledRepeat.WEEKLY,
            ),
        )
        val decoded = AutomationJson.decodeScheduled(AutomationJson.encodeScheduled(messages))
        assertEquals(messages, decoded)

        // Rows written by older builds have no "repeat" field at all.
        val legacy =
            """[{"id":"s3","address":"1","body":"b","sendAtEpochMs":5,"status":"PENDING"}]"""
        val legacyCleaned = AutomationJson.decodeScheduled(legacy)
        assertEquals(1, legacyCleaned.size)
        assertEquals(ScheduledRepeat.NONE, legacyCleaned[0].repeat)

        // Unknown recurrence values degrade to NONE instead of dropping the row.
        val unknown =
            """[{"id":"s4","address":"1","body":"b","sendAtEpochMs":5,"repeat":"HOURLY"}]"""
        val unknownCleaned = AutomationJson.decodeScheduled(unknown)
        assertEquals(1, unknownCleaned.size)
        assertEquals(ScheduledRepeat.NONE, unknownCleaned[0].repeat)
    }

    @Test
    fun contactDndRoundTripAndClampHours() {
        val map = mapOf(
            "9876543210" to ContactDnd("9876543210", startHour = 22, endHour = 7, enabled = true),
            "VM-HDFCBK" to ContactDnd("VM-HDFCBK", startHour = 99, endHour = -3, enabled = false),
        )
        val decoded = AutomationJson.decodeDnd(AutomationJson.encodeDnd(map))
        assertEquals(2, decoded.size)
        assertEquals(22, decoded["9876543210"]!!.startHour)
        assertEquals(7, decoded["9876543210"]!!.endHour)
        assertTrue(decoded["9876543210"]!!.enabled)
        assertEquals(23, decoded["VM-HDFCBK"]!!.startHour)
        assertEquals(0, decoded["VM-HDFCBK"]!!.endHour)
        assertFalse(decoded["VM-HDFCBK"]!!.enabled)
        assertTrue(AutomationJson.decodeDnd("garbage").isEmpty())
    }

    @Test
    fun rulesRoundTripAllTriggersAndActions() {
        val rule = AutomationRule(
            id = "rule-1",
            name = "Offers to archive",
            enabled = true,
            trigger = RuleTrigger(
                senderContains = "shop",
                senderIsHeader = true,
                bodyContainsAny = listOf("offer", "sale"),
                bodyContainsAll = listOf("today"),
                bodyRegex = """\d+%""",
                category = TelaCategory.PROMOTIONS.name,
                isContact = false,
            ),
            actions = listOf(
                RuleAction.SetCategory(TelaCategory.PROMOTIONS.name),
                RuleAction.Archive(true),
                RuleAction.Mute(true),
                RuleAction.BlockSender(true),
                RuleAction.TrustSender(false),
                RuleAction.Notify("Offer alert", bodyPreview = false),
                RuleAction.AutoReply(templateId = "t1", literalText = "Away"),
                RuleAction.DeleteMessage(false),
            ),
            cooldownMinutes = 60,
            lastFiredEpochMs = 1_234_567_890L,
        )
        val decoded = AutomationJson.decodeRules(AutomationJson.encodeRules(listOf(rule)))
        assertEquals(listOf(rule), decoded)
    }

    @Test
    fun decodingDropsInvalidCategoriesAndCorruptRules() {
        val raw = """
            [
              {"id":"bad-cat","name":"Bad","trigger":{"category":"NOT_A_CATEGORY"},
               "actions":[{"type":"set_category","category":"WHATEVER"},{"type":"archive","archive":true}]},
              {"name":"missing id"},
              {"id":"unknown-action","name":"Fallback","actions":[{"type":"teleport"}]}
            ]
        """.trimIndent()
        val rules = AutomationJson.decodeRules(raw)
        assertEquals(2, rules.size)
        assertEquals("bad-cat", rules[0].id)
        assertNull(rules[0].trigger.category)
        assertEquals(listOf(RuleAction.Archive(true)), rules[0].actions)
        assertEquals("Fallback", rules[1].name)
        assertTrue(rules[1].actions.isEmpty())
        assertTrue(AutomationJson.decodeRules("{broken").isEmpty())
    }
}
