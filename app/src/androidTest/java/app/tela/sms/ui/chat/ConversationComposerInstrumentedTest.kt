package app.tela.sms.ui.chat

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import app.tela.sms.data.Conversation
import app.tela.sms.data.TelaCategory
import org.junit.Rule
import org.junit.Test

/**
 * Device smoke test for the conversation composer: the MMS attach button is
 * present and sending stays disabled until there is text or a photo. Run with
 * `connectedDebugAndroidTest` when an emulator or device is attached.
 */
class ConversationComposerInstrumentedTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun conversation() = Conversation(
        id = "thread-1",
        name = "Test contact",
        address = "+919876543210",
        avatarColorIndex = 0,
        category = TelaCategory.PERSONAL,
        messages = emptyList(),
        unreadCount = 0,
        isPinned = false,
        simLabel = "SIM 1",
    )

    private fun showComposer() {
        composeTestRule.setContent {
            MaterialTheme {
                ConversationScreen(
                    conversation = conversation(),
                    onBack = {},
                    onSend = { _, _ -> true },
                    onTrustSender = {},
                    onBlockSender = {},
                )
            }
        }
    }

    @Test
    fun composerShowsAttachButtonAndDisablesSendWhenEmpty() {
        showComposer()
        composeTestRule.onNodeWithContentDescription("Add attachment").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Send message").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Send message").assertIsNotEnabled()
    }

    @Test
    fun sendEnablesAfterTypingText() {
        showComposer()
        composeTestRule.onNode(hasSetTextAction()).performTextInput("Hello")
        composeTestRule.onNodeWithContentDescription("Send message").assertIsEnabled()
    }
}