package app.tela.sms.ui.updates

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.tela.sms.updates.UpdateRelease
import app.tela.sms.updates.UpdateState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Device smoke test for the new-release popup and bundled "What's new" dialog.
 * Run with `connectedDebugAndroidTest` when an emulator or device is attached.
 */
class UpdateDialogsInstrumentedTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun release() = UpdateRelease(
        tagName = "v3.1.0-alpha01",
        name = "Tela 3.1.0-alpha01",
        notes = "Updates and release notes\n- New-release popup\n- Opt-in automatic downloads",
        htmlUrl = "https://example.invalid/v3.1.0-alpha01",
        publishedAt = "2027-01-01T00:00:00Z",
        apkUrl = "https://example.invalid/tela.apk",
        apkName = "tela-v3.1.0-alpha01-release.apk",
        apkSize = 2_500_000L,
        apkDigest = "sha256:abc",
        prerelease = true,
    )

    @Test
    fun availablePopupOffersUpdateRemindAndSkip() {
        var updated = false
        var skipped = false
        composeTestRule.setContent {
            MaterialTheme {
                UpdatePromptDialog(
                    state = UpdateState.Available(release()),
                    release = release(),
                    waitingForWifi = false,
                    onUpdate = { updated = true },
                    onPause = {},
                    onResume = {},
                    onCancelDownload = {},
                    onInstall = {},
                    onSkip = { skipped = true },
                    onRemindLater = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.onNodeWithText("Tela 3.1.0-alpha01 is available").assertIsDisplayed()
        composeTestRule.onNodeWithText("What's new").assertIsDisplayed()
        composeTestRule.onNodeWithText("Remind me later").assertIsDisplayed()
        composeTestRule.onNodeWithText("Skip version").performClick()
        composeTestRule.onNodeWithText("Update").performClick()
        assertTrue(updated)
        assertTrue(skipped)
    }

    @Test
    fun downloadingPopupOffersPauseAndCancel() {
        composeTestRule.setContent {
            MaterialTheme {
                UpdatePromptDialog(
                    state = UpdateState.Downloading(release(), 1_000_000L, 2_500_000L),
                    release = release(),
                    waitingForWifi = false,
                    onUpdate = {},
                    onPause = {},
                    onResume = {},
                    onCancelDownload = {},
                    onInstall = {},
                    onSkip = {},
                    onRemindLater = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.onNodeWithText("Downloading Tela 3.1.0-alpha01").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pause").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel download").assertIsDisplayed()
    }

    @Test
    fun pausedPopupOffersResume() {
        composeTestRule.setContent {
            MaterialTheme {
                UpdatePromptDialog(
                    state = UpdateState.Paused(release(), 500_000L, 2_500_000L),
                    release = release(),
                    waitingForWifi = false,
                    onUpdate = {},
                    onPause = {},
                    onResume = {},
                    onCancelDownload = {},
                    onInstall = {},
                    onSkip = {},
                    onRemindLater = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.onNodeWithText("Download paused").assertIsDisplayed()
        composeTestRule.onNodeWithText("Resume download").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel download").assertIsDisplayed()
    }

    @Test
    fun readyPopupOffersOneTapInstall() {
        composeTestRule.setContent {
            MaterialTheme {
                UpdatePromptDialog(
                    state = UpdateState.ReadyToInstall(release(), "/tmp/update.apk", needsInstallPermission = false),
                    release = release(),
                    waitingForWifi = false,
                    onUpdate = {},
                    onPause = {},
                    onResume = {},
                    onCancelDownload = {},
                    onInstall = {},
                    onSkip = {},
                    onRemindLater = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.onNodeWithText("Update ready to install").assertIsDisplayed()
        composeTestRule.onNodeWithText("Install update").assertIsDisplayed()
    }

    @Test
    fun whatsNewDialogShowsBundledNotes() {
        var dismissed = false
        composeTestRule.setContent {
            MaterialTheme {
                WhatsNewDialog(
                    version = "3.1.0-alpha01",
                    notes = "Updates and release notes\n- New-release popup",
                    onDismiss = { dismissed = true },
                )
            }
        }
        composeTestRule.onNodeWithText("What's new in Tela 3.1.0-alpha01").assertIsDisplayed()
        composeTestRule.onNodeWithText("Done").performClick()
        assertTrue(dismissed)
    }
}
