package app.tela.sms.ui

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tela.sms.BuildConfig
import app.tela.sms.data.AdaptiveShieldProfile
import app.tela.sms.data.BillDetector
import app.tela.sms.data.CleanSlateResult
import app.tela.sms.data.CleanSlateScope
import app.tela.sms.data.Conversation
import app.tela.sms.data.DetectedBill
import app.tela.sms.data.FailedPayment
import app.tela.sms.data.FraudEvidence
import app.tela.sms.data.BudgetProgress
import app.tela.sms.data.DeliveryState
import app.tela.sms.data.DuplicateMessages
import app.tela.sms.data.DuplicateSenderDetector
import app.tela.sms.data.FraudReportBuilder
import app.tela.sms.data.BudgetAlertPolicy
import app.tela.sms.data.BudgetAlertState
import app.tela.sms.data.BudgetAlertStore
import app.tela.sms.data.LedgerBudget
import app.tela.sms.data.LedgerBudgetStore
import app.tela.sms.data.LedgerCategory
import app.tela.sms.data.LedgerCorrection
import app.tela.sms.data.LedgerCsvExporter
import app.tela.sms.data.LedgerEdit
import app.tela.sms.data.LedgerEditStore
import app.tela.sms.data.LedgerSummary
import app.tela.sms.data.LedgerTransaction
import app.tela.sms.data.LedgerTrendAnalyzer
import app.tela.sms.data.LedgerTrends
import app.tela.sms.data.applyLedgerEdits
import app.tela.sms.data.MassScamDetector
import app.tela.sms.data.Message
import app.tela.sms.data.RecurringCharge
import app.tela.sms.data.RecurringDetector
import app.tela.sms.data.RefundMatch
import app.tela.sms.data.RefundMatcher
import app.tela.sms.data.ScamEducation
import app.tela.sms.data.SmsSignature
import app.tela.sms.data.UnusualSpend
import app.tela.sms.data.UnusualSpendDetector
import app.tela.sms.data.ShieldFeedback
import app.tela.sms.data.ShieldSensitivity
import app.tela.sms.data.TelaCategory
import app.tela.sms.data.TelaLedger
import app.tela.sms.data.TelaTab
import app.tela.sms.data.ThemeMode
import app.tela.sms.data.ThreadExport
import app.tela.sms.data.dominantCategory
import app.tela.sms.security.AppLockStore
import app.tela.sms.security.BackupCodec
import app.tela.sms.security.BackupSnapshot
import app.tela.sms.security.ClipboardVault
import app.tela.sms.security.FailedUnlockLog
import app.tela.sms.security.HiddenThreadStore
import app.tela.sms.security.KeyRotation
import app.tela.sms.security.LedgerLockStore
import app.tela.sms.security.PerCategoryLockStore
import app.tela.sms.security.PreviewMaskStore
import app.tela.sms.security.PreviewMode
import app.tela.sms.security.BackupConversation
import app.tela.sms.security.BackupFormat
import app.tela.sms.security.BackupMessage
import app.tela.sms.security.SecureStore
import app.tela.sms.telephony.CategoryDeleteResult
import app.tela.sms.telephony.CategoryTagStore
import app.tela.sms.telephony.ContactSimStore
import app.tela.sms.telephony.DraftStore
import app.tela.sms.telephony.FlowAutomation
import app.tela.sms.telephony.LedgerSummaryAutomation
import app.tela.sms.telephony.QuickReply
import app.tela.sms.telephony.QuickReplyStore
import app.tela.sms.telephony.ScheduledBackup
import app.tela.sms.telephony.StarredMessages
import app.tela.sms.telephony.SenderReputation
import app.tela.sms.telephony.SenderReputationStore
import app.tela.sms.telephony.MessageReminder
import app.tela.sms.telephony.MessageReminderStore
import app.tela.sms.telephony.MmsAttachmentPrep
import app.tela.sms.telephony.MmsMapping
import app.tela.sms.telephony.NotificationHelper
import app.tela.sms.telephony.ReminderScheduler
import app.tela.sms.telephony.SenderOverrides
import app.tela.sms.telephony.ShieldDigestAutomation
import app.tela.sms.telephony.ShieldLearning
import app.tela.sms.telephony.TelaIntentRequest
import app.tela.sms.telephony.TelaIntentRouter
import app.tela.sms.telephony.TelaPrefs
import app.tela.sms.telephony.TelephonyEvents
import app.tela.sms.telephony.TelephonyFormatting
import app.tela.sms.telephony.TelephonyPermissions
import app.tela.sms.telephony.TelephonyRepository
import app.tela.sms.telephony.QuietHours
import app.tela.sms.telephony.ThreadPrefs
import app.tela.sms.telephony.TrashEntry
import app.tela.sms.telephony.TrashStore
import app.tela.sms.telephony.automation.AutomationJson
import app.tela.sms.telephony.automation.AutomationRule
import app.tela.sms.telephony.automation.CategoryDndStore
import app.tela.sms.telephony.automation.ContactDnd
import app.tela.sms.telephony.automation.ContactDndStore
import app.tela.sms.telephony.automation.RulePacks
import app.tela.sms.telephony.automation.FlowHistoryEntry
import app.tela.sms.telephony.automation.FlowHistoryStore
import app.tela.sms.telephony.automation.MessageTemplate
import app.tela.sms.telephony.automation.RuleStore
import app.tela.sms.telephony.automation.ScheduledMessage
import app.tela.sms.telephony.automation.ScheduledRepeat
import app.tela.sms.telephony.automation.ScheduledStatus
import app.tela.sms.telephony.automation.ScheduledStore
import app.tela.sms.telephony.automation.TemplateSamples
import app.tela.sms.telephony.automation.TemplateStore
import app.tela.sms.updates.UpdateChannel
import app.tela.sms.updates.UpdateManager
import app.tela.sms.updates.UpdateNetworkStatus
import app.tela.sms.updates.UpdatePromptPolicy
import app.tela.sms.updates.UpdateRelease
import app.tela.sms.updates.UpdateState
import app.tela.sms.updates.WhatsNew
import app.tela.sms.widget.TelaWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** Prefill payload when another app shares text with Tela. */
data class ComposeRequest(
    val name: String = "",
    val address: String = "",
    val body: String = "",
)

/**
 * App state backed by Android's real Telephony provider.
 *
 * SMS is read, sent, marked read, blocked and deleted through the system provider.
 * Sensitive local data (blocked/trusted senders, drafts, Shield learning, thread
 * preferences, app-lock PIN hash) is encrypted with Android Keystore AES-256-GCM
 * via [SecureStore]. Clean Slate backups are encrypted before touching disk.
 */
class TelaViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)
    private val draftSaveJobs = mutableMapOf<String, Job>()

    // SharedPreferences getters throw ClassCastException if an older or corrupted
    // build stored a different type under the same key; never let that crash startup.
    private fun prefBool(key: String, default: Boolean): Boolean =
        runCatching { prefs.getBoolean(key, default) }.getOrDefault(default)

    private fun prefInt(key: String, default: Int): Int =
        runCatching { prefs.getInt(key, default) }.getOrDefault(default)

    private fun prefLong(key: String, default: Long): Long =
        runCatching { prefs.getLong(key, default) }.getOrDefault(default)

    private fun prefString(key: String, default: String?): String? =
        runCatching { prefs.getString(key, default) }.getOrDefault(default)

    /** Persisting a setting must never crash the app (disk full, read-only storage, OEM quirks). */
    private fun writePrefs(block: SharedPreferences.Editor.() -> Unit) {
        runCatching {
            val editor = prefs.edit()
            editor.block()
            editor.apply()
        }
    }

    var hasOnboarded by mutableStateOf(prefBool(TelaPrefs.KEY_ONBOARDED, false))
        private set

    val conversations = mutableStateListOf<Conversation>()

    var activeConversationId by mutableStateOf<String?>(null)
        private set

    var selectedTab by mutableStateOf(TelaTab.MESSAGES)
    var themeMode by mutableStateOf(ThemeMode.SYSTEM)

    /** Material You: follow the Android 12+ wallpaper palette (brand colours as fallback). */
    var dynamicColorEnabled by mutableStateOf(
        prefBool(TelaPrefs.KEY_DYNAMIC_COLOR, false),
    )
        private set

    var shieldEnabled by mutableStateOf(prefBool(TelaPrefs.KEY_SHIELD_ENABLED, true))
        private set
    var shieldSensitivity by mutableStateOf(
        ShieldSensitivity.fromKey(prefString(TelaPrefs.KEY_SHIELD_SENSITIVITY, null)),
    )
        private set
    var shieldDigestEnabled by mutableStateOf(
        prefBool(TelaPrefs.KEY_SHIELD_DIGEST_ENABLED, false),
    )
        private set
    var hideOtpOnLockScreen by mutableStateOf(prefBool(TelaPrefs.KEY_HIDE_OTP_LOCK, true))
        private set
    var hideNotificationContent by mutableStateOf(prefBool(TelaPrefs.KEY_HIDE_PREVIEW, true))
        private set

    /** Real default-SMS-role and permission state for the setup UI. */
    var isDefaultSmsApp by mutableStateOf(false)
        private set
    var hasSmsPermissions by mutableStateOf(false)
        private set
    val smsReady: Boolean get() = isDefaultSmsApp && hasSmsPermissions

    var isLoadingInbox by mutableStateOf(false)
        private set

    /** One-shot snackbar message for errors or confirmations. */
    var actionNotice by mutableStateOf<String?>(null)
        private set

    /** Draft text handed to the next opened conversation (sms: links, notifications). */
    var pendingDraft by mutableStateOf<String?>(null)
        private set

    /** Requests the inbox New message dialog to open prefilled (share text without a number). */
    var composeRequest by mutableStateOf<ComposeRequest?>(null)
        private set

    /** Launcher shortcut "Search messages": the inbox should open its search bar. */
    var openSearchRequest by mutableStateOf(false)
        private set

    var blockedSenderCount by mutableStateOf(
        runCatching { SenderOverrides.blockedCount(application) }.getOrDefault(0),
    )
        private set
    var trustedSenderCount by mutableStateOf(
        runCatching { SenderOverrides.trustedCount(application) }.getOrDefault(0),
    )
        private set

    /** File name of the most recent encrypted Clean Slate backup. */
    var lastBackupLabel by mutableStateOf(
        runCatching { BackupCodec.latestBackupFile(application)?.name }.getOrNull(),
    )
        private set

    /** Whether Tela checks the update channel quietly on launch (throttled to 6 hours). */
    var autoCheckUpdates by mutableStateOf(
        prefBool(TelaPrefs.KEY_AUTO_CHECK_UPDATES, true),
    )
        private set

    /**
     * Opt-in background download. Off by default: a check only finds the update and
     * the new-release popup offers it. When on, newer builds are fetched so they are
     * ready for a one-tap install (Android still asks for confirmation).
     */
    var autoDownloadUpdates by mutableStateOf(
        prefBool(TelaPrefs.KEY_AUTO_DOWNLOAD_UPDATES, false),
    )
        private set

    /** When on, automatic downloads wait for an unmetered (Wi-Fi) network. */
    var updateWifiOnly by mutableStateOf(
        prefBool(TelaPrefs.KEY_UPDATE_WIFI_ONLY, true),
    )
        private set

    /** Stable (final releases only) or Early access (also alpha and beta builds). */
    var updateChannel by mutableStateOf(
        UpdateChannel.fromKey(prefString(TelaPrefs.KEY_UPDATE_CHANNEL, null))
            ?: UpdateChannel.defaultFor(BuildConfig.VERSION_NAME),
    )
        private set

    /** True when an automatic download is waiting for Wi-Fi because of the Wi-Fi-only rule. */
    var updateWaitingForWifi by mutableStateOf(false)
        private set

    /** Current state of the update channel shown in Settings and in the update popup. */
    var updateState by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    /**
     * Release tag the user explicitly skipped. Silent auto-checks stay quiet while this
     * is the newest release, so an update can never nag or block the app. A manual
     * "Check for updates" always shows what is available, and any release newer than the
     * skipped tag is offered again automatically.
     */
    var skippedUpdateTag by mutableStateOf(
        prefString(TelaPrefs.KEY_SKIPPED_UPDATE_TAG, null),
    )
        private set

    /** Epoch millis until which the new-release popup stays quiet after "Remind me later". */
    var updateSnoozedUntilMs by mutableStateOf(
        prefLong(TelaPrefs.KEY_UPDATE_SNOOZE_UNTIL_MS, 0L),
    )
        private set

    /** Session-only: hides the popup for the current phase without skipping the release. */
    private var updatePromptHiddenKey by mutableStateOf<String?>(null)

    /** Bundled "What's new" notice shown once after an update, or opened from Settings. */
    var whatsNewVersion by mutableStateOf<String?>(null)
        private set
    var whatsNewNotes by mutableStateOf<String?>(null)
        private set

    // ---- Local Trash and category tags (v3.1 selection & safe delete) ----

    /** Messages hidden from the inbox and held in Tela's local Trash. */
    var trashEntries by mutableStateOf(
        runCatching { TrashStore.all(application) }.getOrDefault(emptyList()),
    )
        private set

    /** True while the last "move to Trash" batch can still be undone from the snackbar. */
    var canUndoTrash by mutableStateOf(false)
        private set

    /** Full-screen Trash review screen. */
    var showTrashScreen by mutableStateOf(false)
        private set

    private var lastTrashBatchIds: List<String> = emptyList()

    /** User-chosen category tags per normalized sender, stored encrypted. */
    var categoryTags by mutableStateOf(
        runCatching { CategoryTagStore.all(application) }.getOrDefault(emptyMap()),
    )
        private set

    // ---- Security & Tela Flow state ----

    var appLockEnabled by mutableStateOf(
        runCatching { AppLockStore.isEnabled(application) }.getOrDefault(false),
    )
        private set
    var isLocked by mutableStateOf(
        runCatching { AppLockStore.isEnabled(application) }.getOrDefault(false),
    )
        private set
    var unlockError by mutableStateOf<String?>(null)
        private set
    var autoLockMinutes by mutableStateOf(
        prefInt(TelaPrefs.KEY_AUTO_LOCK_MINUTES, 0).coerceAtLeast(0),
    )
        private set
    var lockOnMinimize by mutableStateOf(
        prefBool(TelaPrefs.KEY_LOCK_ON_MINIMIZE, false),
    )
        private set
    var lockOnNotificationOpen by mutableStateOf(
        prefBool(TelaPrefs.KEY_LOCK_ON_NOTIFICATION_OPEN, false),
    )
        private set

    var autoDeleteOtpMinutes by mutableStateOf(
        prefInt(TelaPrefs.KEY_AUTO_DELETE_OTP_MINUTES, 0).coerceAtLeast(0),
    )
        private set
    var quietHoursEnabled by mutableStateOf(
        prefBool(TelaPrefs.KEY_QUIET_HOURS_ENABLED, false),
    )
        private set
    var quietHolidaysEnabled by mutableStateOf(
        prefBool(TelaPrefs.KEY_QUIET_HOLIDAYS_ENABLED, false),
    )
        private set
    var quietStartHour by mutableStateOf(
        prefInt(TelaPrefs.KEY_QUIET_START_HOUR, 22).coerceIn(0, 23),
    )
        private set
    var quietEndHour by mutableStateOf(
        prefInt(TelaPrefs.KEY_QUIET_END_HOUR, 7).coerceIn(0, 23),
    )
        private set

    var mutedThreadIds by mutableStateOf(
        runCatching { ThreadPrefs.mutedThreadIds(application) }.getOrDefault(emptySet()),
    )
        private set

    /** Thread ids the user secured: screenshots blocked and inbox preview hidden. */
    var securedThreadIds by mutableStateOf(
        runCatching { ThreadPrefs.securedThreadIds(application) }.getOrDefault(emptySet()),
    )
        private set

    // ---- Flow 2.0 automation state ----

    var archivedThreadIds by mutableStateOf(
        runCatching { ThreadPrefs.archivedThreadIds(application) }.getOrDefault(emptySet()),
    )
        private set
    var templates by mutableStateOf<List<MessageTemplate>>(emptyList())
        private set
    var scheduledMessages by mutableStateOf<List<ScheduledMessage>>(emptyList())
        private set
    var automationRules by mutableStateOf<List<AutomationRule>>(emptyList())
        private set
    var contactDndMap by mutableStateOf<Map<String, ContactDnd>>(emptyMap())
        private set
    /** Per-contact default SIM choices, keyed by SenderOverrides.normalizeKey(address). */
    var contactSimOverrides by mutableStateOf<Map<String, Int>>(emptyMap())
        private set
    var flowHistoryEnabled by mutableStateOf(false)
        private set
    var flowHistory by mutableStateOf<List<FlowHistoryEntry>>(emptyList())
        private set
    var digestEnabled by mutableStateOf(prefBool(TelaPrefs.KEY_FLOW_DIGEST_ENABLED, false))
        private set
    var digestHour by mutableStateOf(prefInt(TelaPrefs.KEY_FLOW_DIGEST_HOUR, 18).coerceIn(0, 23))
        private set
    var autoCleanDays by mutableStateOf(
        AUTO_CLEAN_CATEGORIES.associateWith { category ->
            runCatching { FlowAutomation.autoCleanDays(application, category) }.getOrDefault(0)
        },
    )
        private set

    /** Locally encrypted message reminders, newest after pending ones. */
    var reminders by mutableStateOf(
        runCatching { MessageReminderStore.all(application) }.getOrDefault(emptyList()),
    )
        private set

    var shieldStats by mutableStateOf(
        runCatching { ShieldLearning.stats(application) }
            .getOrDefault(AdaptiveShieldProfile.EMPTY.stats()),
    )
        private set

    /** When on, copied one-time codes are cleared from the clipboard after a delay. */
    var clipboardGuardEnabled by mutableStateOf(
        prefBool(TelaPrefs.KEY_CLIPBOARD_GUARD_ENABLED, true),
    )
        private set
    var clipboardGuardSeconds by mutableStateOf(
        prefInt(TelaPrefs.KEY_CLIPBOARD_GUARD_SECONDS, 60).coerceIn(15, 300),
    )
        private set
    /** When on, leaving Tela clears the system clipboard as a best-effort measure. */
    var clearClipboardOnExit by mutableStateOf(
        prefBool(TelaPrefs.KEY_CLEAR_CLIPBOARD_ON_EXIT, false),
    )
        private set
    /** When on, copied message text is cleared from the clipboard after the guard delay. */
    var clearMessageClipboard by mutableStateOf(
        prefBool(TelaPrefs.KEY_CLEAR_MESSAGE_CLIPBOARD, false),
    )
        private set
    var lastKeyRotationMs by mutableStateOf(
        prefLong(TelaPrefs.KEY_LAST_KEY_ROTATION_MS, 0L),
    )
        private set

    private var lastBackgroundAt = 0L
    private var failedUnlockAttempts = 0
    private var lockoutUntil = 0L

    private var updateJob: Job? = null
    private val updateDownloadMutex = Mutex()
    private var refreshJob: Job? = null
    private var refreshGeneration = 0
    private var autoUpdateCheckStarted = false
    private var whatsNewChecked = false
    private var nextMessageId = 1L
    private var nextConversationId = 1L
    private var pendingOpenThreadId: Long? = null
    private var pendingOtpToCopy: String? = null

    // v3.0 state read during init — declared before init so delegates exist when
    // refreshPrivacyLocks()/refreshCategoryDnd()/refreshSmsSignature() run.
    var lockedCategories by mutableStateOf(setOf<TelaCategory>())
        private set
    var hiddenThreadIds by mutableStateOf(setOf<Long>())
        private set
    var showHiddenThreads by mutableStateOf(false)
        private set
    var threadPreviewModes by mutableStateOf(
        runCatching { PreviewMaskStore.threadModes(application) }.getOrDefault(emptyMap()),
    )
        private set
    var categoryPreviewModes by mutableStateOf(
        runCatching { PreviewMaskStore.categoryModes(application) }.getOrDefault(emptyMap()),
    )
        private set
    var failedUnlockLog by mutableStateOf(
        runCatching { FailedUnlockLog.read(application) }
            .getOrDefault(FailedUnlockLog.Log(0, emptyList())),
    )
        private set
    var ledgerLockEnabled by mutableStateOf(
        runCatching { LedgerLockStore.isEnabled(application) }.getOrDefault(false),
    )
        private set
    var ledgerUnlocked by mutableStateOf(false)
        private set
    var categoryUnlocked by mutableStateOf(setOf<TelaCategory>())
        private set
    var smsSignatureEnabled by mutableStateOf(false)
        private set
    var smsSignature by mutableStateOf("")
        private set
    var mutedCategories by mutableStateOf(setOf<TelaCategory>())
        private set

    init {
        refreshTelephonyStatus(triggerReload = false)
        if (smsReady) refreshInbox()
        refreshPrivacyLocks()
        refreshCategoryDnd()
        refreshSmsSignature()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { BackupCodec.deleteLegacyPlaintextBackups(application) }
            // Triggers one-time migration of plaintext blocked/trusted prefs.
            runCatching {
                SenderOverrides.blockedCount(application)
                SenderOverrides.trustedCount(application)
            }
        }
        viewModelScope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    AutomationSnapshot(
                        templates = runCatching { TemplateStore.all(application) }
                            .getOrDefault(emptyList()),
                        scheduled = runCatching {
                            ScheduledStore.all(application).sortedBy { it.sendAtEpochMs }
                        }.getOrDefault(emptyList()),
                        rules = runCatching { RuleStore.all(application) }.getOrDefault(emptyList()),
                        dnd = runCatching { ContactDndStore.all(application) }.getOrDefault(emptyMap()),
                    )
                }
                templates = loaded.templates
                scheduledMessages = loaded.scheduled
                automationRules = loaded.rules
                contactDndMap = loaded.dnd
                contactSimOverrides = runCatching { ContactSimStore.all(application) }.getOrDefault(emptyMap())
                flowHistoryEnabled = runCatching { FlowHistoryStore.isEnabled(application) }.getOrDefault(false)
                flowHistory = runCatching { FlowHistoryStore.all(application) }.getOrDefault(emptyList())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // Optional automation state stays at safe defaults.
            }
        }
        viewModelScope.launch {
            try {
                TelephonyEvents.changes.collect {
                    runCatching { refreshInbox() }
                    runCatching { refreshAutomationLists() }
                    runCatching { refreshReminders() }
                    runCatching { TelaWidgetProvider.refreshAsync(getApplication()) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
            }
        }
        viewModelScope.launch {
            try {
                TelaIntentRouter.requests.collect { request ->
                    if (request != null && hasOnboarded) {
                        runCatching { handleIntentRequest(request) }
                        runCatching { TelaIntentRouter.clear(request) }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
            }
        }
    }

    fun completeOnboarding() {
        writePrefs {
            putBoolean(TelaPrefs.KEY_ONBOARDED, true)
            // A fresh install should not show "What's new" for the build it just installed.
            putString(TelaPrefs.KEY_LAST_SEEN_VERSION, BuildConfig.VERSION_NAME)
        }
        hasOnboarded = true
        selectedTab = TelaTab.MESSAGES
        consumePendingIntent()
    }

    /** Called whenever the activity resumes, so role/permission changes are picked up. */
    fun onAppResume() {
        val app = getApplication<Application>()
        runCatching { NotificationHelper.ensureChannels(app) }
        runCatching { consumePendingEmergencyLock() }
        runCatching { maybeLockOnResume() }
        refreshTelephonyStatus(triggerReload = false)
        refreshInbox()
        refreshAutomationLists()
        refreshReminders()
        // Re-arm reminder alarms after reboot/Doze and post any due reminders once.
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { ReminderScheduler.catchUp(app) }
        }
        if (smsReady) {
            val shield = shieldEnabled
            val deleteOtpAfterMinutes = autoDeleteOtpMinutes
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    if (deleteOtpAfterMinutes > 0) FlowAutomation.cleanupExpiredOtps(app, shield)
                    // Catch up on Flow 2.0 work that alarms may have missed (Doze/reboot).
                    FlowAutomation.deliverDueScheduled(app)
                    FlowAutomation.cleanupExpiredByAge(app, shield)
                    FlowAutomation.postDigestIfDue(app)
                    ShieldDigestAutomation.postIfDue(app)
                    // v3.0.0-alpha07 catch-ups: monthly Ledger summary and scheduled backups.
                    LedgerSummaryAutomation.postIfDue(app)
                    ScheduledBackup.runIfDue(app)
                    // v3.1.0-alpha07: opt-in budget threshold alerts.
                    checkBudgetAlerts()
                }
            }
        }
        if (hasOnboarded && !isLocked) {
            runCatching { clearExpiredUpdateSnooze() }
            runCatching { maybeResumeAutoDownload() }
            if (autoCheckUpdates) {
                // autoCheckForUpdates applies the 6-hour throttle and the skip itself.
                autoUpdateCheckStarted = false
                runCatching { autoCheckForUpdates() }
            }
        }
    }

    /** Called when the activity goes to the background; starts the auto-lock timer. */
    fun onAppBackground() {
        if (appLockEnabled) {
            lastBackgroundAt = SystemClock.elapsedRealtime()
            if (lockOnMinimize) lockNow()
        }
        if (clearClipboardOnExit) clearClipboardBestEffort()
    }

    fun refreshTelephonyStatus(triggerReload: Boolean = true) {
        runCatching {
            val app = getApplication<Application>()
            val wasReady = smsReady
            val hadPermissions = hasSmsPermissions
            isDefaultSmsApp = TelephonyPermissions.isDefaultSmsApp(app)
            hasSmsPermissions = TelephonyPermissions.hasCoreSmsPermissions(app)
            if (!hadPermissions && hasSmsPermissions) TelephonyRepository.clearCaches()
            if (triggerReload && (smsReady != wasReady || hasSmsPermissions != hadPermissions)) {
                refreshInbox()
            }
        }
    }

    fun showNotice(message: String) {
        actionNotice = message
    }

    fun clearActionNotice() {
        actionNotice = null
    }

    fun consumePendingDraft() {
        pendingDraft = null
    }

    fun consumeComposeRequest() {
        composeRequest = null
    }

    fun consumeOpenSearchRequest() {
        openSearchRequest = false
    }

    fun updateDynamicColor(enabled: Boolean) {
        dynamicColorEnabled = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_DYNAMIC_COLOR, enabled) }
    }

    fun updateShieldEnabled(enabled: Boolean) {
        if (shieldEnabled == enabled) return
        shieldEnabled = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_SHIELD_ENABLED, enabled) }
        refreshInbox()
    }

    fun updateShieldSensitivity(sensitivity: ShieldSensitivity) {
        if (shieldSensitivity == sensitivity) return
        shieldSensitivity = sensitivity
        writePrefs { putString(TelaPrefs.KEY_SHIELD_SENSITIVITY, sensitivity.key) }
        actionNotice = "Shield sensitivity: ${sensitivity.label}. Stored SMS re-checked on this phone."
        refreshInbox()
    }

    fun updateShieldDigestEnabled(enabled: Boolean) {
        if (shieldDigestEnabled == enabled) return
        shieldDigestEnabled = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_SHIELD_DIGEST_ENABLED, enabled) }
        val app = getApplication<Application>()
        actionNotice = if (enabled) {
            "Weekly Shield digest on: counts only, at most once a week."
        } else {
            "Weekly Shield digest off."
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                if (enabled) {
                    ShieldDigestAutomation.scheduleWeekly(app)
                    ShieldDigestAutomation.postIfDue(app)
                } else {
                    ShieldDigestAutomation.cancelWeekly(app)
                }
            }
        }
    }

    fun updateHideOtpOnLockScreen(enabled: Boolean) {
        hideOtpOnLockScreen = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_HIDE_OTP_LOCK, enabled) }
    }

    fun updateHideNotificationContent(enabled: Boolean) {
        hideNotificationContent = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_HIDE_PREVIEW, enabled) }
    }

    // ---- App lock ----

    /** Enables the local PIN lock. Returns an error message, or null on success. */
    fun enableAppLock(pin: String, confirmPin: String): String? {
        if (!pin.all { it.isDigit() } || pin.length !in 4..6) {
            return "Use a 4–6 digit PIN."
        }
        if (pin != confirmPin) return "The PINs do not match."
        val app = getApplication<Application>()
        if (!AppLockStore.setPin(app, pin)) return "Could not save the PIN."
        appLockEnabled = true
        isLocked = false
        unlockError = null
        failedUnlockAttempts = 0
        lockoutUntil = 0L
        return null
    }

    /** Changes the lock PIN after verifying the current PIN. */
    fun changeAppLockPin(currentPin: String, newPin: String, confirmPin: String): String? {
        val app = getApplication<Application>()
        if (!AppLockStore.verifyPin(app, currentPin)) return "Current PIN is incorrect."
        if (!newPin.all { it.isDigit() } || newPin.length !in 4..6) return "Use a 4–6 digit PIN."
        if (newPin != confirmPin) return "The new PINs do not match."
        if (!AppLockStore.setPin(app, newPin)) return "Could not save the new PIN."
        appLockEnabled = true
        return null
    }

    /** Disables the PIN lock after verifying the current PIN. */
    fun disableAppLock(pin: String): String? {
        val app = getApplication<Application>()
        if (!AppLockStore.verifyPin(app, pin)) return "Incorrect PIN."
        AppLockStore.clearPin(app)
        appLockEnabled = false
        isLocked = false
        unlockError = null
        return null
    }

    fun updateAutoLockMinutes(minutes: Int) {
        val allowed = setOf(0, 1, 5, 15)
        val safe = if (minutes in allowed) minutes else 0
        autoLockMinutes = safe
        writePrefs { putInt(TelaPrefs.KEY_AUTO_LOCK_MINUTES, safe) }
    }

    fun updateLockOnMinimize(enabled: Boolean) {
        lockOnMinimize = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_LOCK_ON_MINIMIZE, enabled) }
    }

    fun updateLockOnNotificationOpen(enabled: Boolean) {
        lockOnNotificationOpen = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_LOCK_ON_NOTIFICATION_OPEN, enabled) }
    }

    /** Checks the app-lock PIN before a sensitive action without unlocking the app. */
    fun verifySensitivePin(pin: String): Boolean {
        val ok = runCatching { AppLockStore.verifyPin(getApplication(), pin) }.getOrDefault(false)
        if (!ok) recordFailedUnlock("sensitive")
        return ok
    }

    fun lockNow() {
        if (!appLockEnabled) return
        isLocked = true
        categoryUnlocked = emptySet()
        ledgerUnlocked = false
        unlockError = null
    }

    fun unlockWithPin(pin: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now < lockoutUntil) {
            val seconds = ((lockoutUntil - now) / 1000L).coerceAtLeast(1L)
            unlockError = "Too many attempts. Try again in ${seconds}s."
            return false
        }
        val app = getApplication<Application>()
        if (runCatching { AppLockStore.verifyPin(app, pin) }.getOrDefault(false)) {
            isLocked = false
            unlockError = null
            failedUnlockAttempts = 0
            lockoutUntil = 0L
            flushPendingOtpCopy()
            return true
        }
        failedUnlockAttempts++
        recordFailedUnlock("pin")
        if (failedUnlockAttempts >= MAX_UNLOCK_ATTEMPTS) {
            failedUnlockAttempts = 0
            lockoutUntil = now + UNLOCK_LOCKOUT_MS
            unlockError = "Too many attempts. Try again in 30s."
        } else {
            unlockError = "Incorrect PIN. ${MAX_UNLOCK_ATTEMPTS - failedUnlockAttempts} attempts left."
        }
        return false
    }

    /** Called after Android's own device-credential screen succeeds. */
    fun unlockWithDeviceCredential() {
        isLocked = false
        unlockError = null
        failedUnlockAttempts = 0
        lockoutUntil = 0L
        flushPendingOtpCopy()
    }

    /** Called after a successful BiometricPrompt (fingerprint/face) authentication. */
    fun unlockWithBiometric() {
        isLocked = false
        unlockError = null
        failedUnlockAttempts = 0
        lockoutUntil = 0L
        flushPendingOtpCopy()
    }

    fun clearUnlockError() {
        unlockError = null
    }

    /** Surfaces a biometric/device-credential failure message on the lock screen. */
    fun reportUnlockError(message: String) {
        unlockError = message
    }

    private fun maybeLockOnResume() {
        if (!appLockEnabled || isLocked) return
        val backgroundAt = lastBackgroundAt
        lastBackgroundAt = 0L
        if (backgroundAt <= 0L) return
        val elapsed = SystemClock.elapsedRealtime() - backgroundAt
        val timeoutMs = autoLockMinutes * 60_000L
        if (timeoutMs == 0L || elapsed >= timeoutMs) {
            isLocked = true
            categoryUnlocked = emptySet()
            ledgerUnlocked = false
            unlockError = null
        }
    }

    // ---- Tela Flow automation ----

    fun updateAutoDeleteOtpMinutes(minutes: Int) {
        val safe = if (minutes in setOf(0, 5, 15, 30, 60)) minutes else 0
        autoDeleteOtpMinutes = safe
        writePrefs { putInt(TelaPrefs.KEY_AUTO_DELETE_OTP_MINUTES, safe) }
    }

    fun updateQuietHoursEnabled(enabled: Boolean) {
        quietHoursEnabled = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_QUIET_HOURS_ENABLED, enabled) }
    }

    /**
     * Opt-in all-day silence on India's fixed-date national holidays (Republic
     * Day, Independence Day, Gandhi Jayanti). Trusted senders still alert and
     * the SMS is always saved.
     */
    fun updateQuietHolidaysEnabled(enabled: Boolean) {
        quietHolidaysEnabled = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_QUIET_HOLIDAYS_ENABLED, enabled) }
        actionNotice = if (enabled) {
            "National holiday mode on: notifications are silent on Republic Day, Independence Day and Gandhi Jayanti."
        } else {
            "National holiday mode off."
        }
    }

    fun updateQuietStartHour(hour: Int) {
        val safe = ((hour % 24) + 24) % 24
        quietStartHour = safe
        writePrefs { putInt(TelaPrefs.KEY_QUIET_START_HOUR, safe) }
    }

    fun updateQuietEndHour(hour: Int) {
        val safe = ((hour % 24) + 24) % 24
        quietEndHour = safe
        writePrefs { putInt(TelaPrefs.KEY_QUIET_END_HOUR, safe) }
    }

    // ---- Clipboard OTP guard ----

    fun updateClipboardGuardEnabled(enabled: Boolean) {
        clipboardGuardEnabled = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_CLIPBOARD_GUARD_ENABLED, enabled) }
    }

    fun updateClipboardGuardSeconds(seconds: Int) {
        val safe = seconds.coerceIn(15, 300)
        clipboardGuardSeconds = safe
        writePrefs { putInt(TelaPrefs.KEY_CLIPBOARD_GUARD_SECONDS, safe) }
    }

    fun updateClearClipboardOnExit(enabled: Boolean) {
        clearClipboardOnExit = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_CLEAR_CLIPBOARD_ON_EXIT, enabled) }
    }

    fun updateClearMessageClipboard(enabled: Boolean) {
        clearMessageClipboard = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_CLEAR_MESSAGE_CLIPBOARD, enabled) }
    }

    private var clipboardClearJob: Job? = null

    private fun clearClipboardBestEffort() {
        runCatching {
            val clipboard = getApplication<Application>()
                .getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("", ""))
        }
    }

    /** Manual clear: cancels any pending timer and empties the system clipboard. */
    fun clearClipboardNow() {
        clipboardClearJob?.cancel()
        clearClipboardBestEffort()
        actionNotice = "Clipboard cleared."
    }

    private fun scheduleClipboardClear(delayMs: Long) {
        clipboardClearJob?.cancel()
        clipboardClearJob = viewModelScope.launch {
            try {
                kotlinx.coroutines.delay(delayMs)
                clearClipboardBestEffort()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // Android may block background clipboard writes; the guard is best-effort.
            }
        }
    }

    /**
     * Best-effort clipboard guard: after a copied OTP, clears the clipboard once the
     * configured delay elapses. Android may restrict background clipboard writes, so
     * this is advisory rather than guaranteed.
     */
    fun protectClipboardOtp() {
        if (!clipboardGuardEnabled) return
        scheduleClipboardClear(clipboardGuardSeconds * 1000L)
    }

    /** Called when the user copies message text in a thread; clears it if enabled. */
    fun onMessageTextCopied() {
        if (!clearMessageClipboard) return
        scheduleClipboardClear(clipboardGuardSeconds * 1000L)
    }

    /** Rotates vault preference and app-private backup keys on a background thread. */
    fun rotateVaultKeys(onResult: (Boolean, String) -> Unit) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { KeyRotation.rotateAll(app) }.getOrElse { error ->
                    KeyRotation.Result(false, error.message ?: "Key rotation failed.")
                }
            }
            if (result.ok) {
                val now = System.currentTimeMillis()
                lastKeyRotationMs = now
                writePrefs { putLong(TelaPrefs.KEY_LAST_KEY_ROTATION_MS, now) }
            }
            onResult(result.ok, result.message)
        }
    }

    // ---- Security health ----

    /** One row of the Security Health Dashboard. */
    data class SecurityCheck(
        val title: String,
        val ok: Boolean,
        val detail: String,
        val fixLabel: String? = null,
    )

    /** Point-in-time security posture shown on the Settings health dashboard. */
    fun securityChecks(): List<SecurityCheck> = buildList {
        val app = getApplication<Application>()
        val nowMs = System.currentTimeMillis()
        val latestBackupMs = runCatching { BackupCodec.latestBackupFile(app)?.lastModified() ?: 0L }
            .getOrDefault(0L)
        val backupAgeDays = if (latestBackupMs > 0L) {
            ((nowMs - latestBackupMs) / (24L * 60L * 60L * 1000L)).coerceAtLeast(0L)
        } else {
            -1L
        }
        add(
            SecurityCheck(
                title = "App lock",
                ok = appLockEnabled,
                detail = if (appLockEnabled) {
                    "Tela asks for a PIN or device screen lock before showing messages."
                } else {
                    "Messages are visible without a PIN."
                },
                fixLabel = if (appLockEnabled) null else "Turn on",
            ),
        )
        add(
            SecurityCheck(
                title = "Lock on minimize",
                ok = appLockEnabled && lockOnMinimize,
                detail = when {
                    !appLockEnabled -> "Available once app lock is on."
                    lockOnMinimize -> "Tela locks the moment you leave it."
                    else -> "Tela waits for your auto-lock delay before locking."
                },
                fixLabel = if (appLockEnabled && !lockOnMinimize) "Turn on" else null,
            ),
        )
        add(
            SecurityCheck(
                title = "Hide notification content",
                ok = hideNotificationContent,
                detail = if (hideNotificationContent) {
                    "Message text is hidden on the lock screen."
                } else {
                    "Notifications can show message text."
                },
                fixLabel = if (hideNotificationContent) null else "Turn on",
            ),
        )
        add(
            SecurityCheck(
                title = "Hide OTP on lock screen",
                ok = hideOtpOnLockScreen,
                detail = if (hideOtpOnLockScreen) {
                    "Verification codes are masked in notifications."
                } else {
                    "OTP notifications may reveal codes."
                },
                fixLabel = if (hideOtpOnLockScreen) null else "Turn on",
            ),
        )
        val previewOverrides = categoryPreviewModes.size + threadPreviewModes.size
        val securedConversations = securedThreadIds.size
        val previewProtected = hideNotificationContent || securedConversations > 0 || previewOverrides > 0
        add(
            SecurityCheck(
                title = "Notification previews",
                ok = previewProtected,
                detail = if (previewProtected) {
                    "Previews are limited by your default, $securedConversations secured " +
                        "conversation${if (securedConversations == 1) "" else "s"} and $previewOverrides override${if (previewOverrides == 1) "" else "s"}."
                } else {
                    "Message text can appear in notifications for every conversation."
                },
                fixLabel = if (previewProtected) null else "Hide text",
            ),
        )
        add(
            SecurityCheck(
                title = "Clipboard OTP guard",
                ok = clipboardGuardEnabled,
                detail = if (clipboardGuardEnabled) {
                    "Copied one-time codes clear after ${clipboardGuardSeconds}s." +
                        if (clearMessageClipboard) " Copied message text clears too." else ""
                } else {
                    "Copied OTPs stay on the clipboard."
                },
                fixLabel = if (clipboardGuardEnabled) null else "Turn on",
            ),
        )
        add(
            SecurityCheck(
                title = "Clear clipboard on leave",
                ok = clearClipboardOnExit,
                detail = if (clearClipboardOnExit) {
                    "Leaving Tela clears the clipboard (best effort)."
                } else {
                    "Copied text can stay on the clipboard after you leave Tela."
                },
                fixLabel = if (clearClipboardOnExit) null else "Turn on",
            ),
        )
        add(
            SecurityCheck(
                title = "Tela Shield",
                ok = shieldEnabled,
                detail = if (shieldEnabled) {
                    "Spam and fraud scanning is active."
                } else {
                    "Shield scanning is off."
                },
                fixLabel = if (shieldEnabled) null else "Turn on",
            ),
        )
        add(
            SecurityCheck(
                title = "Encrypted backup",
                ok = lastBackupLabel != null,
                detail = if (lastBackupLabel != null) {
                    val age = when (backupAgeDays) {
                        0L -> "from today"
                        1L -> "1 day old"
                        else -> "$backupAgeDays days old"
                    }
                    "Latest backup ($lastBackupLabel) is encrypted and $age."
                } else {
                    "No encrypted backup saved yet."
                },
            ),
        )
        val unprotected = unprotectedSensitiveThreadCount()
        add(
            SecurityCheck(
                title = "Screenshot protection",
                ok = unprotected == 0,
                detail = if (unprotected == 0) {
                    "OTP and transaction conversations are protected from screenshots."
                } else {
                    "$unprotected sensitive conversation${if (unprotected == 1) "" else "s"} can still be screenshotted while open."
                },
                fixLabel = if (unprotected == 0) null else "Protect",
            ),
        )
        val backupInterval = scheduledBackupDays
        val backupLastRun = runCatching { ScheduledBackup.lastRunEpochMs(getApplication()) }.getOrDefault(0L)
        val backupFresh = backupInterval > 0 && backupLastRun > 0L &&
            System.currentTimeMillis() - backupLastRun <= (backupInterval + 2L) * 24L * 60L * 60L * 1000L
        add(
            SecurityCheck(
                title = "Scheduled backups",
                ok = backupFresh,
                detail = when {
                    backupInterval <= 0 -> "Scheduled encrypted backups are off."
                    backupLastRun <= 0L -> "Scheduled backups are on but have not run yet."
                    backupFresh -> "Encrypted backup every $backupInterval days; last run ${scheduledBackupLastRunLabel()}."
                    else -> "Last scheduled backup is older than expected; open Tela to catch up."
                },
            ),
        )
        val lastUpdateCheck = prefLong(TelaPrefs.KEY_LAST_UPDATE_CHECK_MS, 0L)
        val updateAgeDays = if (lastUpdateCheck > 0L) {
            ((nowMs - lastUpdateCheck) / (24L * 60L * 60L * 1000L)).coerceAtLeast(0L)
        } else {
            -1L
        }
        add(
            SecurityCheck(
                title = "Update status",
                ok = lastUpdateCheck > 0L && updateAgeDays <= 7L,
                detail = when {
                    lastUpdateCheck <= 0L -> "Updates have not been checked on this phone yet."
                    updateAgeDays <= 7L -> "Current build ${BuildConfig.VERSION_NAME}; updates checked $updateAgeDays day(s) ago."
                    else -> "Last update check was $updateAgeDays days ago. Check for updates in Settings."
                },
            ),
        )
        val unlockLog = failedUnlockLog
        val lastAttempt = unlockLog.lastEntry?.timestampMs?.let {
            SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(it))
        }
        add(
            SecurityCheck(
                title = "Failed unlock attempts",
                ok = unlockLog.total == 0,
                detail = if (unlockLog.total == 0) {
                    "No failed unlock attempts are recorded on this phone."
                } else {
                    "${unlockLog.total} failed unlock attempt${if (unlockLog.total == 1) "" else "s"} " +
                        "recorded locally${if (lastAttempt != null) "; last $lastAttempt" else ""}."
                },
            ),
        )
    }

    // ---- Shield learning ----

    fun resetShieldLearning() {
        val app = getApplication<Application>()
        ShieldLearning.reset(app)
        shieldStats = ShieldLearning.stats(app)
        actionNotice = "Shield's learned behaviour was cleared."
        refreshInbox()
    }

    fun blockedSenders(): List<String> =
        SenderOverrides.blockedKeys(getApplication()).sorted()

    fun trustedSenders(): List<String> =
        SenderOverrides.trustedKeys(getApplication()).sorted()

    fun removeBlockedSender(address: String) {
        val app = getApplication<Application>()
        SenderOverrides.unblock(app, address)
        refreshSenderCounts()
        actionNotice = "Unblocked $address."
        refreshInbox()
    }

    fun removeTrustedSender(address: String) {
        val app = getApplication<Application>()
        SenderOverrides.removeTrust(app, address)
        refreshSenderCounts()
        actionNotice = "Removed trust for $address."
        refreshInbox()
    }

    private fun refreshSenderCounts() {
        val app = getApplication<Application>()
        blockedSenderCount = SenderOverrides.blockedCount(app)
        trustedSenderCount = SenderOverrides.trustedCount(app)
    }

    // ---- Drafts ----

    fun savedDraft(address: String): String =
        DraftStore.get(getApplication(), address)

    fun saveDraft(address: String, draft: String) {
        val app = getApplication<Application>()
        val key = SenderOverrides.normalizeKey(address)
        if (key.isEmpty()) return
        draftSaveJobs.remove(key)?.cancel()
        draftSaveJobs[key] = viewModelScope.launch {
            kotlinx.coroutines.delay(350)
            withContext(Dispatchers.IO) {
                runCatching { DraftStore.save(app, address, draft) }
            }
            draftSaveJobs.remove(key)
        }
    }

    // ---- Thread pin / mute ----

    fun togglePinConversation(id: String) {
        val app = getApplication<Application>()
        val index = conversations.indexOfFirst { it.id == id }
        if (index < 0) return
        val conversation = conversations[index]
        val threadId = conversation.threadId
        if (threadId == null) {
            actionNotice = "Send a message first, then pin this conversation."
            return
        }
        val pinned = ThreadPrefs.togglePin(app, threadId)
        conversations[index] = conversation.copy(isPinned = pinned)
        actionNotice = if (pinned) "Conversation pinned." else "Conversation unpinned."
    }

    fun toggleMuteConversation(id: String) {
        val app = getApplication<Application>()
        val index = conversations.indexOfFirst { it.id == id }
        if (index < 0) return
        val conversation = conversations[index]
        val threadId = conversation.threadId
        if (threadId == null) {
            actionNotice = "Send a message first, then mute this conversation."
            return
        }
        val muted = ThreadPrefs.toggleMute(app, threadId)
        mutedThreadIds = ThreadPrefs.mutedThreadIds(app)
        if (muted) NotificationHelper.cancel(app, threadId)
        actionNotice = if (muted) "Notifications muted for this conversation." else "Notifications unmuted."
    }

    fun isConversationMuted(conversation: Conversation): Boolean =
        conversation.threadId?.let { it in mutedThreadIds } ?: false

    /** Toggles the "secure" flag: blocks screenshots/recents and hides the inbox preview. */
    fun toggleSecureConversation(id: String) {
        val app = getApplication<Application>()
        val index = conversations.indexOfFirst { it.id == id }
        if (index < 0) return
        val conversation = conversations[index]
        val threadId = conversation.threadId
        if (threadId == null) {
            actionNotice = "Send a message first, then secure this conversation."
            return
        }
        val secured = ThreadPrefs.toggleSecure(app, threadId)
        securedThreadIds = ThreadPrefs.securedThreadIds(app)
        actionNotice = if (secured) {
            "Conversation secured: screenshots blocked and preview hidden."
        } else {
            "Conversation unsecured."
        }
    }

    fun isConversationSecured(conversation: Conversation): Boolean =
        conversation.threadId?.let { it in securedThreadIds } ?: false

    // ---- Flow 2.0 automation ----

    private fun refreshAutomationLists() {
        val app = getApplication<Application>()
        val currentTemplates = templates
        viewModelScope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    AutomationSnapshot(
                        templates = currentTemplates,
                        scheduled = runCatching { ScheduledStore.all(app).sortedBy { it.sendAtEpochMs } }
                            .getOrDefault(emptyList()),
                        rules = runCatching { RuleStore.all(app) }.getOrDefault(emptyList()),
                        dnd = runCatching { ContactDndStore.all(app) }.getOrDefault(emptyMap()),
                        contactSim = runCatching { ContactSimStore.all(app) }.getOrDefault(emptyMap()),
                        flowHistoryEnabled = runCatching { FlowHistoryStore.isEnabled(app) }.getOrDefault(false),
                        flowHistory = runCatching { FlowHistoryStore.all(app) }.getOrDefault(emptyList()),
                    )
                }
                scheduledMessages = loaded.scheduled
                automationRules = loaded.rules
                contactDndMap = loaded.dnd
                contactSimOverrides = loaded.contactSim
                flowHistoryEnabled = loaded.flowHistoryEnabled
                flowHistory = loaded.flowHistory
                archivedThreadIds = runCatching { ThreadPrefs.archivedThreadIds(app) }
                    .getOrDefault(archivedThreadIds)
                mutedThreadIds = runCatching { ThreadPrefs.mutedThreadIds(app) }
                    .getOrDefault(mutedThreadIds)
                securedThreadIds = runCatching { ThreadPrefs.securedThreadIds(app) }
                    .getOrDefault(securedThreadIds)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // Keep the previous lists if an optional automation read fails.
            }
        }
    }

    // Templates

    fun saveTemplate(name: String, body: String, id: String? = null) {
        val app = getApplication<Application>()
        val trimmedBody = body.trim()
        if (trimmedBody.isEmpty()) {
            actionNotice = "Template text can't be empty."
            return
        }
        val existing = templates
        val isNew = id == null || existing.none { it.id == id }
        if (isNew && existing.size >= AutomationJson.MAX_TEMPLATES) {
            actionNotice = "Template limit reached (${AutomationJson.MAX_TEMPLATES}). Delete one first."
            return
        }
        val template = MessageTemplate(
            id = id ?: UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { trimmedBody.take(20) },
            body = trimmedBody,
        )
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                runCatching { TemplateStore.save(app, template) }.getOrDefault(existing)
            }
            templates = updated
            actionNotice = if (isNew) "Template saved." else "Template updated."
        }
    }

    fun deleteTemplate(id: String) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            templates = withContext(Dispatchers.IO) {
                runCatching { TemplateStore.delete(app, id) }.getOrDefault(templates)
            }
            actionNotice = "Template deleted."
        }
    }

    /**
     * Imports bundled regional reply samples into Templates. Samples whose body
     * already exists are skipped, so adding twice never duplicates. [language]
     * is null for every language.
     */
    fun addTemplateSamples(language: String?) {
        val app = getApplication<Application>()
        val wanted = if (language == null) {
            TemplateSamples.samples
        } else {
            TemplateSamples.forLanguage(language)
        }
        if (wanted.isEmpty()) return
        viewModelScope.launch {
            var added = 0
            templates = withContext(Dispatchers.IO) {
                var current = templates
                wanted.forEach { sample ->
                    val exists = current.any { it.body == sample.body }
                    if (exists) return@forEach
                    val saved = runCatching {
                        TemplateStore.save(
                            app,
                            MessageTemplate(
                                id = UUID.randomUUID().toString(),
                                name = "${sample.language}: ${sample.context}",
                                body = sample.body,
                            ),
                        )
                    }.getOrNull()
                    if (saved != null && saved.size > current.size) {
                        current = saved
                        added++
                    }
                }
                current
            }
            actionNotice = if (added > 0) {
                "Added $added ${language ?: "regional"} sample${if (added == 1) "" else "s"} to Templates."
            } else {
                "Those samples are already in Templates."
            }
        }
    }

    // Scheduled send

    fun scheduleMessage(
        address: String,
        body: String,
        atEpochMs: Long,
        subscriptionId: Int = -1,
        repeat: ScheduledRepeat = ScheduledRepeat.NONE,
    ): Boolean {
        val app = getApplication<Application>()
        val trimmedBody = body.trim()
        if (!smsReady) {
            actionNotice = "Set Tela as your default SMS app first."
            return false
        }
        if (address.isBlank()) {
            actionNotice = "Add a phone number first."
            return false
        }
        if (trimmedBody.isEmpty()) {
            actionNotice = "Message is empty."
            return false
        }
        if (atEpochMs <= System.currentTimeMillis()) {
            actionNotice = "Choose a time in the future."
            return false
        }
        if (scheduledMessages.count { it.status == ScheduledStatus.PENDING } >= AutomationJson.MAX_SCHEDULED) {
            actionNotice = "Scheduled message limit reached (${AutomationJson.MAX_SCHEDULED})."
            return false
        }
        val resolvedSubscriptionId = if (subscriptionId >= 0) {
            subscriptionId
        } else {
            runCatching {
                ContactSimStore.resolve(
                    context = app,
                    address = address.trim(),
                    threadSubscriptionId = -1,
                    defaultSubscriptionId = TelephonyPermissions.defaultSmsSubscriptionId(app),
                )
            }.getOrDefault(-1)
        }
        val message = ScheduledMessage(
            id = UUID.randomUUID().toString(),
            address = address.trim(),
            body = trimmedBody,
            sendAtEpochMs = atEpochMs,
            subscriptionId = resolvedSubscriptionId,
            repeat = repeat,
        )
        scheduledMessages = (scheduledMessages + message).sortedBy { it.sendAtEpochMs }
        viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) {
                runCatching {
                    ScheduledStore.upsert(app, message).also {
                        FlowAutomation.scheduleMessageSend(app, message)
                    }
                }.getOrDefault(scheduledMessages)
            }
            scheduledMessages = stored.sortedBy { it.sendAtEpochMs }
            actionNotice = if (repeat == ScheduledRepeat.NONE) {
                "Scheduled for ${formatScheduledTime(atEpochMs)}."
            } else {
                "Scheduled for ${formatScheduledTime(atEpochMs)}, repeating ${repeat.label.lowercase()}."
            }
        }
        return true
    }

    /**
     * Edits a scheduled message that has not gone out yet: text, send time and
     * recurrence. The old alarm is cancelled and a fresh one registered. Only
     * PENDING messages can be edited; sent, failed and cancelled ones cannot.
     */
    fun editScheduled(
        id: String,
        newBody: String,
        newTimeEpochMs: Long,
        repeat: ScheduledRepeat,
    ): Boolean {
        val app = getApplication<Application>()
        val existing = scheduledMessages.firstOrNull { it.id == id } ?: return false
        if (existing.status != ScheduledStatus.PENDING) {
            actionNotice = "Only scheduled messages that have not gone out can be edited."
            return false
        }
        val trimmedBody = newBody.trim()
        if (trimmedBody.isEmpty()) {
            actionNotice = "Message is empty."
            return false
        }
        if (newTimeEpochMs <= System.currentTimeMillis()) {
            actionNotice = "Choose a time in the future."
            return false
        }
        val edited = existing.copy(
            body = trimmedBody,
            sendAtEpochMs = newTimeEpochMs,
            repeat = repeat,
        )
        scheduledMessages = scheduledMessages
            .map { if (it.id == id) edited else it }
            .sortedBy { it.sendAtEpochMs }
        viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) {
                runCatching {
                    FlowAutomation.cancelScheduledAlarm(app, id)
                    ScheduledStore.upsert(app, edited)
                    FlowAutomation.scheduleMessageSend(app, edited)
                    ScheduledStore.all(app)
                }.getOrDefault(scheduledMessages)
            }
            scheduledMessages = stored.sortedBy { it.sendAtEpochMs }
            actionNotice = "Scheduled message updated for ${formatScheduledTime(newTimeEpochMs)}."
        }
        return true
    }

    fun cancelScheduled(id: String) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) {
                runCatching {
                    FlowAutomation.cancelScheduledAlarm(app, id)
                    ScheduledStore.updateStatus(app, id, ScheduledStatus.CANCELLED)
                    ScheduledStore.all(app)
                }.getOrDefault(scheduledMessages)
            }
            scheduledMessages = stored.sortedBy { it.sendAtEpochMs }
            actionNotice = "Scheduled message cancelled."
        }
    }

    fun deleteScheduled(id: String) {
        val app = getApplication<Application>()
        scheduledMessages = scheduledMessages.filterNot { it.id == id }
        viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) {
                runCatching {
                    FlowAutomation.cancelScheduledAlarm(app, id)
                    ScheduledStore.delete(app, id)
                    ScheduledStore.all(app).sortedBy { it.sendAtEpochMs }
                }.getOrDefault(scheduledMessages)
            }
            scheduledMessages = stored
        }
    }

    fun pendingScheduledCountFor(address: String): Int {
        val key = SenderOverrides.normalizeKey(address)
        return scheduledMessages.count {
            it.status == ScheduledStatus.PENDING && SenderOverrides.normalizeKey(it.address) == key
        }
    }

    private fun formatScheduledTime(epochMs: Long): String =
        SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(epochMs))

    // Archiving

    fun toggleArchiveConversation(id: String) {
        val app = getApplication<Application>()
        val index = conversations.indexOfFirst { it.id == id }
        if (index < 0) return
        val threadId = conversations[index].threadId
        if (threadId == null) {
            actionNotice = "Send a message first, then archive this conversation."
            return
        }
        val archived = ThreadPrefs.toggleArchive(app, threadId)
        archivedThreadIds = ThreadPrefs.archivedThreadIds(app)
        actionNotice = if (archived) {
            "Conversation archived. SMS are kept and the Archived filter shows it."
        } else {
            "Conversation moved back to the inbox."
        }
    }

    fun isConversationArchived(conversation: Conversation): Boolean =
        conversation.threadId?.let { it in archivedThreadIds } ?: false

    // Per-contact DND

    fun contactDnd(address: String): ContactDnd? =
        contactDndMap[SenderOverrides.normalizeKey(address)]

    fun isContactDndActive(address: String): Boolean =
        contactDndMap[SenderOverrides.normalizeKey(address)]?.enabled == true

    fun setContactDnd(address: String, dnd: ContactDnd?) {
        val app = getApplication<Application>()
        val key = SenderOverrides.normalizeKey(address)
        runCatching {
            if (dnd == null || !dnd.enabled) {
                ContactDndStore.remove(app, address)
            } else {
                ContactDndStore.set(app, dnd)
            }
        }
        contactDndMap = runCatching { ContactDndStore.all(app) }.getOrDefault(contactDndMap)
        actionNotice = if (dnd != null && dnd.enabled) {
            "Notifications silenced for this contact during " +
                "${QuietHours.formatHour(dnd.startHour)}–${QuietHours.formatHour(dnd.endHour)}."
        } else if (key.isNotEmpty()) {
            "Contact DND turned off."
        } else {
            null
        }
    }

    // Per-contact default SIM

    fun contactSim(address: String): Int? =
        contactSimOverrides[SenderOverrides.normalizeKey(address)]?.takeIf { it >= 0 }

    fun isSenderTrusted(address: String): Boolean =
        runCatching { SenderOverrides.isTrusted(getApplication<Application>(), address) }
            .getOrDefault(false)

    fun setContactSim(address: String, subscriptionId: Int) {
        val app = getApplication<Application>()
        if (subscriptionId < 0) {
            actionNotice = "Choose an active SIM first."
            return
        }
        runCatching { ContactSimStore.set(app, address, subscriptionId) }
        contactSimOverrides = runCatching { ContactSimStore.all(app) }.getOrDefault(contactSimOverrides)
        val label = TelephonyRepository.simLabel(app, subscriptionId)
        actionNotice = "New messages to this contact will use $label."
    }

    fun clearContactSim(address: String) {
        val app = getApplication<Application>()
        runCatching { ContactSimStore.remove(app, address) }
        contactSimOverrides = runCatching { ContactSimStore.all(app) }.getOrDefault(contactSimOverrides)
        actionNotice = "This contact will follow the thread / default SIM again."
    }

    // Emergency lock

    /** Consumes a lock request left by the Quick Settings tile before or during launch. */
    private fun consumePendingEmergencyLock() {
        if (!prefBool(TelaPrefs.KEY_EMERGENCY_LOCK_PENDING, false)) return
        writePrefs { remove(TelaPrefs.KEY_EMERGENCY_LOCK_PENDING) }
        emergencyLock()
    }

    /**
     * Immediately locks Tela when a PIN lock is configured. Also closes the open
     * conversation and clears the clipboard as a best-effort privacy measure.
     */
    fun emergencyLock() {
        if (!appLockEnabled) {
            actionNotice = "Set a PIN lock first, then Emergency lock will work instantly."
            return
        }
        activeConversationId = null
        clipboardClearJob?.cancel()
        clearClipboardBestEffort()
        runCatching {
            val manager = getApplication<Application>()
                .getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            manager?.cancelAll()
        }
        isLocked = true
        categoryUnlocked = emptySet()
        ledgerUnlocked = false
        unlockError = null
        actionNotice = "Tela locked. Clipboard cleared and notifications hidden."
    }

    // Flow history

    fun updateFlowHistoryEnabled(enabled: Boolean) {
        val app = getApplication<Application>()
        runCatching { FlowHistoryStore.setEnabled(app, enabled) }
        flowHistoryEnabled = runCatching { FlowHistoryStore.isEnabled(app) }.getOrDefault(enabled)
        flowHistory = if (enabled) {
            runCatching { FlowHistoryStore.all(app) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        actionNotice = if (enabled) {
            "Flow history on: the last 100 rule firings stay encrypted on this phone."
        } else {
            "Flow history off and deleted."
        }
    }

    fun clearFlowHistory() {
        val app = getApplication<Application>()
        runCatching { FlowHistoryStore.clear(app) }
        flowHistory = emptyList()
        actionNotice = "Flow history cleared."
    }

    // Rules

    fun saveRule(rule: AutomationRule) {
        val app = getApplication<Application>()
        val existing = automationRules
        val isNew = existing.none { it.id == rule.id }
        if (isNew && existing.size >= AutomationJson.MAX_RULES) {
            actionNotice = "Rule limit reached (${AutomationJson.MAX_RULES}). Delete one first."
            return
        }
        val previous = existing.firstOrNull { it.id == rule.id }
        val toSave = rule.copy(lastFiredEpochMs = previous?.lastFiredEpochMs ?: rule.lastFiredEpochMs)
        viewModelScope.launch {
            automationRules = withContext(Dispatchers.IO) {
                runCatching { RuleStore.upsert(app, toSave) }.getOrDefault(existing)
            }
            actionNotice = if (isNew) "Rule saved." else "Rule updated."
        }
    }

    fun deleteRule(id: String) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            automationRules = withContext(Dispatchers.IO) {
                runCatching {
                    RuleStore.delete(app, id)
                    RuleStore.all(app)
                }.getOrDefault(automationRules)
            }
            actionNotice = "Rule deleted."
        }
    }

    fun setRuleEnabled(id: String, enabled: Boolean) {
        val app = getApplication<Application>()
        automationRules = automationRules.map { if (it.id == id) it.copy(enabled = enabled) else it }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { RuleStore.setEnabled(app, id, enabled) }
        }
    }

    // Auto-clean & daily digest

    fun updateAutoCleanDays(category: TelaCategory, days: Int) {
        val app = getApplication<Application>()
        val clean = days.coerceAtLeast(0)
        writePrefs { putInt(TelaPrefs.autoCleanKey(category.name), clean) }
        autoCleanDays = autoCleanDays + (category to clean)
        actionNotice = if (clean <= 0) {
            "Auto-delete for ${category.label} turned off."
        } else {
            "Auto-delete ${category.label} older than $clean days."
        }
        if (clean > 0) {
            val shield = shieldEnabled
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { FlowAutomation.cleanupExpiredByAge(app, shield) }
            }
        }
    }

    fun updateDigest(enabled: Boolean, hour: Int) {
        val app = getApplication<Application>()
        val cleanHour = hour.coerceIn(0, 23)
        digestEnabled = enabled
        digestHour = cleanHour
        writePrefs {
            putBoolean(TelaPrefs.KEY_FLOW_DIGEST_ENABLED, enabled)
            putInt(TelaPrefs.KEY_FLOW_DIGEST_HOUR, cleanHour)
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                if (enabled) {
                    FlowAutomation.scheduleDailyDigest(app, cleanHour)
                } else {
                    FlowAutomation.cancelDailyDigest(app)
                }
            }
        }
        actionNotice = if (enabled) {
            "Daily digest on at ${QuietHours.formatHour(cleanHour)}."
        } else {
            "Daily digest off."
        }
    }

    /** Reloads real SMS from the Telephony provider on a background thread. */
    fun refreshInbox() {
        runCatching {
            val app = getApplication<Application>()
            val shield = shieldEnabled
            val sensitivity = shieldSensitivity
            val generation = ++refreshGeneration
            refreshJob?.cancel()
            if (!smsReady) {
                refreshJob = null
                applyLoadedConversations(emptyList())
                isLoadingInbox = false
            } else {
                val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
                    isLoadingInbox = true
                    try {
                        val loaded = withContext(Dispatchers.IO) {
                            TelephonyRepository.loadConversations(app, shield, sensitivity)
                        }
                        if (generation == refreshGeneration) {
                            applyLoadedConversations(loaded)
                            isLoadingInbox = false
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Throwable) {
                        if (generation == refreshGeneration) {
                            isLoadingInbox = false
                            actionNotice = "Could not read SMS: ${error.message ?: "permission or system error"}"
                        }
                    }
                }
                refreshJob = job
                job.start()
            }
        }.onFailure { error ->
            isLoadingInbox = false
            actionNotice = "Could not refresh messages: ${error.message ?: "unexpected error"}"
        }
    }

    private fun applyLoadedConversations(loaded: List<Conversation>) {
        // Local Trash hides provider rows without deleting them, and user tags
        // override Shield's automatic category until cleared.
        val trashedIds = trashEntries.mapTo(HashSet()) { it.messageId }
        val visibleLoaded = loaded.mapNotNull { conversation ->
            val visible = if (trashedIds.isEmpty()) {
                conversation
            } else {
                val messages = conversation.messages.filter { it.id !in trashedIds }
                if (messages.isEmpty() && conversation.threadId != null) return@mapNotNull null
                conversation.copy(
                    messages = messages,
                    unreadCount = messages.count { !it.isOutgoing && it.isUnread },
                )
            }
            CategoryTagStore.applyTag(visible, categoryTags)
        }
        val loadedKeys = visibleLoaded.map { SenderOverrides.normalizeKey(it.address) }.toSet()
        val drafts = conversations.filter { conversation ->
            conversation.threadId == null &&
                SenderOverrides.normalizeKey(conversation.address) !in loadedKeys
        }.distinctBy { SenderOverrides.normalizeKey(it.address) }
        // LazyColumn uses conversation.id as its key: duplicate ids would crash
        // composition, so merge through a map and keep the first occurrence.
        val mergedById = LinkedHashMap<String, Conversation>(drafts.size + visibleLoaded.size)
        for (conversation in drafts + visibleLoaded) {
            mergedById.putIfAbsent(conversation.id, conversation)
        }
        val merged = mergedById.values.toList()

        val activeBefore = conversations.firstOrNull { it.id == activeConversationId }
        conversations.clear()
        conversations.addAll(merged)

        if (activeBefore != null) {
            val activeKey = SenderOverrides.normalizeKey(activeBefore.address)
            val mapped = if (activeBefore.threadId != null) {
                merged.firstOrNull { it.threadId == activeBefore.threadId }
            } else {
                merged.firstOrNull { SenderOverrides.normalizeKey(it.address) == activeKey }
            }
            activeConversationId = mapped?.id
            if (mapped != null && mapped.threadId != null &&
                (mapped.unreadCount > 0 || mapped.messages.any { it.isUnread })
            ) {
                markReadInternal(mapped.id, updateProvider = true)
            }
        }

        val pendingThread = pendingOpenThreadId
        if (pendingThread != null) {
            val target = merged.firstOrNull { it.threadId == pendingThread }
            if (target != null) {
                pendingOpenThreadId = null
                selectedTab = TelaTab.MESSAGES
                openConversation(target.id)
            }
        }
        runCatching { TelaWidgetProvider.refreshAsync(getApplication()) }
    }

    fun activeConversation(): Conversation? =
        conversations.firstOrNull { it.id == activeConversationId }

    fun openConversation(id: String) {
        if (conversations.none { it.id == id }) return
        activeConversationId = id
        markReadInternal(id, updateProvider = true)
    }

    fun closeConversation() {
        activeConversationId = null
    }

    private fun markReadInternal(id: String, updateProvider: Boolean) {
        val index = conversations.indexOfFirst { it.id == id }
        if (index < 0) return
        val current = conversations[index]
        val hadUnread = current.unreadCount > 0 || current.messages.any { it.isUnread }
        if (hadUnread) {
            conversations[index] = current.copy(
                unreadCount = 0,
                messages = current.messages.map { message ->
                    if (!message.isOutgoing && message.isUnread) message.copy(isUnread = false) else message
                },
            )
            runCatching { TelaWidgetProvider.refreshAsync(getApplication()) }
        }
        val threadId = current.threadId ?: return
        val app = getApplication<Application>()
        NotificationHelper.cancel(app, threadId)
        if (updateProvider && hadUnread) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { TelephonyRepository.markThreadRead(app, threadId) }
            }
        }
    }

    /**
     * Sends a real SMS through SmsManager, or an MMS when [attachments] is set
     * (each photo is prepared on this phone and uploaded through Android's system
     * MMS service). Returns false when the draft should stay in the composer
     * (setup missing, blank, or too many photos); true once the message is queued.
     */
    fun sendMessage(text: String, attachments: List<MmsAttachmentPrep.Pick> = emptyList()): Boolean {
        val id = activeConversationId ?: return false
        val trimmed = text.trim()
        if (trimmed.isEmpty() && attachments.isEmpty()) return false
        MmsAttachmentPrep.rejectionForCount(attachments.size)?.let { reason ->
            actionNotice = reason
            return false
        }
        val app = getApplication<Application>()
        if (!smsReady) {
            actionNotice = when {
                !isDefaultSmsApp && !hasSmsPermissions ->
                    "Set Tela as your default SMS app and allow SMS permissions first."
                !isDefaultSmsApp -> "Set Tela as your default SMS app first."
                else -> "Allow SMS permissions to send messages."
            }
            return false
        }
        val index = conversations.indexOfFirst { it.id == id }
        if (index < 0) return false
        val current = conversations[index]
        if (current.address.isBlank()) {
            actionNotice = "Add a phone number before sending."
            return false
        }
        val now = System.currentTimeMillis()
        val isMms = attachments.isNotEmpty()
        val signedBody = runCatching { SmsSignature.apply(app, trimmed) }.getOrDefault(trimmed)
        val optimisticId = "pending-${nextMessageId++}"
        val optimistic = Message(
            id = optimisticId,
            body = if (isMms) signedBody.ifBlank { "MMS" } else signedBody,
            timeLabel = TelephonyFormatting.formatMessageTime(now),
            isOutgoing = true,
            category = TelaCategory.PERSONAL,
            status = DeliveryState.SENDING,
            timestamp = now,
            threadId = current.threadId,
            isMms = isMms,
        )
        conversations[index] = current.copy(messages = current.messages + optimistic)

        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val subscriptionId = ContactSimStore.resolve(
                        context = app,
                        address = current.address,
                        threadSubscriptionId = current.subscriptionId,
                        defaultSubscriptionId = TelephonyPermissions.defaultSmsSubscriptionId(app),
                    )
                    if (attachments.isEmpty()) {
                        TelephonyRepository.sendSms(
                            context = app,
                            address = current.address,
                            body = signedBody,
                            existingThreadId = current.threadId,
                            requestedSubscriptionId = subscriptionId,
                        )
                    } else {
                        val prepared = MmsAttachmentPrep.prepareAll(app, attachments)
                        TelephonyRepository.sendMms(
                            context = app,
                            address = current.address,
                            body = signedBody,
                            attachments = prepared,
                            requestedSubscriptionId = subscriptionId,
                        )
                    }
                }
            }
            outcome.onSuccess {
                learnAsync(current.address, ShieldFeedback.ENGAGED, trimmed)
                // An MMS row only appears once the carrier upload finishes and the
                // system MMS service persists it; MmsStatusReceiver refreshes then.
                // Refreshing now would drop the optimistic bubble too early.
                if (attachments.isEmpty()) TelephonyEvents.notifyChanged()
            }.onFailure { error ->
                val fallback = if (isMms) "Could not send this MMS." else "Could not send this SMS."
                val failedIndex = conversations.indexOfFirst { conversation ->
                    conversation.messages.any { it.id == optimisticId }
                }
                if (failedIndex >= 0) {
                    val conversation = conversations[failedIndex]
                    conversations[failedIndex] = conversation.copy(
                        messages = conversation.messages.map { message ->
                            if (message.id == optimisticId) {
                                message.copy(
                                    status = DeliveryState.FAILED,
                                    statusReason = error.message ?: fallback,
                                )
                            } else {
                                message
                            }
                        },
                    )
                }
                actionNotice = error.message ?: fallback
            }
        }
        return true
    }

    /**
     * Retries a failed outgoing message. The failed provider row is removed before
     * queueing a fresh send so the thread does not show duplicates. Failed MMS are
     * rebuilt from the parts the system provider still stores.
     */
    fun retryMessage(messageId: String) {
        val id = activeConversationId ?: return
        val app = getApplication<Application>()
        val index = conversations.indexOfFirst { it.id == id }
        if (index < 0) return
        val current = conversations[index]
        val message = current.messages.lastOrNull { it.id == messageId } ?: return
        if (!message.isOutgoing) return
        if (message.status != DeliveryState.FAILED && message.status != DeliveryState.NOT_DELIVERED) return
        if (!smsReady) {
            actionNotice = "Set Tela as your default SMS app and allow SMS permissions first."
            return
        }
        val isMms = messageId.startsWith("mms-")
        conversations[index] = current.copy(
            messages = current.messages.map {
                if (it.id == messageId) {
                    it.copy(status = DeliveryState.SENDING, statusReason = null, deliveredAt = null)
                } else {
                    it
                }
            },
        )
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val subscriptionId = ContactSimStore.resolve(
                        context = app,
                        address = current.address,
                        threadSubscriptionId = current.subscriptionId,
                        defaultSubscriptionId = TelephonyPermissions.defaultSmsSubscriptionId(app),
                    )
                    if (isMms) {
                        val mmsId = messageId.removePrefix("mms-").toLongOrNull()
                            ?.takeIf { it > 0L }
                            ?: throw IllegalStateException("Could not resend this MMS.")
                        val content = TelephonyRepository.loadMmsForResend(app, mmsId)
                            ?: throw IllegalStateException("This MMS is no longer on the phone.")
                        runCatching { TelephonyRepository.deleteMmsMessages(app, listOf(mmsId)) }
                        TelephonyRepository.sendMms(
                            context = app,
                            address = current.address,
                            body = content.body,
                            attachments = content.attachments,
                            requestedSubscriptionId = subscriptionId,
                        )
                    } else {
                        messageId.removePrefix("sms-").toLongOrNull()
                            ?.takeIf { messageId.startsWith("sms-") && it > 0L }
                            ?.let { runCatching { TelephonyRepository.deleteMessage(app, it) } }
                        TelephonyRepository.sendSms(
                            context = app,
                            address = current.address,
                            body = message.body,
                            existingThreadId = current.threadId,
                            requestedSubscriptionId = subscriptionId,
                        )
                    }
                }
            }
            outcome.onSuccess {
                learnAsync(current.address, ShieldFeedback.ENGAGED, if (isMms) null else message.body)
                if (!isMms) TelephonyEvents.notifyChanged()
            }.onFailure { error ->
                val fallback = if (isMms) "Could not resend this MMS." else "Could not resend this SMS."
                val failedIndex = conversations.indexOfFirst { it.id == id }
                if (failedIndex >= 0) {
                    val conversation = conversations[failedIndex]
                    conversations[failedIndex] = conversation.copy(
                        messages = conversation.messages.map {
                            if (it.id == messageId) {
                                it.copy(
                                    status = DeliveryState.FAILED,
                                    statusReason = error.message ?: fallback,
                                )
                            } else {
                                it
                            }
                        },
                    )
                }
                actionNotice = error.message ?: fallback
            }
        }
    }

    private fun learnAsync(address: String, feedback: ShieldFeedback, body: String?) {
        if (address.isBlank()) return
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                ShieldLearning.recordFeedback(app, address, feedback, body)
                val stats = ShieldLearning.stats(app)
                withContext(Dispatchers.Main) { shieldStats = stats }
            }
        }
    }

    fun startConversation(name: String, address: String, draftBody: String? = null): String {
        val app = getApplication<Application>()
        val cleanAddress = address.trim()
        if (cleanAddress.isEmpty()) {
            actionNotice = "Enter a phone number or sender ID."
            return ""
        }
        val key = SenderOverrides.normalizeKey(cleanAddress)
        val existing = conversations.firstOrNull { SenderOverrides.normalizeKey(it.address) == key }
        if (existing != null) {
            selectedTab = TelaTab.MESSAGES
            if (!draftBody.isNullOrBlank()) pendingDraft = draftBody
            openConversation(existing.id)
            return existing.id
        }
        val safeName = name.trim().ifEmpty { cleanAddress }
        val subscriptionId = TelephonyPermissions.defaultSmsSubscriptionId(app)
        val id = "draft-${nextConversationId++}"
        val conversation = Conversation(
            id = id,
            name = safeName,
            address = cleanAddress,
            avatarColorIndex = Math.floorMod(key.hashCode(), 6),
            category = TelaCategory.PERSONAL,
            messages = emptyList(),
            unreadCount = 0,
            isPinned = false,
            simLabel = TelephonyRepository.defaultSimLabel(app),
            threadId = null,
            subscriptionId = subscriptionId,
        )
        conversations.add(0, conversation)
        selectedTab = TelaTab.MESSAGES
        if (!draftBody.isNullOrBlank()) pendingDraft = draftBody
        openConversation(id)
        return id
    }

    /** User override: trust a sender and permanently show their messages as Personal. */
    fun trustSender(id: String) {
        val app = getApplication<Application>()
        val index = conversations.indexOfFirst { it.id == id }
        if (index < 0) return
        val current = conversations[index]
        if (current.address.isNotBlank()) {
            SenderOverrides.trust(app, current.address)
            val latestBody = current.messages.lastOrNull { !it.isOutgoing }?.body
            runCatching {
                ShieldLearning.recordFeedback(app, current.address, ShieldFeedback.TRUSTED, latestBody)
                SenderReputationStore.recordTrust(app, current.address)
                shieldStats = ShieldLearning.stats(app)
            }
            trustedSenderCount = SenderOverrides.trustedCount(app)
            blockedSenderCount = SenderOverrides.blockedCount(app)
        }
        if (current.threadId == null) {
            val cleaned = current.messages.map { message ->
                if (!message.isOutgoing && message.category in setOf(TelaCategory.SPAM, TelaCategory.FRAUD)) {
                    message.copy(category = TelaCategory.PERSONAL, flagReason = null)
                } else {
                    message
                }
            }
            conversations[index] = current.copy(
                category = if (cleaned.any { it.category == TelaCategory.PERSONAL } || cleaned.isEmpty()) {
                    TelaCategory.PERSONAL
                } else {
                    dominantCategory(cleaned)
                },
                messages = cleaned,
                categoryReason = null,
            )
        } else {
            refreshInbox()
        }
    }

    /**
     * Blocks this sender locally in Tela and permanently deletes the thread's SMS
     * from the Telephony provider. New incoming SMS from the sender are discarded.
     */
    fun blockSender(id: String) {
        val app = getApplication<Application>()
        val index = conversations.indexOfFirst { it.id == id }
        if (index < 0) return
        val conversation = conversations[index]
        if (conversation.address.isNotBlank()) {
            SenderOverrides.block(app, conversation.address)
            val latestBody = conversation.messages.lastOrNull { !it.isOutgoing }?.body
            runCatching {
                ShieldLearning.recordFeedback(app, conversation.address, ShieldFeedback.BLOCKED, latestBody)
                SenderReputationStore.recordBlock(app, conversation.address)
                shieldStats = ShieldLearning.stats(app)
            }
            blockedSenderCount = SenderOverrides.blockedCount(app)
            trustedSenderCount = SenderOverrides.trustedCount(app)
        }
        val threadId = conversation.threadId
        conversations.removeAt(index)
        if (activeConversationId == id) activeConversationId = null
        if (threadId != null) {
            NotificationHelper.cancel(app, threadId)
            viewModelScope.launch {
                val error = withContext(Dispatchers.IO) {
                    runCatching { TelephonyRepository.deleteThread(app, threadId) }.exceptionOrNull()
                }
                if (error != null) {
                    actionNotice = "Could not delete this conversation: ${error.message ?: "system error"}"
                } else {
                    TelephonyEvents.notifyChanged()
                }
            }
        }
    }

    /**
     * Clean Slate: permanently deletes all SMS/MMS from Android's Telephony store,
     * optionally saving an AES-256-GCM encrypted backup first. If the backup fails,
     * nothing is deleted. Callback runs on the main thread.
     */
    fun cleanSlate(
        scope: CleanSlateScope,
        backupFirst: Boolean,
        backupPassphrase: String? = null,
        onResult: (CleanSlateResult) -> Unit,
    ) {
        val app = getApplication<Application>()
        if (!smsReady) {
            onResult(
                CleanSlateResult(
                    success = false,
                    backupSaved = false,
                    backupFileName = null,
                    conversationsDeleted = 0,
                    messagesDeleted = 0,
                    error = "Set Tela as your default SMS app and allow SMS permissions before deleting messages.",
                ),
            )
            return
        }
        val snapshot = conversations.toList()
        val conversationCount = snapshot.count { it.threadId != null }
        val messageCount = snapshot.filter { it.threadId != null }.sumOf { it.messages.size }

        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                var backupFile: File? = null
                if (backupFirst) {
                    val backup = runCatching { writeBackupSnapshot(snapshot, backupPassphrase) }
                    backupFile = backup.getOrNull()
                    if (backupFile == null) {
                        return@withContext CleanSlateResult(
                            success = false,
                            backupSaved = false,
                            backupFileName = null,
                            conversationsDeleted = 0,
                            messagesDeleted = 0,
                            error = "Could not save the backup, so nothing was deleted.",
                        )
                    }
                }
                val deletion = runCatching {
                    when (scope) {
                        CleanSlateScope.ALL_CONVERSATIONS, CleanSlateScope.RESET_APP -> {
                            val rows = TelephonyRepository.deleteAllMessages(app)
                            CategoryDeleteResult(
                                messagesDeleted = rows,
                                conversationsAffected = conversationCount,
                            )
                        }
                        CleanSlateScope.OTP_MESSAGES -> TelephonyRepository.deleteIncomingByCategory(
                            context = app,
                            categories = setOf(TelaCategory.OTP),
                            shieldEnabled = shieldEnabled,
                            sensitivity = shieldSensitivity,
                        )
                        CleanSlateScope.SPAM_AND_OFFERS -> TelephonyRepository.deleteIncomingByCategory(
                            context = app,
                            categories = setOf(TelaCategory.SPAM, TelaCategory.FRAUD, TelaCategory.PROMOTIONS),
                            shieldEnabled = shieldEnabled,
                            sensitivity = shieldSensitivity,
                        )
                    }
                }
                if (deletion.isFailure) {
                    return@withContext CleanSlateResult(
                        success = false,
                        backupSaved = backupFile != null,
                        backupFileName = backupFile?.name,
                        conversationsDeleted = 0,
                        messagesDeleted = 0,
                        error = deletion.exceptionOrNull()?.message ?: "Android did not allow deleting messages.",
                    )
                }
                val deleted = deletion.getOrThrow()
                CleanSlateResult(
                    success = true,
                    backupSaved = backupFile != null,
                    backupFileName = backupFile?.name,
                    conversationsDeleted = deleted.conversationsAffected,
                    messagesDeleted = deleted.messagesDeleted,
                )
            }
            if (outcome.backupSaved) lastBackupLabel = outcome.backupFileName
            if (outcome.success) {
                NotificationHelper.cancelAll(app)
                // Clean Slate deletes provider rows directly; any Trash entries would
                // point at rows that no longer exist, so clear the local layer too.
                trashEntries = emptyList()
                lastTrashBatchIds = emptyList()
                canUndoTrash = false
                runCatching { TrashStore.clear(app) }
                when (scope) {
                    CleanSlateScope.ALL_CONVERSATIONS -> {
                        conversations.clear()
                        activeConversationId = null
                        showTrashScreen = false
                        selectedTab = TelaTab.SETTINGS
                    }
                    CleanSlateScope.RESET_APP -> {
                        conversations.clear()
                        activeConversationId = null
                        showTrashScreen = false
                        resetSettingsToDefaults()
                        runCatching { SenderOverrides.clear(app) }
                        runCatching { SecureStore.clear(app) }
                        runCatching { prefs.edit().clear().apply() }
                        categoryTags = emptyMap()
                        blockedSenderCount = 0
                        trustedSenderCount = 0
                        mutedThreadIds = emptySet()
                        securedThreadIds = emptySet()
                        shieldStats = runCatching { ShieldLearning.stats(app) }
                            .getOrDefault(AdaptiveShieldProfile.EMPTY.stats())
                        hasOnboarded = false
                        selectedTab = TelaTab.MESSAGES
                    }
                    CleanSlateScope.OTP_MESSAGES, CleanSlateScope.SPAM_AND_OFFERS -> refreshInbox()
                }
                runCatching { TelaWidgetProvider.refreshAsync(app) }
            }
            onResult(outcome)
        }
    }

    private fun resetSettingsToDefaults() {
        themeMode = ThemeMode.SYSTEM
        shieldEnabled = true
        shieldSensitivity = ShieldSensitivity.BALANCED
        shieldDigestEnabled = false
        hideOtpOnLockScreen = true
        hideNotificationContent = true
        autoCheckUpdates = true
        autoDownloadUpdates = false
        updateWifiOnly = true
        updateChannel = UpdateChannel.defaultFor(BuildConfig.VERSION_NAME)
        updateWaitingForWifi = false
        updateSnoozedUntilMs = 0L
        updatePromptHiddenKey = null
        whatsNewVersion = null
        whatsNewNotes = null
        appLockEnabled = false
        isLocked = false
        unlockError = null
        autoLockMinutes = 0
        lockOnMinimize = false
        lockOnNotificationOpen = false
        clearClipboardOnExit = false
        clearMessageClipboard = false
        clipboardGuardEnabled = true
        clipboardGuardSeconds = 60
        lastKeyRotationMs = 0L
        categoryPreviewModes = emptyMap()
        threadPreviewModes = emptyMap()
        failedUnlockLog = FailedUnlockLog.Log(0, emptyList())
        ledgerLockEnabled = false
        ledgerUnlocked = false
        lastBackgroundAt = 0L
        autoDeleteOtpMinutes = 0
        quietHoursEnabled = false
        quietStartHour = 22
        quietEndHour = 7
        val app = getApplication<Application>()
        runCatching { ShieldDigestAutomation.cancelWeekly(app) }
        runCatching { LedgerSummaryAutomation.cancelMonthly(app) }
        runCatching { ScheduledBackup.cancel(app) }
        reminders.forEach { reminder ->
            runCatching { ReminderScheduler.cancel(app, reminder.id) }
            runCatching { NotificationHelper.cancelReminder(app, reminder.id) }
        }
        reminders = emptyList()
        pendingOtpToCopy = null
        scheduledBackupDays = 0
        ledgerSummaryEnabled = false
        starredMessageIds = emptySet()
        quickReplies = emptyList()
        updateJob?.cancel()
        updateState = UpdateState.Idle
        autoUpdateCheckStarted = false
    }

    /** Builds the sealed backup envelope (device key or passphrase) for the stored conversations. */
    private fun buildBackupEnvelope(snapshot: List<Conversation>, passphrase: String?): String =
        BackupSnapshot.buildEnvelope(getApplication(), snapshot, passphrase)

    private fun writeBackupSnapshot(snapshot: List<Conversation>, passphrase: String?): File =
        BackupSnapshot.writeSnapshot(getApplication(), snapshot, passphrase)

    /**
     * Exports the current conversations as an encrypted `.tela` file to a user-chosen
     * location (Storage Access Framework). With a passphrase the file is portable to
     * other devices; without one it is bound to this phone's Keystore key.
     */
    fun exportBackup(
        uri: android.net.Uri,
        passphrase: String?,
        onResult: (Boolean, String) -> Unit,
    ) {
        val app = getApplication<Application>()
        if (conversations.none { it.threadId != null }) {
            onResult(false, "There are no stored conversations to export yet.")
            return
        }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val envelope = buildBackupEnvelope(conversations.toList(), passphrase)
                    app.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(envelope.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Could not open the destination file.")
                }
            }
            outcome.onSuccess {
                val scope = if (passphrase.isNullOrEmpty()) " (this device only)" else " (passphrase protected)"
                onResult(true, "Encrypted backup exported$scope.")
            }.onFailure { error ->
                onResult(false, error.message ?: "Could not export the backup.")
            }
        }
    }

    /** Imports and restores messages from an encrypted `.tela` file the user selected. */
    fun importBackup(
        uri: android.net.Uri,
        passphrase: String?,
        onResult: (Boolean, String) -> Unit,
    ) {
        val app = getApplication<Application>()
        if (!smsReady) {
            onResult(false, "Set Tela as your default SMS app and allow SMS permissions before importing.")
            return
        }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = app.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes().toString(Charsets.UTF_8)
                    } ?: throw IllegalStateException("Could not open the selected file.")
                    val payload = if (BackupCodec.needsPassphrase(raw)) {
                        if (passphrase.isNullOrEmpty()) {
                            throw IllegalArgumentException("This backup is protected with a passphrase.")
                        }
                        try {
                            BackupCodec.openWithPassphrase(raw, passphrase.toCharArray())
                        } catch (error: Exception) {
                            throw IllegalArgumentException("Incorrect passphrase or the backup was tampered with.", error)
                        }
                    } else {
                        BackupCodec.openWithDeviceKey(app, raw)
                    }
                    val toRestore = BackupFormat.decode(payload)
                    if (toRestore.isEmpty()) {
                        throw IllegalStateException("The selected file has no messages to restore.")
                    }
                    TelephonyRepository.restoreConversations(app, toRestore)
                }
            }
            outcome.onSuccess { result ->
                if (result.messagesRestored > 0) {
                    TelephonyEvents.notifyChanged()
                    val skipped = if (result.duplicatesSkipped > 0) {
                        " (${result.duplicatesSkipped} duplicates skipped)"
                    } else {
                        ""
                    }
                    onResult(true, "Imported ${result.messagesRestored} messages$skipped.")
                    refreshInbox()
                } else {
                    onResult(true, "Every message is already in your inbox (${result.duplicatesSkipped} skipped).")
                }
            }.onFailure { error ->
                onResult(false, error.message ?: "Could not import the backup.")
            }
        }
    }

    /** True when the newest backup needs a passphrase rather than this device's key. */
    fun latestBackupNeedsPassphrase(): Boolean = runCatching {
        val file = BackupCodec.latestBackupFile(getApplication()) ?: return false
        BackupCodec.needsPassphrase(file.readText())
    }.getOrDefault(false)

    /** Restores messages from the newest encrypted Clean Slate backup. */
    fun restoreLatestBackup(
        passphrase: String? = null,
        onResult: (Boolean, String) -> Unit,
    ) {
        val app = getApplication<Application>()
        if (!smsReady) {
            onResult(false, "Set Tela as your default SMS app and allow SMS permissions before restoring.")
            return
        }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val file = BackupCodec.latestBackupFile(app)
                        ?: throw IllegalStateException("No encrypted backup was found in Tela's app storage.")
                    val raw = file.readText()
                    val payload = if (BackupCodec.needsPassphrase(raw)) {
                        if (passphrase.isNullOrEmpty()) {
                            throw IllegalArgumentException("This backup is protected with a passphrase.")
                        }
                        try {
                            BackupCodec.openWithPassphrase(raw, passphrase.toCharArray())
                        } catch (error: Exception) {
                            throw IllegalArgumentException("Incorrect passphrase or the backup was tampered with.", error)
                        }
                    } else {
                        BackupCodec.openWithDeviceKey(app, raw)
                    }
                    val conversations = BackupFormat.decode(payload)
                    if (conversations.isEmpty()) {
                        throw IllegalStateException("The backup has no messages to restore.")
                    }
                    TelephonyRepository.restoreConversations(app, conversations) to file.name
                }
            }
            outcome.onSuccess { (result, name) ->
                if (result.messagesRestored > 0) {
                    TelephonyEvents.notifyChanged()
                    val skipped = if (result.duplicatesSkipped > 0) {
                        " (${result.duplicatesSkipped} already present skipped)"
                    } else {
                        ""
                    }
                    onResult(true, "Restored ${result.messagesRestored} messages from $name$skipped.")
                } else {
                    onResult(
                        true,
                        "Every message in $name is already in your inbox (${result.duplicatesSkipped} skipped).",
                    )
                }
            }.onFailure { error ->
                onResult(false, error.message ?: "Could not restore the backup.")
            }
        }
    }

    private fun handleIntentRequest(request: TelaIntentRequest) {
        if (request.emergencyLock) {
            writePrefs { remove(TelaPrefs.KEY_EMERGENCY_LOCK_PENDING) }
            emergencyLock()
            return
        }
        val otp = request.copyOtp
        if (!otp.isNullOrBlank()) {
            if (isLockedOrDueToLock()) {
                pendingOtpToCopy = otp
            } else {
                copyOtpToClipboard(otp)
            }
            return
        }
        if (request.fromNotification && lockOnNotificationOpen && appLockEnabled && !isLocked) {
            lockNow()
        }
        selectedTab = TelaTab.MESSAGES
        if (request.newMessage) {
            composeRequest = ComposeRequest()
            return
        }
        if (request.openSearch) {
            openSearchRequest = true
            return
        }
        val threadId = request.threadId
        if (threadId != null) {
            val conversation = conversations.firstOrNull { it.threadId == threadId }
            if (conversation != null) {
                openConversation(conversation.id)
            } else {
                pendingOpenThreadId = threadId
                refreshInbox()
            }
            return
        }
        val address = request.address
        if (!address.isNullOrBlank()) {
            val key = SenderOverrides.normalizeKey(address)
            val existing = conversations.firstOrNull { SenderOverrides.normalizeKey(it.address) == key }
            if (existing != null) {
                if (!request.body.isNullOrBlank()) pendingDraft = request.body
                openConversation(existing.id)
            } else {
                startConversation(name = "", address = address, draftBody = request.body)
            }
            return
        }
        if (!request.body.isNullOrBlank()) {
            composeRequest = ComposeRequest(body = request.body)
        }
    }

    private fun consumePendingIntent() {
        if (!hasOnboarded) return
        val request = TelaIntentRouter.requests.value ?: return
        handleIntentRequest(request)
        TelaIntentRouter.clear(request)
    }

    fun storedConversationCount(): Int = conversations.count { it.threadId != null }

    fun storedMessageCount(): Int =
        conversations.filter { it.threadId != null }.sumOf { it.messages.size }

    fun totalMessages(): Int = conversations.sumOf { it.messages.size }

    fun flaggedConversations(): List<Conversation> =
        conversations.filter { it.category == TelaCategory.SPAM || it.category == TelaCategory.FRAUD }

    fun categoryCounts(): Map<TelaCategory, Int> =
        TelaCategory.entries.associateWith { category -> conversations.count { it.category == category } }

    // ---- Tela Ledger ----

    /** Parsed transactions with the user's corrections applied (excluded rows drop out). */
    fun ledgerTransactions(): List<LedgerTransaction> {
        val parsed = runCatching { TelaLedger.parse(conversations.toList()) }.getOrDefault(emptyList())
        val edits = runCatching { LedgerEditStore.all(getApplication()) }.getOrDefault(emptyList())
        return applyLedgerEdits(parsed, edits)
    }

    /** Every stored correction, for the Ledger corrections card. */
    fun ledgerEdits(): List<LedgerEdit> =
        runCatching { LedgerEditStore.all(getApplication()) }.getOrDefault(emptyList())

    /** Corrections paired with the parsed title, or null when the message is gone. */
    fun ledgerCorrections(): List<LedgerCorrection> {
        val edits = ledgerEdits()
        if (edits.isEmpty()) return emptyList()
        val parsed = runCatching { TelaLedger.parse(conversations.toList()) }.getOrDefault(emptyList())
        val titleByMessage = parsed.associateBy { it.messageId }.mapValues { it.value.title }
        return edits.map { edit ->
            LedgerCorrection(
                messageId = edit.messageId,
                title = titleByMessage[edit.messageId],
                excluded = edit.excluded,
                categoryOverride = edit.categoryOverride,
            )
        }
    }

    /** "Not a transaction" fix: the row leaves the ledger; the SMS is untouched. */
    fun setTransactionExcluded(messageId: String, excluded: Boolean) {
        val app = getApplication<Application>()
        runCatching { LedgerEditStore.setExcluded(app, messageId, excluded) }
        actionNotice = if (excluded) {
            "Marked as not a transaction. Undo it from the Ledger corrections card."
        } else {
            "Back in the ledger again."
        }
    }

    /** Category override for one message; only changes the Ledger view. */
    fun setTransactionCategory(messageId: String, category: LedgerCategory) {
        val app = getApplication<Application>()
        runCatching { LedgerEditStore.setCategory(app, messageId, category) }
        actionNotice = "Category set to ${category.label} for that message."
    }

    fun resetLedgerEdit(messageId: String) {
        val app = getApplication<Application>()
        runCatching { LedgerEditStore.reset(app, messageId) }
        actionNotice = "Correction undone."
    }

    /** Month-by-month spending trends from the corrected ledger. */
    fun ledgerTrends(): LedgerTrends = runCatching {
        LedgerTrendAnalyzer.analyze(ledgerTransactions())
    }.getOrDefault(LedgerTrends(months = emptyList(), spendChangeVsLastMonthPct = null, threeMonthAverageOut = null))

    fun ledgerSummary(): LedgerSummary =
        runCatching { TelaLedger.summarize(ledgerTransactions()) }
            .getOrDefault(LedgerSummary("", 0.0, 0.0, emptyMap(), 0))

    fun ledgerBudgets(): List<LedgerBudget> =
        runCatching { LedgerBudgetStore.all(getApplication()) }.getOrDefault(emptyList())

    fun ledgerBudgetProgress(): List<BudgetProgress> =
        runCatching { LedgerBudgetStore.progress(ledgerBudgets(), ledgerTransactions()) }
            .getOrDefault(emptyList())

    fun setLedgerBudget(category: LedgerCategory, monthlyLimit: Double) {
        val app = getApplication<Application>()
        runCatching { LedgerBudgetStore.set(app, category, monthlyLimit) }
        actionNotice = if (monthlyLimit > 0) {
            "Budget set for ${category.label}: ₹%,.0f / month".format(monthlyLimit)
        } else {
            "Budget removed for ${category.label}."
        }
    }

    fun removeLedgerBudget(category: LedgerCategory) {
        val app = getApplication<Application>()
        runCatching { LedgerBudgetStore.remove(app, category) }
        actionNotice = "Budget removed for ${category.label}."
    }

    fun recurringCharges(): List<RecurringCharge> =
        runCatching { RecurringDetector.detect(ledgerTransactions()) }.getOrDefault(emptyList())

    fun unusualSpends(): List<UnusualSpend> =
        runCatching { UnusualSpendDetector.detect(ledgerTransactions()) }.getOrDefault(emptyList())

    /** Returns CSV text for the user's ledger; the UI writes it via the file picker. */
    fun ledgerCsv(): String =
        runCatching { LedgerCsvExporter.toCsv(ledgerTransactions()) }.getOrDefault("")

    // ---- Shield 3.0 ----

    fun massScamCampaigns(): List<MassScamDetector.Campaign> =
        runCatching { MassScamDetector.detect(conversations.toList()) }.getOrDefault(emptyList())

    fun duplicateSenders(): List<DuplicateSenderDetector.Duplicate> =
        runCatching { DuplicateSenderDetector.detect(conversations.toList()) }.getOrDefault(emptyList())

    fun scamEducationCards(body: String): List<ScamEducation.Card> =
        runCatching { ScamEducation.cardsFor(body) }.getOrDefault(emptyList())

    fun senderReputation(address: String): SenderReputation? =
        runCatching { SenderReputationStore.get(getApplication(), address) }.getOrNull()

    // ---- Privacy & security 3.0 ----

    fun refreshPrivacyLocks() {
        val app = getApplication<Application>()
        lockedCategories = runCatching { PerCategoryLockStore.lockedCategories(app) }.getOrDefault(emptySet())
        hiddenThreadIds = runCatching { HiddenThreadStore.hiddenThreadIds(app) }.getOrDefault(emptySet())
        threadPreviewModes = runCatching { PreviewMaskStore.threadModes(app) }.getOrDefault(emptyMap())
        categoryPreviewModes = runCatching { PreviewMaskStore.categoryModes(app) }.getOrDefault(emptyMap())
        failedUnlockLog = runCatching { FailedUnlockLog.read(app) }
            .getOrDefault(FailedUnlockLog.Log(0, emptyList()))
        ledgerLockEnabled = runCatching { LedgerLockStore.isEnabled(app) }.getOrDefault(false)
    }

    fun threadPreviewMode(threadId: Long?): PreviewMode =
        threadId?.let { threadPreviewModes[it] } ?: PreviewMode.DEFAULT

    fun setThreadPreviewMode(threadId: Long?, mode: PreviewMode) {
        if (threadId == null || threadId <= 0L) return
        val app = getApplication<Application>()
        runCatching { PreviewMaskStore.setThreadMode(app, threadId, mode) }
        threadPreviewModes = runCatching { PreviewMaskStore.threadModes(app) }.getOrDefault(threadPreviewModes)
        actionNotice = when (mode) {
            PreviewMode.DEFAULT -> "Notification preview follows your default settings."
            PreviewMode.SENDER_ONLY -> "Notifications for this conversation show the sender only."
            PreviewMode.HIDDEN -> "Notifications for this conversation hide the sender and text."
        }
    }

    fun categoryPreviewMode(category: TelaCategory): PreviewMode =
        categoryPreviewModes[category] ?: PreviewMode.DEFAULT

    fun setCategoryPreviewMode(category: TelaCategory, mode: PreviewMode) {
        val app = getApplication<Application>()
        runCatching { PreviewMaskStore.setCategoryMode(app, category, mode) }
        categoryPreviewModes = runCatching { PreviewMaskStore.categoryModes(app) }.getOrDefault(categoryPreviewModes)
        actionNotice = when (mode) {
            PreviewMode.DEFAULT -> "${category.label} previews follow your default settings."
            PreviewMode.SENDER_ONLY -> "${category.label} notifications show the sender only."
            PreviewMode.HIDDEN -> "${category.label} notifications hide the sender and text."
        }
    }

    fun clearFailedUnlockLog() {
        val app = getApplication<Application>()
        runCatching { FailedUnlockLog.clear(app) }
        failedUnlockLog = FailedUnlockLog.Log(0, emptyList())
        actionNotice = "Failed unlock log cleared."
    }

    private fun recordFailedUnlock(method: String) {
        val app = getApplication<Application>()
        runCatching { FailedUnlockLog.record(app, method) }
        failedUnlockLog = runCatching { FailedUnlockLog.read(app) }.getOrDefault(failedUnlockLog)
    }

    /** Records a biometric mismatch reported by the lock screen or a sensitive-action prompt. */
    fun reportBiometricFailure() {
        recordFailedUnlock("biometric")
    }

    fun setCategoryLocked(category: TelaCategory, locked: Boolean) {
        val app = getApplication<Application>()
        runCatching { PerCategoryLockStore.setLocked(app, category, locked) }
        refreshPrivacyLocks()
        actionNotice = if (locked) "${category.label} now requires unlock." else "${category.label} unlocked."
    }

    fun toggleHiddenThread(threadId: Long) {
        val app = getApplication<Application>()
        val nowHidden = runCatching { HiddenThreadStore.toggle(app, threadId) }.getOrDefault(false)
        refreshPrivacyLocks()
        actionNotice = if (nowHidden) "Conversation hidden. Use Show hidden to reveal it." else "Conversation revealed."
    }

    fun isThreadHidden(threadId: Long?): Boolean = threadId != null && threadId in hiddenThreadIds

    /** Session-only reveal switch for hidden conversations; resets on next app start. */
    fun updateShowHiddenThreads(show: Boolean) {
        showHiddenThreads = show
    }

    /** True when the app lock is on and the category requires an extra unlock this session. */
    fun isCategoryLocked(category: TelaCategory): Boolean =
        appLockEnabled && category in lockedCategories && category !in categoryUnlocked

    /** Verifies the app-lock PIN before revealing a locked category. */
    fun unlockCategory(category: TelaCategory, pin: String): Boolean {
        val ok = runCatching { AppLockStore.verifyPin(getApplication(), pin) }.getOrDefault(false)
        if (ok) {
            categoryUnlocked = categoryUnlocked + category
        } else {
            recordFailedUnlock("category")
        }
        return ok
    }

    // ---- Ledger privacy lock ----

    /** True when the Ledger lock is on and the Ledger still needs this session's unlock. */
    fun isLedgerLocked(): Boolean =
        appLockEnabled && ledgerLockEnabled && !ledgerUnlocked

    fun updateLedgerLock(enabled: Boolean) {
        val app = getApplication<Application>()
        runCatching { LedgerLockStore.setEnabled(app, enabled) }
        ledgerLockEnabled = enabled
        if (!enabled) ledgerUnlocked = false
        actionNotice = if (enabled) {
            "Ledger locked. Opening it will ask for your app-lock PIN."
        } else {
            "Ledger lock turned off."
        }
    }

    /** Verifies the app-lock PIN (or a biometric/device credential) to open the Ledger. */
    fun unlockLedger(pin: String): Boolean {
        val ok = runCatching { AppLockStore.verifyPin(getApplication(), pin) }.getOrDefault(false)
        if (ok) {
            ledgerUnlocked = true
        } else {
            recordFailedUnlock("ledger")
        }
        return ok
    }

    /** Called after a successful biometric or device-credential unlock of the Ledger. */
    fun unlockLedgerWithCredential() {
        ledgerUnlocked = true
    }

    // ---- Clipboard vault ----

    fun clipboardVaultEnabled(): Boolean =
        runCatching { ClipboardVault.isEnabled(getApplication()) }.getOrDefault(true)

    fun setClipboardVaultEnabled(enabled: Boolean) {
        runCatching { ClipboardVault.setEnabled(getApplication(), enabled) }
    }

    fun clipboardVaultEntries(): List<ClipboardVault.Entry> =
        runCatching {
            val app = getApplication<Application>()
            ClipboardVault.pruneExpired(app)
            ClipboardVault.all(app)
        }.getOrDefault(emptyList())

    fun removeClipboardVaultEntry(id: String) {
        runCatching { ClipboardVault.remove(getApplication(), id) }
    }

    fun clearClipboardVault() {
        runCatching { ClipboardVault.clear(getApplication()) }
        actionNotice = "Clipboard vault cleared."
    }

    /** Called after the user copies an OTP: vaults it locally, then arms the wipe guard. */
    fun onOtpCopied(code: String) {
        val app = getApplication<Application>()
        runCatching { ClipboardVault.pruneExpired(app); ClipboardVault.capture(app, "OTP", code) }
        protectClipboardOtp()
    }

    /** Writes a code copied from a message or notification quick action in the foreground. */
    private fun copyOtpToClipboard(code: String) {
        val clean = code.filter(Char::isDigit)
        if (clean.isBlank()) return
        runCatching {
            val clipboard = getApplication<Application>()
                .getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("OTP", clean))
        }
        onOtpCopied(clean)
        actionNotice = "OTP copied to clipboard."
    }

    /**
     * True when Tela is locked now or the auto-lock timeout has elapsed while
     * backgrounded but [maybeLockOnResume] has not run yet. Used so a notification
     * quick action cannot bypass an upcoming lock.
     */
    private fun isLockedOrDueToLock(): Boolean {
        if (!appLockEnabled) return false
        if (isLocked) return true
        val backgroundAt = lastBackgroundAt
        if (backgroundAt <= 0L) return false
        val elapsed = SystemClock.elapsedRealtime() - backgroundAt
        val timeoutMs = autoLockMinutes * 60_000L
        return timeoutMs == 0L || elapsed >= timeoutMs
    }

    /** A notification quick action that waited behind the app lock copies right after unlock. */
    private fun flushPendingOtpCopy() {
        val code = pendingOtpToCopy ?: return
        pendingOtpToCopy = null
        if (!isLocked) copyOtpToClipboard(code)
    }

    // ---- Messaging 3.0 ----

    fun refreshSmsSignature() {
        val app = getApplication<Application>()
        smsSignatureEnabled = runCatching { SmsSignature.isEnabled(app) }.getOrDefault(false)
        smsSignature = runCatching { SmsSignature.get(app) }.getOrDefault("")
    }

    fun updateSmsSignature(enabled: Boolean, signature: String) {
        val app = getApplication<Application>()
        runCatching {
            SmsSignature.setEnabled(app, enabled)
            SmsSignature.set(app, signature)
        }
        refreshSmsSignature()
        actionNotice = if (enabled && signature.isNotBlank()) "Signature saved." else "Signature settings updated."
    }

    // ---- Flow 3.0 ----

    fun refreshCategoryDnd() {
        mutedCategories = runCatching {
            CategoryDndStore.mutedCategories(getApplication())
        }.getOrDefault(emptySet())
    }

    fun setCategoryMuted(category: TelaCategory, muted: Boolean) {
        runCatching { CategoryDndStore.setMuted(getApplication(), category, muted) }
        refreshCategoryDnd()
        actionNotice = if (muted) "${category.label} notifications silenced." else "${category.label} notifications on."
    }

    fun rulePacks(): List<RulePacks.Pack> = RulePacks.packs

    fun importRulePack(packId: String): Int {
        val pack = RulePacks.packById(packId) ?: return 0
        val app = getApplication<Application>()
        var added = 0
        pack.rules.forEach { packRule ->
            runCatching {
                RuleStore.upsert(app, RulePacks.toAutomationRule(packRule))
                added++
            }
        }
        refreshAutomationLists()
        actionNotice = "Added $added rule${if (added == 1) "" else "s"} from \"$packId\". They are off until you enable them."
        return added
    }

    // ---- Message reminders ----

    private fun refreshReminders() {
        reminders = runCatching { MessageReminderStore.all(getApplication()) }
            .getOrDefault(reminders)
            .sortedBy { it.remindAtEpochMs }
    }

    fun remindersForThread(threadId: Long?): List<MessageReminder> {
        if (threadId == null || threadId <= 0L) return emptyList()
        return reminders
            .filter { it.threadId == threadId }
            .sortedWith(compareBy<MessageReminder> { it.isNotified }.thenBy { it.remindAtEpochMs })
    }

    /**
     * Creates a local reminder tied to a saved conversation. Notifications are
     * inexact (no exact-alarm permission) and catch up next time Tela opens if
     * Doze or a reboot delays the alarm.
     */
    fun addReminder(threadId: Long, label: String, remindAtEpochMs: Long): Boolean {
        val app = getApplication<Application>()
        if (threadId <= 0L) {
            actionNotice = "Send or receive a message before setting a reminder."
            return false
        }
        if (remindAtEpochMs <= System.currentTimeMillis()) {
            actionNotice = "Pick a future time for the reminder."
            return false
        }
        val existing = runCatching { MessageReminderStore.all(app) }.getOrDefault(reminders)
        if (existing.size >= MessageReminderStore.MAX_REMINDERS) {
            actionNotice = "Reminder limit reached (${MessageReminderStore.MAX_REMINDERS}). Remove one first."
            return false
        }
        val reminder = MessageReminder(
            id = UUID.randomUUID().toString(),
            threadId = threadId,
            label = label.trim().ifBlank { "Message reminder" }.take(120),
            remindAtEpochMs = remindAtEpochMs,
        )
        val saved = runCatching {
            MessageReminderStore.add(app, reminder)
            ReminderScheduler.schedule(app, reminder)
        }.isSuccess
        if (!saved) {
            actionNotice = "Could not save the reminder."
            return false
        }
        refreshReminders()
        actionNotice = "Reminder set for ${ReminderScheduler.formatTime(remindAtEpochMs)}."
        runCatching { TelaWidgetProvider.refreshAsync(app) }
        return true
    }

    /** Removes a reminder, cancels its alarm and clears any posted notification. */
    fun deleteReminder(id: String) {
        if (id.isBlank()) return
        val app = getApplication<Application>()
        runCatching { ReminderScheduler.complete(app, id) }
        refreshReminders()
        actionNotice = "Reminder removed."
        runCatching { TelaWidgetProvider.refreshAsync(app) }
    }

    // ---- Fraud reporting ----

    fun fraudReport(conversationId: String): FraudReportBuilder.Report? {
        val conversation = conversations.firstOrNull { it.id == conversationId } ?: return null
        val latest = conversation.messages.lastOrNull { !it.isOutgoing }
            ?: conversation.messages.lastOrNull()
            ?: return null
        return FraudReportBuilder.build(
            sender = conversation.address,
            body = latest.body,
            category = conversation.category,
            shieldReasons = listOfNotNull(conversation.categoryReason)
                .flatMap { it.split('•').map(String::trim) }
                .filter { it.isNotEmpty() },
            receivedAt = latest.timestamp,
        )
    }

    // ---- Starred messages (Saved) ----

    /** Ids of messages starred from the conversation selection mode. */
    var starredMessageIds by mutableStateOf(
        runCatching { StarredMessages.starredIds(application) }.getOrDefault(emptySet()),
    )
        private set

    fun isStarred(messageId: String): Boolean = messageId.isNotBlank() && messageId in starredMessageIds

    /** Toggles a message's star; returns the new starred state. */
    fun toggleStar(messageId: String): Boolean {
        val app = getApplication<Application>()
        val nowStarred = runCatching { StarredMessages.toggle(app, messageId) }.getOrDefault(false)
        starredMessageIds = runCatching { StarredMessages.starredIds(app) }.getOrDefault(starredMessageIds)
        actionNotice = if (nowStarred) {
            "Message saved. Find it under Saved in the inbox."
        } else {
            "Removed from Saved."
        }
        runCatching { TelaWidgetProvider.refreshAsync(app) }
        return nowStarred
    }

    fun starredInConversation(conversation: Conversation): Int =
        conversation.messages.count { it.id in starredMessageIds }

    /** Stars or unstars several messages at once; returns how many changed. */
    fun setMessagesStarred(ids: Collection<String>, starred: Boolean): Int {
        val app = getApplication<Application>()
        val current = runCatching { StarredMessages.starredIds(app) }.getOrDefault(starredMessageIds)
        var changed = 0
        ids.distinct().filter { it.isNotBlank() }.forEach { id ->
            if ((id in current) != starred) {
                runCatching { StarredMessages.setStarred(app, id, starred) }.onSuccess { changed++ }
            }
        }
        starredMessageIds = runCatching { StarredMessages.starredIds(app) }.getOrDefault(starredMessageIds)
        if (changed > 0) {
            actionNotice = if (starred) {
                "$changed message${if (changed == 1) "" else "s"} saved. Find them under Saved in the inbox."
            } else {
                "$changed message${if (changed == 1) "" else "s"} removed from Saved."
            }
            runCatching { TelaWidgetProvider.refreshAsync(app) }
        }
        return changed
    }

    fun conversationHasSaved(conversation: Conversation): Boolean =
        starredInConversation(conversation) > 0

    // ---- Custom quick replies ----

    var quickReplies by mutableStateOf(
        runCatching { QuickReplyStore.all(application) }.getOrDefault(emptyList()),
    )
        private set

    fun addQuickReply(text: String): Boolean {
        val app = getApplication<Application>()
        val updated = runCatching { QuickReplyStore.add(app, text) }.getOrNull()
        if (updated == null) {
            actionNotice = "Could not save the quick reply."
            return false
        }
        quickReplies = updated
        actionNotice = "Quick reply saved."
        return true
    }

    fun removeQuickReply(id: String) {
        val app = getApplication<Application>()
        runCatching { QuickReplyStore.remove(app, id) }
        quickReplies = runCatching { QuickReplyStore.all(app) }.getOrDefault(quickReplies)
    }

    // ---- Forward and multi-select delete ----

    /** Puts a received message into the New message composer as a forward. SMS only. */
    fun forwardMessage(body: String) {
        if (body.isBlank()) return
        activeConversationId = null
        selectedTab = TelaTab.MESSAGES
        composeRequest = ComposeRequest(body = body)
    }

    /**
     * Safe delete: moves selected SMS and MMS to Tela's local Trash instead of
     * deleting them from Android's provider immediately. The rows stay in the
     * provider until Trash is emptied or an item is deleted forever, so Undo and
     * Restore are lossless (including MMS attachments). Returns messages trashed.
     */
    fun deleteMessages(ids: List<String>): Int = trashMessages(ids)

    fun trashMessages(ids: List<String>): Int {
        if (ids.isEmpty()) return 0
        if (!smsReady) {
            actionNotice = "Set Tela as your default SMS app and allow SMS permissions first."
            return 0
        }
        val app = getApplication<Application>()
        val wanted = ids.toSet()
        val alreadyTrashed = trashEntries.mapTo(HashSet()) { it.messageId }
        val now = System.currentTimeMillis()
        val added = mutableListOf<TrashEntry>()
        conversations.forEach { conversation ->
            conversation.messages.forEach { message ->
                if (message.id in wanted && message.id !in alreadyTrashed &&
                    added.none { it.messageId == message.id }
                ) {
                    added += TrashEntry(
                        messageId = message.id,
                        conversationId = conversation.id,
                        threadId = message.threadId ?: conversation.threadId,
                        address = conversation.address,
                        contactName = conversation.name,
                        body = message.body,
                        timeLabel = message.timeLabel,
                        timestamp = message.timestamp,
                        isOutgoing = message.isOutgoing,
                        isMms = message.isMms,
                        category = message.category,
                        attachmentCount = message.attachments.size,
                        trashedAtMs = now,
                    )
                }
            }
        }
        if (added.isEmpty()) {
            actionNotice = "Nothing to move to Trash."
            return 0
        }
        trashEntries = runCatching { TrashStore.add(app, added) }.getOrDefault(trashEntries + added)
        lastTrashBatchIds = added.map { it.messageId }
        canUndoTrash = true
        hideMessagesFromState(added.mapTo(HashSet()) { it.messageId })
        actionNotice = "${added.size} message${if (added.size == 1) "" else "s"} moved to Trash. " +
            "Tap Undo to restore, or empty Trash from Settings."
        runCatching { TelaWidgetProvider.refreshAsync(app) }
        return added.size
    }

    private fun hideMessagesFromState(ids: Set<String>) {
        for (index in conversations.indices.reversed()) {
            val conversation = conversations[index]
            val remaining = conversation.messages.filter { it.id !in ids }
            if (remaining.size == conversation.messages.size) continue
            if (remaining.isEmpty() && conversation.threadId != null) {
                conversations.removeAt(index)
            } else {
                conversations[index] = conversation.copy(
                    messages = remaining,
                    unreadCount = remaining.count { !it.isOutgoing && it.isUnread },
                )
            }
        }
    }

    /** Restores the last trashed batch from the snackbar Undo action. */
    fun undoLastTrash(): Boolean {
        if (lastTrashBatchIds.isEmpty()) return false
        val ids = lastTrashBatchIds
        val app = getApplication<Application>()
        trashEntries = runCatching { TrashStore.remove(app, ids) }.getOrDefault(trashEntries)
        lastTrashBatchIds = emptyList()
        canUndoTrash = false
        refreshInbox()
        actionNotice = "${ids.size} message${if (ids.size == 1) "" else "s"} restored from Trash."
        return true
    }

    fun openTrash() {
        showTrashScreen = true
    }

    fun closeTrash() {
        showTrashScreen = false
    }

    /** Restores one or more Trash entries by taking them out of Tela's hidden list. */
    fun restoreTrashMessages(ids: Collection<String>): Int {
        val wanted = ids.filter { it.isNotBlank() }.distinct()
        if (wanted.isEmpty()) return 0
        val app = getApplication<Application>()
        trashEntries = runCatching { TrashStore.remove(app, wanted) }.getOrDefault(trashEntries)
        lastTrashBatchIds = lastTrashBatchIds - wanted.toSet()
        if (lastTrashBatchIds.isEmpty()) canUndoTrash = false
        refreshInbox()
        actionNotice = "${wanted.size} message${if (wanted.size == 1) "" else "s"} restored. " +
            "If a row was already removed from Android's SMS store, Tela cannot bring it back."
        return wanted.size
    }

    fun restoreAllTrash(): Int = restoreTrashMessages(trashEntries.map { it.messageId })

    /**
     * Permanent delete from Trash: removes the provider row, MMS parts/addresses,
     * delivery records and any saved star. This cannot be undone.
     */
    fun permanentlyDeleteTrash(ids: Collection<String>): Int {
        val wanted = ids.filter { it.isNotBlank() }.distinct()
        if (wanted.isEmpty()) return 0
        if (!smsReady) {
            actionNotice = "Set Tela as your default SMS app and allow SMS permissions first."
            return 0
        }
        val app = getApplication<Application>()
        val selected = MmsMapping.parseSelectedMessageIds(wanted)
        val deletedSms = runCatching { TelephonyRepository.deleteMessages(app, selected.smsRowIds) }.getOrDefault(0)
        val deletedMms = runCatching { TelephonyRepository.deleteMmsMessages(app, selected.mmsRowIds) }.getOrDefault(0)
        runCatching { StarredMessages.removeIds(app, wanted) }
        starredMessageIds = starredMessageIds - wanted.toSet()
        trashEntries = runCatching { TrashStore.remove(app, wanted) }.getOrDefault(trashEntries)
        val remainingLast = lastTrashBatchIds - wanted.toSet()
        lastTrashBatchIds = remainingLast
        if (remainingLast.isEmpty()) canUndoTrash = false
        refreshInbox()
        actionNotice = "${wanted.size} message${if (wanted.size == 1) "" else "s"} permanently deleted."
        runCatching { TelaWidgetProvider.refreshAsync(app) }
        return deletedSms + deletedMms
    }

    fun emptyTrash(): Int = permanentlyDeleteTrash(trashEntries.map { it.messageId })

    // ---- Inbox-level multi-select bulk actions ----

    /** Archives or unarchives every selected conversation that has a provider thread. */
    fun archiveConversations(ids: Collection<String>, archived: Boolean = true): Int {
        val app = getApplication<Application>()
        var changed = 0
        ids.forEach { id ->
            val threadId = conversations.firstOrNull { it.id == id }?.threadId ?: return@forEach
            ThreadPrefs.setArchived(app, threadId, archived)
            changed++
        }
        archivedThreadIds = ThreadPrefs.archivedThreadIds(app)
        if (changed > 0) {
            actionNotice = if (archived) {
                "Archived $changed conversation${if (changed == 1) "" else "s"}."
            } else {
                "Moved $changed conversation${if (changed == 1) "" else "s"} back to the inbox."
            }
        }
        return changed
    }

    fun markConversationsRead(ids: Collection<String>): Int {
        var changed = 0
        ids.forEach { id ->
            val conversation = conversations.firstOrNull { it.id == id } ?: return@forEach
            if (conversation.unreadCount > 0 || conversation.messages.any { it.isUnread }) {
                markReadInternal(id, updateProvider = true)
                changed++
            }
        }
        if (changed > 0) actionNotice = "Marked $changed conversation${if (changed == 1) "" else "s"} read."
        return changed
    }

    /** Saves (stars) the latest message of each selected conversation. */
    fun saveConversations(ids: Collection<String>, saved: Boolean = true): Int {
        val app = getApplication<Application>()
        var changed = 0
        ids.forEach { id ->
            val messageId = conversations.firstOrNull { it.id == id }
                ?.messages?.lastOrNull { it.id.isNotBlank() }?.id ?: return@forEach
            val already = messageId in starredMessageIds
            if (already != saved) {
                runCatching { StarredMessages.setStarred(app, messageId, saved) }.onSuccess { changed++ }
            }
        }
        starredMessageIds = runCatching { StarredMessages.starredIds(app) }.getOrDefault(starredMessageIds)
        if (changed > 0) {
            actionNotice = if (saved) {
                "$changed conversation${if (changed == 1) "" else "s"} had their latest message saved."
            } else {
                "Removed $changed saved message${if (changed == 1) "" else "s"}."
            }
            runCatching { TelaWidgetProvider.refreshAsync(app) }
        }
        return changed
    }

    /** Tags every selected conversation's sender, or clears the tag with null. */
    fun tagConversations(ids: Collection<String>, category: TelaCategory?): Int {
        val addresses = ids.mapNotNull { id -> conversations.firstOrNull { it.id == id }?.address }
            .distinct()
        if (addresses.isEmpty()) return 0
        val app = getApplication<Application>()
        categoryTags = runCatching { CategoryTagStore.setTags(app, addresses, category) }
            .getOrDefault(categoryTags)
        if (category != null) {
            for (index in conversations.indices) {
                val conversation = conversations[index]
                if (conversation.id in ids) {
                    conversations[index] = CategoryTagStore.applyTag(conversation, categoryTags)
                }
            }
        } else {
            refreshInbox()
        }
        actionNotice = if (category != null) {
            "Tagged ${addresses.size} sender${if (addresses.size == 1) "" else "s"} as ${category.label}."
        } else {
            "Removed category tags; Shield classification applies again."
        }
        return addresses.size
    }

    /** Moves every message in the selected conversations to Trash. */
    fun trashConversations(ids: Collection<String>): Int {
        val wanted = ids.toSet()
        val messageIds = conversations
            .filter { it.id in wanted }
            .flatMap { conversation -> conversation.messages.map { it.id } }
        return trashMessages(messageIds)
    }

    /** Duplicate copies in the currently loaded inbox, newest first. */
    fun duplicateGroups(): List<app.tela.sms.data.DuplicateGroup> =
        DuplicateMessages.find(conversations.toList(), SenderOverrides::normalizeKey)

    /** Moves every extra duplicate copy to Trash, keeping the first copy of each. */
    fun removeDuplicates(): Int {
        val extra = DuplicateMessages.extraIds(duplicateGroups())
        if (extra.isEmpty()) {
            actionNotice = "No duplicate messages found."
            return 0
        }
        return trashMessages(extra)
    }

    // ---- Thread export and fraud evidence (user-initiated SAF) ----

    private fun shieldReasonsFor(conversation: Conversation): List<String> =
        listOfNotNull(conversation.categoryReason)
            .flatMap { it.split('•').map(String::trim) }
            .filter { it.isNotEmpty() }

    fun exportThreadFileName(conversationId: String, json: Boolean): String {
        val conversation = conversations.firstOrNull { it.id == conversationId }
            ?: return if (json) "tela-thread.json" else "tela-thread.txt"
        return ThreadExport.suggestedFileName(conversation, if (json) "json" else "txt")
    }

    /** Writes one conversation to a user-chosen file as plain text or JSON. */
    fun exportThread(
        uri: android.net.Uri,
        conversationId: String,
        json: Boolean,
        redactOtp: Boolean,
        onResult: (Boolean, String) -> Unit,
    ) {
        val app = getApplication<Application>()
        val conversation = conversations.firstOrNull { it.id == conversationId }
        if (conversation == null) {
            onResult(false, "Could not find that conversation.")
            return
        }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val content = if (json) {
                        ThreadExport.formatJson(conversation, redactOtp)
                    } else {
                        ThreadExport.formatText(conversation, redactOtp)
                    }
                    app.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(content.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Could not open the destination file.")
                }
            }
            outcome.onSuccess { onResult(true, "Conversation exported.") }
                .onFailure { onResult(false, it.message ?: "Could not export the conversation.") }
        }
    }

    fun fraudEvidenceFileName(conversationId: String): String {
        val conversation = conversations.firstOrNull { it.id == conversationId }
            ?: return "tela-evidence.txt"
        return FraudEvidence.suggestedFileName(conversation)
    }

    /** Redacted evidence text for the share sheet (trusted contacts, 1930, portals). */
    fun fraudEvidenceText(conversationId: String): String? {
        val conversation = conversations.firstOrNull { it.id == conversationId } ?: return null
        return runCatching {
            FraudEvidence.build(conversation, shieldReasonsFor(conversation))
        }.getOrNull()
    }

    /** Writes the redacted evidence summary to a user-chosen file. */
    fun exportFraudEvidence(
        uri: android.net.Uri,
        conversationId: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        val app = getApplication<Application>()
        val conversation = conversations.firstOrNull { it.id == conversationId }
        if (conversation == null) {
            onResult(false, "Could not find that conversation.")
            return
        }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val content = FraudEvidence.build(conversation, shieldReasonsFor(conversation))
                    app.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(content.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Could not open the destination file.")
                }
            }
            outcome.onSuccess { onResult(true, "Evidence summary exported. Review it before sharing.") }
                .onFailure { onResult(false, it.message ?: "Could not export the evidence.") }
        }
    }

    // ---- Ledger: bills, refunds and failed payments ----

    fun detectedBills(): List<DetectedBill> =
        runCatching { BillDetector.detect(ledgerTransactions()) }.getOrDefault(emptyList())

    /**
     * Sets a reminder for a detected bill, usually at the parsed due date. A bill
     * without a stored thread id still works: the notification opens Tela itself.
     */
    fun remindBill(bill: DetectedBill, remindAtEpochMs: Long): Boolean {
        val app = getApplication<Application>()
        if (remindAtEpochMs <= System.currentTimeMillis()) {
            actionNotice = "Pick a future time for the reminder."
            return false
        }
        val existing = runCatching { MessageReminderStore.all(app) }.getOrDefault(reminders)
        if (existing.size >= MessageReminderStore.MAX_REMINDERS) {
            actionNotice = "Reminder limit reached (${MessageReminderStore.MAX_REMINDERS}). Remove one first."
            return false
        }
        val amountLabel = runCatching {
            String.format(Locale.getDefault(), "%.2f", bill.amount).trimEnd('0').trimEnd('.')
        }.getOrDefault("")
        val reminder = MessageReminder(
            id = UUID.randomUUID().toString(),
            threadId = bill.threadId ?: 0L,
            label = buildString {
                append("Bill: ").append(bill.merchant)
                if (amountLabel.isNotEmpty()) append(" (Rs.$amountLabel)")
            }.take(120),
            remindAtEpochMs = remindAtEpochMs,
        )
        val saved = runCatching {
            MessageReminderStore.add(app, reminder)
            ReminderScheduler.schedule(app, reminder)
        }.isSuccess
        if (!saved) {
            actionNotice = "Could not save the reminder."
            return false
        }
        refreshReminders()
        actionNotice = "Bill reminder set for ${ReminderScheduler.formatTime(remindAtEpochMs)}."
        runCatching { TelaWidgetProvider.refreshAsync(app) }
        return true
    }

    fun refundMatches(): List<RefundMatch> =
        runCatching { RefundMatcher.matchRefunds(ledgerTransactions()) }.getOrDefault(emptyList())

    fun failedPayments(): List<FailedPayment> =
        runCatching { RefundMatcher.detectFailedPayments(conversations.toList()) }.getOrDefault(emptyList())

    // ---- Scheduled encrypted backups ----

    /** Configured scheduled-backup interval in days; 0 = off. */
    var scheduledBackupDays by mutableStateOf(
        runCatching { ScheduledBackup.intervalDays(application) }.getOrDefault(0),
    )
        private set

    fun updateScheduledBackupDays(days: Int) {
        val app = getApplication<Application>()
        val valid = when (days) {
            0, ScheduledBackup.INTERVAL_7_DAYS, ScheduledBackup.INTERVAL_14_DAYS,
            ScheduledBackup.INTERVAL_30_DAYS,
            -> days
            else -> 0
        }
        if (scheduledBackupDays == valid) return
        scheduledBackupDays = valid
        writePrefs { putInt(TelaPrefs.KEY_SCHEDULED_BACKUP_DAYS, valid) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                if (valid > 0) {
                    ScheduledBackup.scheduleNext(app)
                    ScheduledBackup.runIfDue(app)
                } else {
                    ScheduledBackup.cancel(app)
                }
            }
        }
        actionNotice = if (valid > 0) {
            "Scheduled backups on: an encrypted backup every $valid days, keeping the newest ${ScheduledBackup.KEEP_COUNT}."
        } else {
            "Scheduled backups off."
        }
    }

    fun scheduledBackupLastRunLabel(): String? {
        val last = runCatching { ScheduledBackup.lastRunEpochMs(getApplication()) }.getOrDefault(0L)
        if (last <= 0L) return null
        return SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(last))
    }

    fun backupFileCount(): Int =
        runCatching { ScheduledBackup.listBackupFiles(getApplication()).size }.getOrDefault(0)

    /** Writes one encrypted backup now (user-initiated), then trims old ones. */
    fun runBackupNow(onResult: (Boolean, String) -> Unit) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val created = ScheduledBackup.createBackupNow(app)
            if (created != null) {
                runCatching {
                    prefs.edit()
                        .putLong(TelaPrefs.KEY_SCHEDULED_BACKUP_LAST_MS, created.lastModified())
                        .apply()
                }
                onResult(true, "Encrypted backup saved (${created.name}).")
            } else {
                onResult(false, "Could not create a backup yet. Send or receive a message first.")
            }
        }
    }

    // ---- Monthly Ledger summary (count-only, opt-in) ----

    var ledgerSummaryEnabled by mutableStateOf(
        runCatching { LedgerSummaryAutomation.isEnabled(application) }.getOrDefault(false),
    )
        private set

    fun updateLedgerSummaryEnabled(enabled: Boolean) {
        if (ledgerSummaryEnabled == enabled) return
        ledgerSummaryEnabled = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_LEDGER_SUMMARY_ENABLED, enabled) }
        val app = getApplication<Application>()
        actionNotice = if (enabled) {
            "Monthly Ledger summary on: counts only, at most once a month."
        } else {
            "Monthly Ledger summary off."
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                if (enabled) {
                    LedgerSummaryAutomation.scheduleMonthly(app)
                    LedgerSummaryAutomation.postIfDue(app)
                } else {
                    LedgerSummaryAutomation.cancelMonthly(app)
                }
            }
        }
    }

    // ---- Ledger budget threshold alerts (opt-in) ----

    var ledgerBudgetAlertsEnabled by mutableStateOf(
        runCatching {
            application
                .getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)
                .getBoolean(TelaPrefs.KEY_LEDGER_BUDGET_ALERTS_ENABLED, false)
        }.getOrDefault(false),
    )
        private set

    fun updateLedgerBudgetAlertsEnabled(enabled: Boolean) {
        if (ledgerBudgetAlertsEnabled == enabled) return
        ledgerBudgetAlertsEnabled = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_LEDGER_BUDGET_ALERTS_ENABLED, enabled) }
        actionNotice = if (enabled) {
            "Budget alerts on: one notification per category when spend crosses 80% or 100% of its monthly limit."
        } else {
            "Budget alerts off."
        }
    }

    /**
     * Posts at most one alert per category per state per month for budgets that
     * crossed 80% (NEAR) or 100% (OVER). Amounts come from the user's own
     * parsed SMS. Best effort: checked when Tela is opened, like the digests.
     */
    fun checkBudgetAlerts() {
        val app = getApplication<Application>()
        if (!ledgerBudgetAlertsEnabled) return
        val progress = LedgerBudgetStore.progress(LedgerBudgetStore.all(app), ledgerTransactions())
        val due = BudgetAlertPolicy.dueAlerts(progress, BudgetAlertStore.all(app))
        if (due.isEmpty()) return
        due.forEach { alert ->
            val percent = if (alert.limit > 0) {
                (alert.spent / alert.limit * 100).toInt().coerceAtLeast(0)
            } else {
                0
            }
            val text = when (alert.state) {
                BudgetAlertState.NEAR ->
                    "${alert.category.label} is at $percent% of its monthly budget " +
                        "(₹%,.0f of ₹%,.0f).".format(alert.spent, alert.limit)
                BudgetAlertState.OVER ->
                    "${alert.category.label} has crossed its monthly budget " +
                        "(₹%,.0f of ₹%,.0f).".format(alert.spent, alert.limit)
            }
            NotificationHelper.notifyBudgetAlert(
                context = app,
                title = "Tela Ledger budget",
                text = text,
                categoryOrdinal = alert.category.ordinal,
            )
        }
        runCatching { BudgetAlertStore.record(app, due) }
    }

    // ---- Screenshot protection presets ----

    fun securedThreadIdSet(): Set<Long> = securedThreadIds

    /**
     * Applies or clears screenshot protection for threads in [categories], or every
     * thread when [categories] is null. Returns the number of threads changed.
     */
    fun applyScreenshotProtection(categories: Set<TelaCategory>?, secure: Boolean): Int {
        val app = getApplication<Application>()
        val secured = securedThreadIds.toMutableSet()
        var changed = 0
        conversations.forEach { conversation ->
            val threadId = conversation.threadId ?: return@forEach
            if (categories != null && conversation.category !in categories) return@forEach
            val wasSecured = threadId in secured
            if (wasSecured != secure) {
                if (runCatching { ThreadPrefs.setSecured(app, threadId, secure) }.isSuccess) {
                    if (secure) secured.add(threadId) else secured.remove(threadId)
                    changed++
                }
            }
        }
        securedThreadIds = runCatching { ThreadPrefs.securedThreadIds(app) }.getOrDefault(secured)
        actionNotice = if (changed == 0) {
            if (secure) "Screenshot protection is already on for those conversations."
            else "No changes were needed."
        } else {
            val noun = if (secure) "protected from screenshots" else "screenshot protection cleared"
            "$changed conversation${if (changed == 1) "" else "s"} $noun."
        }
        return changed
    }

    /** OTP and transaction threads that are not yet screenshot-protected. */
    fun unprotectedSensitiveThreadCount(): Int {
        val secured = securedThreadIdSet()
        return conversations.count { conversation ->
            val threadId = conversation.threadId
            threadId != null && threadId > 0L &&
                conversation.category in setOf(TelaCategory.OTP, TelaCategory.TRANSACTIONS) &&
                threadId !in secured
        }
    }

    // ---- Signed update channel ----

    fun updateAutoCheckSetting(enabled: Boolean) {
        autoCheckUpdates = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_AUTO_CHECK_UPDATES, enabled) }
    }

    fun updateAutoDownloadSetting(enabled: Boolean) {
        autoDownloadUpdates = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_AUTO_DOWNLOAD_UPDATES, enabled) }
        if (!enabled) updateWaitingForWifi = false
    }

    fun updateWifiOnlySetting(enabled: Boolean) {
        updateWifiOnly = enabled
        writePrefs { putBoolean(TelaPrefs.KEY_UPDATE_WIFI_ONLY, enabled) }
        if (!enabled) updateWaitingForWifi = false
    }

    /** Switches between Stable and Early access. The next check uses the new channel. */
    fun selectUpdateChannel(channel: UpdateChannel) {
        if (updateChannel == channel) return
        updateChannel = channel
        writePrefs { putString(TelaPrefs.KEY_UPDATE_CHANNEL, channel.key) }
        updateJob?.cancel()
        updateJob = null
        updateWaitingForWifi = false
        updatePromptHiddenKey = null
        updateState = UpdateState.Idle
        actionNotice = "Update channel set to ${channel.label}."
    }

    /**
     * Called after onboarding and when the app resumes after a while. When automatic
     * checks are enabled this checks the update channel quietly. A newer compatible
     * build surfaces through the new-release popup, and is downloaded automatically
     * only when the opt-in automatic-download setting is on and the network rule
     * allows it. Errors stay invisible until the user asks.
     *
     * The check is throttled to [AUTO_UPDATE_RECHECK_MS] so opening the app never fires
     * a network request more than once per window, and a version the user skipped is
     * left alone until something newer ships.
     */
    fun autoCheckForUpdates() {
        if (autoUpdateCheckStarted) return
        autoUpdateCheckStarted = true
        if (!autoCheckUpdates) return
        clearExpiredUpdateSnooze()
        val lastCheck = prefLong(TelaPrefs.KEY_LAST_UPDATE_CHECK_MS, 0L)
        if (System.currentTimeMillis() - lastCheck < AUTO_UPDATE_RECHECK_MS) return
        startUpdateCheck(silent = true, autoDownload = true)
    }

    /** Manual "Check for updates" from Settings. Always shows what is available. */
    fun checkForUpdates() {
        autoUpdateCheckStarted = true
        updateWaitingForWifi = false
        startUpdateCheck(silent = false, autoDownload = true)
    }

    /** The release the new-release popup should offer right now, or null to stay quiet. */
    fun updatePromptRelease(): UpdateRelease? = UpdatePromptPolicy.promptRelease(
        state = updateState,
        skippedTag = skippedUpdateTag,
        snoozedUntilMs = updateSnoozedUntilMs,
        nowMs = System.currentTimeMillis(),
        hiddenKey = updatePromptHiddenKey,
    )

    /** Hides the popup for the current phase only (for example while a download continues). */
    fun hideUpdatePromptForNow() {
        updatePromptHiddenKey = UpdatePromptPolicy.promptKey(updateState)
    }

    /**
     * "Remind me later": keeps the release available but hides the popup until the
     * snooze window ends. Settings still shows the release, and a newer release is
     * offered without waiting for the snooze to expire.
     */
    fun remindUpdateLater(tag: String) {
        val until = System.currentTimeMillis() + UPDATE_SNOOZE_MS
        updateSnoozedUntilMs = until
        updatePromptHiddenKey = null
        writePrefs { putLong(TelaPrefs.KEY_UPDATE_SNOOZE_UNTIL_MS, until) }
        if (tag.isNotBlank()) actionNotice = "We'll remind you about $tag later."
    }

    private fun clearExpiredUpdateSnooze() {
        if (updateSnoozedUntilMs in 1..System.currentTimeMillis()) {
            updateSnoozedUntilMs = 0L
            writePrefs { remove(TelaPrefs.KEY_UPDATE_SNOOZE_UNTIL_MS) }
        }
    }

    /**
     * Remembers that the user does not want [tag] right now. Silent auto-checks stay
     * quiet while it is the newest release; a manual check still shows it, and any
     * newer release is offered again. This is what keeps an update from nagging.
     */
    fun skipUpdate(tag: String) {
        if (tag.isBlank()) return
        updateJob?.cancel()
        updateJob = null
        skippedUpdateTag = tag
        updateWaitingForWifi = false
        updatePromptHiddenKey = null
        writePrefs { putString(TelaPrefs.KEY_SKIPPED_UPDATE_TAG, tag) }
        updateState = UpdateState.Idle
        actionNotice = "Skipped $tag. Check for updates anytime to install it later."
    }

    /** Clears a previous skip so the next auto-check offers updates again. */
    fun clearSkippedUpdate() {
        skippedUpdateTag = null
        writePrefs { remove(TelaPrefs.KEY_SKIPPED_UPDATE_TAG) }
    }

    /** Shows the bundled "what's new" for the installed build from Settings. */
    fun showWhatsNewFromSettings() {
        val current = BuildConfig.VERSION_NAME
        val notes = WhatsNew.forVersion(current) ?: return
        whatsNewVersion = WhatsNew.baseVersion(current)
        whatsNewNotes = notes
    }

    /** Checks once per process whether the bundled "what's new" should be shown after an update. */
    fun checkWhatsNew() {
        if (whatsNewChecked || !hasOnboarded) return
        whatsNewChecked = true
        val current = BuildConfig.VERSION_NAME
        val lastSeen = prefString(TelaPrefs.KEY_LAST_SEEN_VERSION, null)
        val notes = WhatsNew.forVersion(current)
        if (UpdatePromptPolicy.shouldShowWhatsNew(lastSeen, current) && notes != null) {
            whatsNewVersion = WhatsNew.baseVersion(current)
            whatsNewNotes = notes
        } else {
            writePrefs { putString(TelaPrefs.KEY_LAST_SEEN_VERSION, current) }
        }
    }

    /** Closes the "what's new" dialog and remembers this version as seen. */
    fun dismissWhatsNew() {
        writePrefs { putString(TelaPrefs.KEY_LAST_SEEN_VERSION, BuildConfig.VERSION_NAME) }
        whatsNewVersion = null
        whatsNewNotes = null
    }

    /** Clears a failed update check so the card returns to its neutral state. */
    fun dismissUpdateFailure() {
        if (updateState is UpdateState.Failed) updateState = UpdateState.Idle
    }

    /** Starts downloading the currently available release (resumes any saved partial). */
    fun downloadUpdate() {
        val available = updateState as? UpdateState.Available ?: return
        if (!available.installable) return
        updateWaitingForWifi = false
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            performDownload(available.release)
        }
    }

    /** Pauses an in-progress download; the partial file is kept for Resume. */
    fun pauseUpdateDownload() {
        val downloading = updateState as? UpdateState.Downloading ?: return
        updateJob?.cancel()
        updateJob = null
        updateState = UpdateState.Paused(
            release = downloading.release,
            downloadedBytes = downloading.downloadedBytes,
            totalBytes = downloading.totalBytes,
        )
    }

    /** Resumes a paused download from the bytes already saved. */
    fun resumeUpdateDownload() {
        val paused = updateState as? UpdateState.Paused ?: return
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            performDownload(paused.release)
        }
    }

    /** Cancels an in-progress or paused download and deletes the partial file. */
    fun cancelUpdateDownload() {
        val release = when (val current = updateState) {
            is UpdateState.Downloading -> current.release
            is UpdateState.Paused -> current.release
            else -> return
        }
        updateJob?.cancel()
        updateJob = null
        UpdateManager.clearPartialUpdate(getApplication(), release)
        updateWaitingForWifi = false
        updateState = UpdateState.Available(release, installable = true)
        actionNotice = "Update download cancelled."
    }

    /** Retries a failed download from the saved partial, or re-checks when no release is known. */
    fun retryUpdateDownload() {
        val failed = updateState as? UpdateState.Failed ?: return
        val release = failed.release
        if (release == null) {
            checkForUpdates()
            return
        }
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            performDownload(release)
        }
    }

    /** Hands the downloaded APK to Android's package installer, or asks for permission first. */
    fun installUpdate() {
        val ready = updateState as? UpdateState.ReadyToInstall ?: return
        val app = getApplication<Application>()
        val apk = File(ready.apkPath)
        if (!apk.exists()) {
            updateState = UpdateState.Failed("The downloaded update file is missing. Check for updates again.")
            return
        }
        try {
            if (!UpdateManager.canRequestPackageInstalls(app)) {
                updateState = ready.copy(needsInstallPermission = true)
                UpdateManager.openInstallPermissionSettings(app)
                return
            }
            UpdateManager.installApk(app, apk)
            updateState = ready.copy(needsInstallPermission = false)
            // The system installer is now in front; do not re-open the popup when the
            // user comes back to Tela. Settings still offers Install update.
            updatePromptHiddenKey = UpdatePromptPolicy.promptKey(updateState)
        } catch (error: Throwable) {
            updateState = UpdateState.Failed(
                message = error.message ?: "Android's package installer could not be opened.",
                release = ready.release,
            )
        }
    }

    /** Opens the system screen that lets Tela request an app install. */
    fun openInstallPermissionSettings() {
        val ready = updateState as? UpdateState.ReadyToInstall ?: return
        try {
            UpdateManager.openInstallPermissionSettings(getApplication())
            updateState = ready.copy(needsInstallPermission = true)
        } catch (error: Throwable) {
            updateState = UpdateState.Failed(error.message ?: "Android's install permission screen could not be opened.")
        }
    }

    private fun startUpdateCheck(silent: Boolean, autoDownload: Boolean) {
        updateJob?.cancel()
        writePrefs { putLong(TelaPrefs.KEY_LAST_UPDATE_CHECK_MS, System.currentTimeMillis()) }
        updateJob = viewModelScope.launch {
            try {
                runUpdateCheck(silent = silent, autoDownload = autoDownload)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                updateState = if (silent) {
                    UpdateState.Idle
                } else {
                    UpdateState.Failed(error.message ?: "Could not reach the update service.")
                }
            }
        }
    }

    private suspend fun runUpdateCheck(silent: Boolean, autoDownload: Boolean) {
        if (!silent) updateState = UpdateState.Checking
        val app = getApplication<Application>()
        val currentVersion = BuildConfig.VERSION_NAME
        val channel = updateChannel
        val result = withContext(Dispatchers.IO) { UpdateManager.fetchLatestRelease(channel) }
        val release = result.getOrNull()

        if (result.isFailure) {
            updateWaitingForWifi = false
            updateState = if (silent) {
                UpdateState.Idle
            } else {
                UpdateState.Failed(result.exceptionOrNull()?.message ?: "Could not reach the update service.")
            }
            return
        }
        if (release == null) {
            updateWaitingForWifi = false
            updateState = if (silent) {
                UpdateState.Idle
            } else {
                UpdateState.UpToDate(
                    currentVersion = currentVersion,
                    latestTag = null,
                    message = if (channel == UpdateChannel.STABLE) {
                        "No stable releases have been published yet. Switch to Early access for alpha and beta builds."
                    } else {
                        "No updates have been published yet. New builds will appear here."
                    },
                )
            }
            return
        }
        if (!UpdateManager.isUpdateAvailable(currentVersion, release.tagName)) {
            updateWaitingForWifi = false
            updateState = if (silent) {
                UpdateState.Idle
            } else {
                UpdateState.UpToDate(
                    currentVersion = currentVersion,
                    latestTag = release.tagName,
                    message = "You're on the newest published build (${release.tagName}).",
                )
            }
            return
        }

        // A release newer than the one the user skipped: drop the stale skip so the
        // new build is offered again on the next check.
        val skipped = skippedUpdateTag
        if (skipped != null && skipped != release.tagName) {
            clearSkippedUpdate()
        }
        // Silent checks respect an explicit skip: stay quiet while the skipped tag is
        // still the newest release, so an update can never nag or block the app. A
        // manual "Check for updates" always shows what is available.
        if (silent && skipped == release.tagName) {
            updateWaitingForWifi = false
            updateState = UpdateState.Idle
            return
        }

        val compatibility = UpdateManager.compatibilityNote(release, BuildConfig.DEBUG)
        if (compatibility != null) {
            // A silent background check must not surface a confusing "Release found"
            // warning for an APK from the other install channel (debug vs release).
            updateWaitingForWifi = false
            updateState = if (silent) {
                UpdateState.Idle
            } else {
                UpdateState.Available(release, installable = false, note = compatibility)
            }
            return
        }

        val existing = withContext(Dispatchers.IO) {
            runCatching { UpdateManager.downloadedApkFor(app, release) }.getOrNull()
        }
        if (existing != null) {
            updateWaitingForWifi = false
            updatePromptHiddenKey = null
            updateState = UpdateState.ReadyToInstall(
                release = release,
                apkPath = existing.absolutePath,
                needsInstallPermission = !UpdateManager.canRequestPackageInstalls(app),
            )
            return
        }

        updatePromptHiddenKey = null
        updateWaitingForWifi = false
        updateState = UpdateState.Available(release, installable = true)
        if (autoDownload && autoDownloadUpdates) {
            val status = withContext(Dispatchers.IO) {
                runCatching { UpdateManager.networkStatus(app) }
                    .getOrDefault(UpdateNetworkStatus(available = false, metered = true))
            }
            if (UpdatePromptPolicy.shouldAutoDownload(
                    wifiOnly = updateWifiOnly,
                    metered = status.metered,
                    hasNetwork = status.available,
                )
            ) {
                performDownload(release)
            } else {
                updateWaitingForWifi = updateWifiOnly && status.available && status.metered
            }
        }
    }

    /**
     * When an automatic download was waiting for Wi-Fi, start it on resume as soon as
     * an unmetered network is available.
     */
    private fun maybeResumeAutoDownload() {
        val available = updateState as? UpdateState.Available ?: return
        if (!available.installable || !autoDownloadUpdates || !updateWaitingForWifi) return
        if (updateJob?.isActive == true) return
        updateJob = viewModelScope.launch {
            val app = getApplication<Application>()
            val status = withContext(Dispatchers.IO) {
                runCatching { UpdateManager.networkStatus(app) }
                    .getOrDefault(UpdateNetworkStatus(available = false, metered = true))
            }
            if (UpdatePromptPolicy.shouldAutoDownload(
                    wifiOnly = updateWifiOnly,
                    metered = status.metered,
                    hasNetwork = status.available,
                )
            ) {
                updateWaitingForWifi = false
                performDownload(available.release)
            }
        }
    }

    private suspend fun performDownload(release: UpdateRelease) {
        val app = getApplication<Application>()
        updateWaitingForWifi = false
        updatePromptHiddenKey = null
        updateState = UpdateState.Downloading(release, 0L, release.apkSize)
        val mainHandler = Handler(Looper.getMainLooper())
        try {
            val file = updateDownloadMutex.withLock {
                withContext(Dispatchers.IO) {
                    UpdateManager.downloadReleaseApk(app, release) { downloaded, total ->
                        mainHandler.post {
                            val current = updateState
                            if (current is UpdateState.Downloading && current.release.tagName == release.tagName) {
                                updateState = UpdateState.Downloading(release, downloaded, total)
                            }
                        }
                    }
                }
            }
            currentCoroutineContext().ensureActive()
            updateState = UpdateState.ReadyToInstall(
                release = release,
                apkPath = file.absolutePath,
                needsInstallPermission = !UpdateManager.canRequestPackageInstalls(app),
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            updateWaitingForWifi = false
            updateState = UpdateState.Failed(
                message = error.message ?: "The update could not be downloaded.",
                release = release,
            )
        }
    }

    companion object {
        private const val MAX_UNLOCK_ATTEMPTS = 5
        private const val UNLOCK_LOCKOUT_MS = 30_000L
        private const val AUTO_UPDATE_RECHECK_MS = 6 * 60 * 60 * 1000L
        private const val UPDATE_SNOOZE_MS = 12 * 60 * 60 * 1000L
        private val AUTO_CLEAN_CATEGORIES = TelaCategory.entries.toList()
    }

    private data class AutomationSnapshot(
        val templates: List<MessageTemplate>,
        val scheduled: List<ScheduledMessage>,
        val rules: List<AutomationRule>,
        val dnd: Map<String, ContactDnd>,
        val contactSim: Map<String, Int> = emptyMap(),
        val flowHistoryEnabled: Boolean = false,
        val flowHistory: List<FlowHistoryEntry> = emptyList(),
    )
}
