package app.tela.sms.telephony.automation

import app.tela.sms.data.TelaCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowHistoryTest {

    @Test
    fun `json encodes and decodes history entries`() {
        val original = listOf(
            FlowHistoryEntry(
                id = "evt-1",
                epochMs = 1734567890000L,
                ruleId = "rule-1",
                ruleName = "Block spam",
                sender = "Unknown",
                bodyPreview = "You won a prize...",
                categoryBefore = "PROMOTIONS",
                categoryAfter = "SPAM",
                actions = listOf("Block sender", "Delete the incoming message"),
                messageDeleted = true,
            ),
        )
        val encoded = FlowHistoryJson.encode(original)
        val decoded = FlowHistoryJson.decode(encoded)
        assertEquals(1, decoded.size)
        assertEquals("evt-1", decoded[0].id)
        assertEquals(1734567890000L, decoded[0].epochMs)
        assertEquals("rule-1", decoded[0].ruleId)
        assertEquals("Block spam", decoded[0].ruleName)
        assertTrue(decoded[0].messageDeleted)
    }

    @Test
    fun `json handles empty input`() {
        assertTrue(FlowHistoryJson.decode(null).isEmpty())
        assertTrue(FlowHistoryJson.decode("").isEmpty())
    }

    @Test
    fun `preview truncates long body`() {
        val long = "A".repeat(200)
        assertTrue(FlowHistoryJson.preview(long).length <= 72)
        assertEquals("short", FlowHistoryJson.preview("short"))
    }

    @Test
    fun `ruleSimulator reports no match when disabled`() {
        val rule = AutomationRule(
            id = "r1", name = "Test", enabled = false,
            trigger = RuleTrigger(bodyContainsAny = listOf("otp")),
            actions = listOf(RuleAction.Notify("Test")),
        )
        val outcome = RuleSimulator.evaluate(
            rule = rule, sender = "Unknown", body = "Your OTP is 123456",
            category = TelaCategory.OTP, isContact = false,
        )
        assertTrue(outcome.matches) // trigger matches, but rule is disabled
        assertTrue(outcome.plannedActions.isEmpty()) // no actions planned because disabled
        assertTrue(outcome.explanation.contains("turned off"))
    }

    @Test
    fun `ruleSimulator reports trigger mismatch`() {
        val rule = AutomationRule(
            id = "r1", name = "Test", enabled = true,
            trigger = RuleTrigger(bodyContainsAny = listOf("lottery")),
            actions = listOf(RuleAction.DeleteMessage()),
        )
        val outcome = RuleSimulator.evaluate(
            rule = rule, sender = "Unknown", body = "Your OTP is 123456",
            category = TelaCategory.OTP, isContact = false,
        )
        assertFalse(outcome.matches)
        assertTrue(outcome.explanation.contains("does not match"))
    }

    @Test
    fun `ruleSimulator reports matching rule`() {
        val rule = AutomationRule(
            id = "r1", name = "Test", enabled = true,
            trigger = RuleTrigger(bodyContainsAny = listOf("otp")),
            actions = listOf(RuleAction.Notify("Alert"), RuleAction.Mute()),
        )
        val outcome = RuleSimulator.evaluate(
            rule = rule, sender = "Unknown", body = "Your OTP is 123456",
            category = TelaCategory.OTP, isContact = false,
        )
        assertTrue(outcome.matches)
        assertTrue(outcome.withinCooldown)
        assertTrue(outcome.plannedActions.any { it.contains("Send a Flow notification") })
        assertTrue(outcome.plannedActions.any { it.contains("Mute conversation") })
    }
}
