package app.tela.sms.telephony.automation

import app.tela.sms.data.TelaCategory
import app.tela.sms.telephony.SenderReputation
import app.tela.sms.telephony.SenderReputationJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowV3Test {

    // ---- Time window ----

    @Test
    fun `no window always matches`() {
        val trigger = RuleTrigger(bodyContainsAny = listOf("otp"))
        assertTrue(RuleMatcher.withinTimeWindow(trigger, null))
        assertTrue(RuleMatcher.withinTimeWindow(trigger, 3))
    }

    @Test
    fun `hour inside window matches`() {
        val trigger = RuleTrigger(activeFromHour = 9, activeToHour = 17)
        assertTrue(RuleMatcher.withinTimeWindow(trigger, 12))
        assertFalse(RuleMatcher.withinTimeWindow(trigger, 20))
    }

    @Test
    fun `window wrapping past midnight matches`() {
        val trigger = RuleTrigger(activeFromHour = 22, activeToHour = 6)
        assertTrue(RuleMatcher.withinTimeWindow(trigger, 23))
        assertTrue(RuleMatcher.withinTimeWindow(trigger, 2))
        assertFalse(RuleMatcher.withinTimeWindow(trigger, 12))
    }

    @Test
    fun `matches rejects outside window`() {
        val rule = AutomationRule(
            id = "r", name = "n", enabled = true,
            trigger = RuleTrigger(bodyContainsAny = listOf("otp"), activeFromHour = 9, activeToHour = 17),
            actions = listOf(RuleAction.Notify("t")),
        )
        val inWindow = RuleMatcher.matches(rule.trigger, "X", "your otp", TelaCategory.OTP, false, currentHour = 12)
        val outWindow = RuleMatcher.matches(rule.trigger, "X", "your otp", TelaCategory.OTP, false, currentHour = 22)
        assertTrue(inWindow)
        assertFalse(outWindow)
    }

    // ---- RulePacks ----

    @Test
    fun `packs are available and disabled by default`() {
        assertTrue(RulePacks.packs.isNotEmpty())
        val pack = RulePacks.packById("bank-fraud-guard")
        assertNotNull(pack)
        val rule = RulePacks.toAutomationRule(pack!!.rules.first())
        assertFalse(rule.enabled) // user must enable
        assertEquals(TelaCategory.FRAUD.name, rule.trigger.category)
    }

    @Test
    fun `unknown pack returns null`() {
        assertNull(RulePacks.packById("nope"))
    }

    // ---- RuleTransfer ----

    @Test
    fun `encode decode round-trips rules and templates`() {
        val rules = listOf(
            AutomationRule(
                id = "r1", name = "Mute promos", enabled = true,
                trigger = RuleTrigger(category = "PROMOTIONS"),
                actions = listOf(RuleAction.Mute(true)),
            ),
        )
        val templates = listOf(MessageTemplate(id = "t1", name = "Hi", body = "Hello"))
        val encoded = RuleTransfer.encode(rules, templates)
        val decoded = RuleTransfer.decode(encoded)
        assertNotNull(decoded)
        assertEquals(1, decoded!!.rules.size)
        assertEquals("Mute promos", decoded.rules[0].name)
        assertEquals(1, decoded.templates.size)
    }

    @Test
    fun `decode handles malformed input`() {
        assertNull(RuleTransfer.decode("not json"))
    }

    // ---- SenderReputationJson ----

    @Test
    fun `reputation json round-trips`() {
        val map = mapOf(
            "9000011842" to SenderReputation("9000011842", trustedCount = 2, blockedCount = 0, flaggedCount = 1, lastSeenEpochMs = 123L),
        )
        val encoded = SenderReputationJson.encode(map)
        val decoded = SenderReputationJson.decode(encoded)
        assertEquals(1, decoded.size)
        val rep = decoded["9000011842"]
        assertNotNull(rep)
        assertEquals(2, rep!!.trustedCount)
        assertEquals(1, rep.flaggedCount)
        assertEquals(123L, rep.lastSeenEpochMs)
    }

    @Test
    fun `reputation label reflects net score`() {
        assertEquals("Trusted by you", SenderReputation("k", trustedCount = 3).label)
        assertEquals("Blocked by you", SenderReputation("k", blockedCount = 2).label)
        assertEquals("Flagged before", SenderReputation("k", flaggedCount = 1).label)
        assertEquals("Neutral", SenderReputation("k").label)
    }

    @Test
    fun `decode handles null and blank`() {
        assertTrue(SenderReputationJson.decode(null).isEmpty())
        assertTrue(SenderReputationJson.decode("").isEmpty())
    }
}
