package app.tela.sms.ui

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tela.sms.BuildConfig
import app.tela.sms.data.CleanSlateResult
import app.tela.sms.data.CleanSlateScope
import app.tela.sms.data.Conversation
import app.tela.sms.data.DeliveryState
import app.tela.sms.data.Message
import app.tela.sms.data.TelaCategory
import app.tela.sms.data.TelaTab
import app.tela.sms.data.ThemeMode
import app.tela.sms.data.dominantCategory
import app.tela.sms.telephony.NotificationHelper
import app.tela.sms.telephony.SenderOverrides
import app.tela.sms.telephony.TelaIntentRequest
import app.tela.sms.telephony.TelaIntentRouter
import app.tela.sms.telephony.TelaPrefs
import app.tela.sms.telephony.TelephonyEvents
import app.tela.sms.telephony.TelephonyFormatting
import app.tela.sms.telephony.TelephonyPermissions
import app.tela.sms.telephony.TelephonyRepository
import app.tela.sms.updates.UpdateManager
import app.tela.sms.updates.UpdateRelease
import app.tela.sms.updates.UpdateState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Prefill payload when another app shares text with Tela. */
data class ComposeRequest(
    val name: String = "",
    val address: String = "",
    val body: String = "",
)

/**
 * App state backed by Android's real Telephony provider.
 *
 * SMS is read, sent, marked read, blocked and deleted through the system provider;
 * settings and GitHub Releases updater state live alongside it. Tela Vault
 * encryption and app lock are still planned and are not claimed here.
 */
class TelaViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)

    var hasOnboarded by mutableStateOf(prefs.getBoolean(TelaPrefs.KEY_ONBOARDED, false))
        private set

    val conversations = mutableStateListOf<Conversation>()

    var activeConversationId by mutableStateOf<String?>(null)
        private set

    var selectedTab by mutableStateOf(TelaTab.MESSAGES)
    var themeMode by mutableStateOf(ThemeMode.SYSTEM)

    var shieldEnabled by mutableStateOf(prefs.getBoolean(TelaPrefs.KEY_SHIELD_ENABLED, true))
        private set
    var hideOtpOnLockScreen by mutableStateOf(prefs.getBoolean(TelaPrefs.KEY_HIDE_OTP_LOCK, true))
        private set
    var hideNotificationContent by mutableStateOf(prefs.getBoolean(TelaPrefs.KEY_HIDE_PREVIEW, true))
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

    var blockedSenderCount by mutableStateOf(SenderOverrides.blockedCount(application))
        private set
    var trustedSenderCount by mutableStateOf(SenderOverrides.trustedCount(application))
        private set

    /** File name of the most recent Clean Slate backup saved in this session. */
    var lastBackupLabel by mutableStateOf<String?>(null)
        private set

    /** Whether Tela checks GitHub and downloads newer releases automatically on launch. */
    var autoDownloadUpdates by mutableStateOf(
        prefs.getBoolean(TelaPrefs.KEY_AUTO_DOWNLOAD_UPDATES, true),
    )
        private set

    /** Current state of the GitHub Releases updater shown in Settings. */
    var updateState by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    private var updateJob: Job? = null
    private var refreshJob: Job? = null
    private var refreshGeneration = 0
    private var autoUpdateCheckStarted = false
    private var nextMessageId = 1L
    private var nextConversationId = 1L
    private var pendingOpenThreadId: Long? = null

    init {
        refreshTelephonyStatus(triggerReload = false)
        if (smsReady) refreshInbox()
        viewModelScope.launch {
            TelephonyEvents.changes.collect { refreshInbox() }
        }
        viewModelScope.launch {
            TelaIntentRouter.requests.collect { request ->
                if (request != null && hasOnboarded) {
                    handleIntentRequest(request)
                    TelaIntentRouter.clear(request)
                }
            }
        }
    }

    fun completeOnboarding() {
        prefs.edit().putBoolean(TelaPrefs.KEY_ONBOARDED, true).apply()
        hasOnboarded = true
        selectedTab = TelaTab.MESSAGES
        consumePendingIntent()
    }

    /** Called whenever the activity resumes, so role/permission changes are picked up. */
    fun onAppResume() {
        val app = getApplication<Application>()
        NotificationHelper.ensureChannels(app)
        refreshTelephonyStatus(triggerReload = false)
        refreshInbox()
    }

    fun refreshTelephonyStatus(triggerReload: Boolean = true) {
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

    fun updateShieldEnabled(enabled: Boolean) {
        if (shieldEnabled == enabled) return
        shieldEnabled = enabled
        prefs.edit().putBoolean(TelaPrefs.KEY_SHIELD_ENABLED, enabled).apply()
        refreshInbox()
    }

    fun updateHideOtpOnLockScreen(enabled: Boolean) {
        hideOtpOnLockScreen = enabled
        prefs.edit().putBoolean(TelaPrefs.KEY_HIDE_OTP_LOCK, enabled).apply()
    }

    fun updateHideNotificationContent(enabled: Boolean) {
        hideNotificationContent = enabled
        prefs.edit().putBoolean(TelaPrefs.KEY_HIDE_PREVIEW, enabled).apply()
    }

    /** Reloads real SMS from the Telephony provider on a background thread. */
    fun refreshInbox() {
        val app = getApplication<Application>()
        val shield = shieldEnabled
        val generation = ++refreshGeneration
        refreshJob?.cancel()
        if (!smsReady) {
            refreshJob = null
            applyLoadedConversations(emptyList())
            isLoadingInbox = false
            return
        }
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            isLoadingInbox = true
            try {
                val loaded = withContext(Dispatchers.IO) {
                    TelephonyRepository.loadConversations(app, shield)
                }
                if (generation == refreshGeneration) {
                    applyLoadedConversations(loaded)
                    isLoadingInbox = false
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (generation == refreshGeneration) {
                    isLoadingInbox = false
                    actionNotice = "Could not read SMS: ${error.message ?: "permission or system error"}"
                }
            }
        }
        refreshJob = job
        job.start()
    }

    private fun applyLoadedConversations(loaded: List<Conversation>) {
        val loadedKeys = loaded.map { SenderOverrides.normalizeKey(it.address) }.toSet()
        val drafts = conversations.filter { conversation ->
            conversation.threadId == null &&
                SenderOverrides.normalizeKey(conversation.address) !in loadedKeys
        }
        val merged = drafts + loaded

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
     * Sends a real SMS through SmsManager. Returns false when the draft should stay
     * in the composer (setup missing or blank); true once the message is queued.
     */
    fun sendMessage(text: String): Boolean {
        val id = activeConversationId ?: return false
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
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
        val optimisticId = "pending-${nextMessageId++}"
        val optimistic = Message(
            id = optimisticId,
            body = trimmed,
            timeLabel = TelephonyFormatting.formatMessageTime(now),
            isOutgoing = true,
            category = TelaCategory.PERSONAL,
            status = DeliveryState.SENDING,
            timestamp = now,
            threadId = current.threadId,
        )
        conversations[index] = current.copy(messages = current.messages + optimistic)

        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    TelephonyRepository.sendSms(
                        context = app,
                        address = current.address,
                        body = trimmed,
                        existingThreadId = current.threadId,
                        requestedSubscriptionId = current.subscriptionId,
                    )
                }
            }
            outcome.onSuccess {
                TelephonyEvents.notifyChanged()
            }.onFailure { error ->
                val failedIndex = conversations.indexOfFirst { conversation ->
                    conversation.messages.any { it.id == optimisticId }
                }
                if (failedIndex >= 0) {
                    val conversation = conversations[failedIndex]
                    conversations[failedIndex] = conversation.copy(
                        messages = conversation.messages.map { message ->
                            if (message.id == optimisticId) message.copy(status = DeliveryState.FAILED) else message
                        },
                    )
                }
                actionNotice = error.message ?: "Could not send this SMS."
            }
        }
        return true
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
     * optionally saving a plain JSON backup snapshot first. If the backup fails,
     * nothing is deleted. Callback runs on the main thread.
     */
    fun cleanSlate(
        scope: CleanSlateScope,
        backupFirst: Boolean,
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
                    val backup = runCatching { writeBackupSnapshot(snapshot) }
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
                val deleted = runCatching { TelephonyRepository.deleteAllMessages(app) }
                if (deleted.isFailure) {
                    return@withContext CleanSlateResult(
                        success = false,
                        backupSaved = backupFile != null,
                        backupFileName = backupFile?.name,
                        conversationsDeleted = 0,
                        messagesDeleted = 0,
                        error = deleted.exceptionOrNull()?.message ?: "Android did not allow deleting messages.",
                    )
                }
                CleanSlateResult(
                    success = true,
                    backupSaved = backupFile != null,
                    backupFileName = backupFile?.name,
                    conversationsDeleted = conversationCount,
                    messagesDeleted = messageCount,
                )
            }
            if (outcome.backupSaved) lastBackupLabel = outcome.backupFileName
            if (outcome.success) {
                conversations.clear()
                activeConversationId = null
                NotificationHelper.cancelAll(app)
                when (scope) {
                    CleanSlateScope.ALL_CONVERSATIONS -> selectedTab = TelaTab.SETTINGS
                    CleanSlateScope.RESET_APP -> {
                        resetSettingsToDefaults()
                        SenderOverrides.clear(app)
                        blockedSenderCount = 0
                        trustedSenderCount = 0
                        prefs.edit().clear().apply()
                        hasOnboarded = false
                        selectedTab = TelaTab.MESSAGES
                    }
                }
            }
            onResult(outcome)
        }
    }

    private fun resetSettingsToDefaults() {
        themeMode = ThemeMode.SYSTEM
        shieldEnabled = true
        hideOtpOnLockScreen = true
        hideNotificationContent = true
        autoDownloadUpdates = true
        updateJob?.cancel()
        updateState = UpdateState.Idle
        autoUpdateCheckStarted = false
    }

    private fun writeBackupSnapshot(snapshot: List<Conversation>): File {
        val app = getApplication<Application>()
        val dir = File(app.filesDir, "backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(dir, "tela-backup-$stamp.json")

        val root = JSONObject()
        root.put("app", "Tela")
        root.put("format", "plain-json")
        root.put("note", "Plain JSON backup in app-private storage. Encryption is planned with Tela Vault.")
        root.put("createdAtEpochMs", System.currentTimeMillis())
        val threads = JSONArray()
        snapshot.forEach { conversation ->
            val thread = JSONObject()
            thread.put("id", conversation.id)
            thread.put("name", conversation.name)
            thread.put("address", conversation.address)
            thread.put("category", conversation.category.name)
            thread.put("simLabel", conversation.simLabel)
            thread.put("threadId", conversation.threadId ?: JSONObject.NULL)
            val messages = JSONArray()
            conversation.messages.forEach { message ->
                val item = JSONObject()
                item.put("id", message.id)
                item.put("body", message.body)
                item.put("timeLabel", message.timeLabel)
                item.put("isOutgoing", message.isOutgoing)
                item.put("category", message.category.name)
                item.put("status", message.status.name)
                if (message.timestamp > 0L) item.put("timestamp", message.timestamp)
                if (message.flagReason != null) item.put("flagReason", message.flagReason)
                messages.put(item)
            }
            thread.put("messages", messages)
            threads.put(thread)
        }
        root.put("conversations", threads)
        try {
            file.writeText(root.toString(2))
        } catch (error: Exception) {
            runCatching { file.delete() }
            throw error
        }
        return file
    }

    private fun handleIntentRequest(request: TelaIntentRequest) {
        selectedTab = TelaTab.MESSAGES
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

    // ---- GitHub Releases updater ----

    fun updateAutoDownloadSetting(enabled: Boolean) {
        autoDownloadUpdates = enabled
        prefs.edit().putBoolean(TelaPrefs.KEY_AUTO_DOWNLOAD_UPDATES, enabled).apply()
    }

    /**
     * Called once per app process after onboarding. When automatic updates are enabled
     * this checks GitHub silently, downloads a newer compatible APK and leaves it ready
     * for Android's install confirmation. Errors stay invisible until the user asks.
     */
    fun autoCheckForUpdates() {
        if (autoUpdateCheckStarted) return
        autoUpdateCheckStarted = true
        if (!autoDownloadUpdates) return
        startUpdateCheck(silent = true, autoDownload = true)
    }

    /** Manual "Check for updates" from Settings. */
    fun checkForUpdates() {
        autoUpdateCheckStarted = true
        startUpdateCheck(silent = false, autoDownload = true)
    }

    /** Starts downloading the currently available release. */
    fun downloadUpdate() {
        val available = updateState as? UpdateState.Available ?: return
        if (!available.installable) return
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            performDownload(available.release)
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
        } catch (error: Exception) {
            updateState = UpdateState.Failed(error.message ?: "Android's package installer could not be opened.")
        }
    }

    /** Opens the system screen that lets Tela request an app install. */
    fun openInstallPermissionSettings() {
        val ready = updateState as? UpdateState.ReadyToInstall ?: return
        try {
            UpdateManager.openInstallPermissionSettings(getApplication())
            updateState = ready.copy(needsInstallPermission = true)
        } catch (error: Exception) {
            updateState = UpdateState.Failed(error.message ?: "Android's install permission screen could not be opened.")
        }
    }

    private fun startUpdateCheck(silent: Boolean, autoDownload: Boolean) {
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            if (!silent) updateState = UpdateState.Checking
            val app = getApplication<Application>()
            val currentVersion = BuildConfig.VERSION_NAME
            val result = withContext(Dispatchers.IO) { UpdateManager.fetchLatestRelease() }
            val release = result.getOrNull()

            if (result.isFailure) {
                updateState = if (silent) {
                    UpdateState.Idle
                } else {
                    UpdateState.Failed(result.exceptionOrNull()?.message ?: "Could not reach GitHub.")
                }
                return@launch
            }
            if (release == null) {
                updateState = if (silent) {
                    UpdateState.Idle
                } else {
                    UpdateState.UpToDate(
                        currentVersion = currentVersion,
                        latestTag = null,
                        message = "No GitHub releases have been published yet. The first release will appear here.",
                    )
                }
                return@launch
            }
            if (!UpdateManager.isUpdateAvailable(currentVersion, release.tagName)) {
                updateState = if (silent) {
                    UpdateState.Idle
                } else {
                    UpdateState.UpToDate(
                        currentVersion = currentVersion,
                        latestTag = release.tagName,
                        message = "You're on the newest published build (${release.tagName}).",
                    )
                }
                return@launch
            }

            val compatibility = UpdateManager.compatibilityNote(release, BuildConfig.DEBUG)
            if (compatibility != null) {
                updateState = UpdateState.Available(release, installable = false, note = compatibility)
                return@launch
            }

            val existing = withContext(Dispatchers.IO) { UpdateManager.downloadedApkFor(app, release) }
            if (existing != null) {
                updateState = UpdateState.ReadyToInstall(
                    release = release,
                    apkPath = existing.absolutePath,
                    needsInstallPermission = !UpdateManager.canRequestPackageInstalls(app),
                )
                return@launch
            }

            updateState = UpdateState.Available(release, installable = true)
            if (autoDownload && autoDownloadUpdates) {
                performDownload(release)
            }
        }
    }

    private suspend fun performDownload(release: UpdateRelease) {
        val app = getApplication<Application>()
        updateState = UpdateState.Downloading(release, 0L, release.apkSize)
        val mainHandler = Handler(Looper.getMainLooper())
        try {
            val file = withContext(Dispatchers.IO) {
                UpdateManager.downloadReleaseApk(app, release) { downloaded, total ->
                    mainHandler.post {
                        val current = updateState
                        if (current is UpdateState.Downloading && current.release.tagName == release.tagName) {
                            updateState = UpdateState.Downloading(release, downloaded, total)
                        }
                    }
                }
            }
            updateState = UpdateState.ReadyToInstall(
                release = release,
                apkPath = file.absolutePath,
                needsInstallPermission = !UpdateManager.canRequestPackageInstalls(app),
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            updateState = UpdateState.Failed(error.message ?: "The update could not be downloaded.")
        }
    }
}
