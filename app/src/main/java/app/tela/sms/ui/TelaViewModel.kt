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
import app.tela.sms.data.DemoData
import app.tela.sms.data.Message
import app.tela.sms.data.TelaCategory
import app.tela.sms.data.TelaTab
import app.tela.sms.data.ThemeMode
import app.tela.sms.data.dominantCategory
import app.tela.sms.updates.UpdateManager
import app.tela.sms.updates.UpdateRelease
import app.tela.sms.updates.UpdateState
import kotlinx.coroutines.CancellationException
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

/**
 * Session state for the preview build.
 *
 * In the next milestone this holder will delegate SMS/MMS persistence to the system
 * Telephony provider through repositories, and store settings/preferences in
 * encrypted local storage. For now it demonstrates the full UI flow with sample data.
 */
class TelaViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("tela_prefs", Context.MODE_PRIVATE)

    var hasOnboarded by mutableStateOf(prefs.getBoolean(KEY_ONBOARDED, false))
        private set

    val conversations = mutableStateListOf<Conversation>().apply {
        addAll(DemoData.buildDemoConversations())
    }

    var activeConversationId by mutableStateOf<String?>(null)
        private set

    var selectedTab by mutableStateOf(TelaTab.MESSAGES)
    var themeMode by mutableStateOf(ThemeMode.SYSTEM)

    // Settings shown in the preview UI. Persistence and real enforcement arrive with
    // the security milestone; defaults mirror the product plan.
    var shieldEnabled by mutableStateOf(true)
    var appLockEnabled by mutableStateOf(false)
    var hideOtpOnLockScreen by mutableStateOf(true)
    var autoDownloadMmsOnWifiOnly by mutableStateOf(true)
    var hideNotificationContent by mutableStateOf(true)

    /** File name of the most recent Clean Slate backup saved in this session. */
    var lastBackupLabel by mutableStateOf<String?>(null)
        private set

    /** Whether Tela checks GitHub and downloads newer releases automatically on launch. */
    var autoDownloadUpdates by mutableStateOf(prefs.getBoolean(KEY_AUTO_DOWNLOAD_UPDATES, true))
        private set

    /** Current state of the GitHub Releases updater shown in Settings. */
    var updateState by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    private var updateJob: Job? = null
    private var autoUpdateCheckStarted = false
    private var nextMessageId = 1L
    private var nextConversationId = 1L

    fun completeOnboarding() {
        prefs.edit().putBoolean(KEY_ONBOARDED, true).apply()
        hasOnboarded = true
        selectedTab = TelaTab.MESSAGES
    }

    fun activeConversation(): Conversation? =
        conversations.firstOrNull { it.id == activeConversationId }

    fun openConversation(id: String) {
        activeConversationId = id
        markRead(id)
    }

    fun closeConversation() {
        activeConversationId = null
    }

    private fun markRead(id: String) {
        val index = conversations.indexOfFirst { it.id == id }
        if (index < 0) return
        val current = conversations[index]
        if (current.unreadCount == 0 && current.messages.none { it.isUnread }) return
        conversations[index] = current.copy(
            unreadCount = 0,
            messages = current.messages.map { it.copy(isUnread = false) },
        )
    }

    fun sendMessage(text: String) {
        val id = activeConversationId ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val index = conversations.indexOfFirst { it.id == id }
        if (index < 0) return
        val current = conversations[index]
        val outgoing = Message(
            id = "local-${nextMessageId++}",
            body = trimmed,
            timeLabel = "Just now",
            isOutgoing = true,
            category = TelaCategory.PERSONAL,
            status = DeliveryState.SENT,
        )
        conversations[index] = current.copy(messages = current.messages + outgoing)
    }

    fun startConversation(name: String, address: String): String {
        val safeName = name.trim().ifEmpty { address.trim() }
        val safeAddress = address.trim().ifEmpty { "+91 00000 00000" }
        val id = "new-${nextConversationId++}"
        val conversation = DemoData.newPreviewConversation(safeName, safeAddress, id)
        conversations.add(0, conversation)
        selectedTab = TelaTab.MESSAGES
        openConversation(id)
        return id
    }

    /** User override: trust a flagged sender and restore the thread to Personal. */
    fun trustSender(id: String) {
        val index = conversations.indexOfFirst { it.id == id }
        if (index < 0) return
        val current = conversations[index]
        val cleaned = current.messages.map {
            if (!it.isOutgoing && it.category in setOf(TelaCategory.SPAM, TelaCategory.FRAUD)) {
                it.copy(category = TelaCategory.PERSONAL, flagReason = null)
            } else {
                it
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
    }

    fun blockSender(id: String) {
        conversations.removeAll { it.id == id }
        if (activeConversationId == id) activeConversationId = null
    }

    /** Clean Slate — removes every conversation in the preview inbox. */
    fun deleteAllConversations() {
        conversations.clear()
        activeConversationId = null
    }

    /**
     * Clean Slate with an optional backup-first step.
     *
     * The preview backup is a plain JSON snapshot in app-private storage
     * (filesDir/backups); v1.1 swaps this for an encrypted Tela Vault archive.
     * If a requested backup fails, nothing is deleted.
     */
    fun cleanSlate(scope: CleanSlateScope, backupFirst: Boolean): CleanSlateResult {
        val conversationCount = conversations.size
        val messageCount = totalMessages()
        var backupFile: File? = null

        if (backupFirst) {
            val backup = runCatching { writeBackupSnapshot() }
            backupFile = backup.getOrNull()
            if (backupFile == null) {
                return CleanSlateResult(
                    success = false,
                    backupSaved = false,
                    backupFileName = null,
                    conversationsDeleted = 0,
                    messagesDeleted = 0,
                    error = "Could not save the backup, so nothing was deleted.",
                )
            }
            lastBackupLabel = backupFile.name
        }

        conversations.clear()
        activeConversationId = null

        when (scope) {
            CleanSlateScope.ALL_CONVERSATIONS -> {
                selectedTab = TelaTab.SETTINGS
            }

            CleanSlateScope.RESET_APP -> {
                resetSettingsToDefaults()
                prefs.edit().clear().apply()
                hasOnboarded = false
                selectedTab = TelaTab.MESSAGES
            }
        }

        return CleanSlateResult(
            success = true,
            backupSaved = backupFile != null,
            backupFileName = backupFile?.name,
            conversationsDeleted = conversationCount,
            messagesDeleted = messageCount,
        )
    }

    private fun resetSettingsToDefaults() {
        themeMode = ThemeMode.SYSTEM
        shieldEnabled = true
        appLockEnabled = false
        hideOtpOnLockScreen = true
        autoDownloadMmsOnWifiOnly = true
        hideNotificationContent = true
        autoDownloadUpdates = true
        updateJob?.cancel()
        updateState = UpdateState.Idle
    }

    private fun writeBackupSnapshot(): File {
        val app = getApplication<Application>()
        val dir = File(app.filesDir, "backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(dir, "tela-backup-$stamp.json")

        val root = JSONObject()
        root.put("app", "Tela")
        root.put("format", "preview-plain-json")
        root.put("note", "Preview backup. v1.1 will encrypt backups with Tela Vault.")
        root.put("createdAtEpochMs", System.currentTimeMillis())
        val threads = JSONArray()
        conversations.forEach { conversation ->
            val thread = JSONObject()
            thread.put("id", conversation.id)
            thread.put("name", conversation.name)
            thread.put("address", conversation.address)
            thread.put("category", conversation.category.name)
            thread.put("simLabel", conversation.simLabel)
            val messages = JSONArray()
            conversation.messages.forEach { message ->
                val item = JSONObject()
                item.put("id", message.id)
                item.put("body", message.body)
                item.put("timeLabel", message.timeLabel)
                item.put("isOutgoing", message.isOutgoing)
                item.put("category", message.category.name)
                item.put("status", message.status.name)
                if (message.flagReason != null) item.put("flagReason", message.flagReason)
                messages.put(item)
            }
            thread.put("messages", messages)
            threads.put(thread)
        }
        root.put("conversations", threads)

        file.writeText(root.toString(2))
        return file
    }

    fun updateAutoDownloadSetting(enabled: Boolean) {
        autoDownloadUpdates = enabled
        prefs.edit().putBoolean(KEY_AUTO_DOWNLOAD_UPDATES, enabled).apply()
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

    fun reloadSampleInbox() {
        conversations.clear()
        conversations.addAll(DemoData.buildDemoConversations())
    }

    fun totalMessages(): Int = conversations.sumOf { it.messages.size }

    fun flaggedConversations(): List<Conversation> =
        conversations.filter { it.category == TelaCategory.SPAM || it.category == TelaCategory.FRAUD }

    fun categoryCounts(): Map<TelaCategory, Int> =
        TelaCategory.entries.associateWith { category -> conversations.count { it.category == category } }

    companion object {
        private const val KEY_ONBOARDED = "onboarded_v1"
        private const val KEY_AUTO_DOWNLOAD_UPDATES = "auto_download_updates"
    }
}
