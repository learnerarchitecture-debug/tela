package app.tela.sms.updates

/**
 * Bundled "what's new" notes for the installed build.
 *
 * The notes ship inside the APK so the after-update screen and the Settings
 * entry work offline. Only describe changes that are actually in the build.
 */
object WhatsNew {

    private val notesByVersion: Map<String, String> = mapOf(
        "3.1.0" to """
            Tela 3.1.0 - the stable release
            - This is the stable 3.1.0 build: everything from the 3.1.0-alpha01 to alpha08 increments, stabilised.
            - Updates and release notes: new-release popup, opt-in downloads, one-tap install, bundled what's new, update channels.
            - Safe delete: local Trash with Undo, multi-select bulk actions, smart selection, duplicate cleanup, tags.
            - UI refresh: denser inbox, contact photos, sticky dates, full-screen photo viewer, richer composer.
            - Security core: Vault key rotation, lock timing, notification preview masking, Ledger privacy lock, re-auth for sensitive actions, clipboard controls, panic lock action, break-in log.
            - Messaging completion: multi-photo MMS (up to 10 photos), editable recurring scheduled sends, reboot re-arm, group picture-message labelling, honest MMS status.
            - Notifications and platform: split OTP/transaction channels, Archive notification action, launcher shortcuts, full boot re-arm, reduced-motion support.
            - Ledger incremental: spending trends, opt-in budget alerts, ledger corrections with undo.
            - India-first: regional reply samples in seven Indian languages and national-holiday quiet mode.
            - Licence: Tela 3.1.0 is released under GPL-3.0.
            - Honest limits: incoming MMS retrieval, full UI localisation, on-device translation, duress PIN, contact-card notes and Wear OS remain planned; MMS status stays Sent/Failed only; real SMS stays on your phone.
        """.trimIndent(),
        "3.1.0-alpha08" to """
            India-first: regional replies and national holiday mode
            - Regional reply samples: ready-made replies in Hindi, Marathi, Tamil, Telugu, Bengali, Gujarati and Kannada ship inside the app. Add one language or all of them into Templates from Settings > Tela Flow > Automation > Templates > Samples, then edit them like any template. Nothing is sent until you send it.
            - National holiday mode (opt-in): silence all message notifications on India's fixed national holidays - Republic Day (26 Jan), Independence Day (15 Aug) and Gandhi Jayanti (2 Oct). Trusted senders still alert and SMS are always saved. Only fixed-date national holidays are used; movable festivals are never guessed.
            - Roadmap correction: the guided reporting links (SMS to 1909 Chakshu, call 1930, cybercrime.gov.in) already shipped back in v2.0.0-alpha07; earlier 3.1 notes wrongly listed them as planned.
            - Still planned, not shipped: full UI localisation into regional languages, incoming MMS retrieval, on-device translation, duress PIN, contact-card notes and notification grouping.
        """.trimIndent(),
        "3.1.0-alpha07" to """
            Shield and Ledger incremental
            - Spending trends: month-by-month money in and out from parsed SMS, with the change versus last month and a three-month average. On-device only.
            - Budget alerts: opt-in notification when a category budget crosses 80% or 100% of its monthly limit. One alert per category per state per month; amounts come from your own SMS.
            - Ledger corrections: tap a transaction to set its category or mark it as not a transaction. Corrections change only how the message appears in Tela Ledger - the original SMS is untouched - and every correction can be undone from a corrections card.
            - Budgets, recurring charges, bills, refunds and unusual spends now respect your corrections, because they all read the corrected ledger.
            - Still planned, not shipped: per-category Shield sensitivity tuning, notification grouping, settings search, incoming MMS retrieval, on-device translation, duress PIN.
        """.trimIndent(),
        "3.1.0-alpha06" to """
            Notifications, platform and accessibility
            - Notification channels are split: verification codes and transaction alerts get their own channels (heads-up by default) and everything else stays in the quieter messages channel. Control each kind independently in Android's notification settings.
            - An Archive action on message notifications hides the conversation from the inbox without deleting anything, next to Mark read and Delete.
            - Launcher shortcuts: long-press the Tela icon for New message and Search messages.
            - After a reboot or app update, Tela re-arms scheduled sends, reminders, digests and scheduled backups. A reminder that came due while the phone was off posts once, like a late alarm; scheduled sends wait for the next app open.
            - Respects the system "Remove animations" accessibility setting: the launch fade and screen transitions become instant.
            - Accessibility audit: every icon-only interactive element on the main screens carries a TalkBack label; remaining empty descriptions are decorative icons beside text labels.
            - Still planned, not shipped: settings search and reorganisation, two-pane tablet layout, customisable inbox, incoming MMS retrieval, on-device translation and duress PIN.
        """.trimIndent(),
        "3.1.0-alpha05" to """
            Messaging, MMS and scheduling
            - Send up to 10 photos in one MMS: pick several in the composer, review the photo strip and remove any before sending. Each photo is compressed on this phone to fit carrier limits; nothing is dropped silently.
            - Scheduled messages can be edited before they go out: change the text, the send time or the repeat, from Settings -> Tela Flow -> Automation.
            - Recurring scheduled sends: repeat a scheduled SMS daily or weekly. The next send is queued only after the previous one succeeds; a failed send is marked Failed and never retried.
            - Scheduled sends are re-armed after a reboot or app update. Alarms stay best-effort: Doze can still delay them, and a send that came due while Tela was closed goes out when you next open the app.
            - Group picture messages are labelled: an MMS with more than one participant shows "Group picture message" and lists participants in message details.
            - MMS status stays honest: Sent or Failed only, never Delivered or Read, because carrier delivery reports are not available for MMS.
            - Non-photo attachments are refused with a clear reason: audio, vCard and location MMS parts are not supported yet.
            - Still planned, not shipped: incoming MMS retrieval from the carrier, on-device translation, duress PIN and contact notes.
        """.trimIndent(),
        "3.1.0-alpha04" to """
            Security and privacy core
            - Vault key rotation: re-encrypt every stored value and every device-bound backup under a fresh Android Keystore key, in one safe step. If anything cannot be read, nothing changes.
            - Lock on minimize and lock-when-a-notification-opens timing controls, next to the existing auto-lock delay.
            - Notification previews can now be limited per category and per conversation: default, sender only, or fully hidden. Hidden conversations also block recents and screenshot previews while open.
            - Ledger privacy lock: require your PIN or fingerprint before opening the Ledger tab.
            - Sensitive actions (backup export and import, changing or turning off the PIN, key rotation) now ask for a PIN or fingerprint re-auth when app lock is on.
            - Clipboard controls: clear copied message text after a delay, clear the clipboard when leaving Tela, and a manual "Clear clipboard now" button.
            - A "Lock Tela" action on message notifications locks Tela, clears the clipboard and cancels notifications in one tap, alongside the Quick Settings tile.
            - Failed unlock attempts are recorded locally as counts and times only, shown in Security health, and can be cleared.
            - Security health now covers backup freshness, notification previews, clipboard state, update status and failed attempts.
            - Conversation exports mask long account or card numbers in addition to OTP codes.
            - Still planned, not shipped: duress PIN, on-device translation and incoming MMS retrieval.
        """.trimIndent(),
        "3.1.0-alpha03" to """
            UI refresh pass 1
            - Inbox rows are denser: sender, time, preview, category dot, SIM chip and unread badge fit in less vertical space.
            - Contact photos from Android Contacts appear as avatars when permission is granted, with the monogram fallback when no photo exists or loading fails.
            - Messages show sticky date separators for each calendar day.
            - Tap an MMS photo to open a full-screen viewer with pinch-zoom, double-tap zoom, swipe between this conversation's photos, share and save a copy.
            - The conversation composer shows a quick-reply strip, an emoji row toggle and the photo attachment preview before sending.
            - The Messages tab in the bottom bar shows an unread count badge.
            - Videos and other non-image attachments still open in another app after confirmation; Tela does not bundle a video player.
        """.trimIndent(),
        "3.1.0-alpha02" to """
            Selection, bulk actions and safe delete
            - Deleting messages now moves them to Tela's local Trash first, with an Undo action in the snackbar.
            - Trash holds the real SMS and MMS rows until you restore them or delete them forever. Empty Trash removes those rows from Android's SMS store.
            - Long-press an inbox row for multi-select, then mark read, archive, save, tag or move whole conversations to Trash.
            - Conversation selection gains smart picks: all messages, from this sender, by category, by type (OTP, links, attachments, MMS, SMS) and by date range.
            - Delete confirmations now count SMS, MMS, attachment parts and stars before you commit.
            - Find duplicate messages in the loaded inbox and move extra copies to Trash, keeping the first copy.
            - Tag a sender with a category to override Shield's automatic label; clear the tag to return to automatic classification.
            - Auto-clean can now choose any category, including Personal, and stays off until you enable it.
        """.trimIndent(),
        "3.1.0-alpha01" to """
            Updates and release notes
            - A new-release popup shows what changed, the version and the download size, with Update, Remind me later and Skip version.
            - Automatic downloads are opt-in. When enabled they wait for Wi-Fi by default, and you can pause, resume or cancel any download.
            - One-tap install hands the downloaded update to Android's installer. Android always asks you to confirm the install.
            - "What's new" appears once after an update and is always available in Settings, even offline.
            - Choose the Stable or Early access update channel, and see the installed version and build number in Settings.
            - Update checks still run at most every 6 hours, never block the app, and never nag.
        """.trimIndent(),
    )

    /** Version name without a leading "v" or the debug "-debug" suffix. */
    fun baseVersion(version: String): String =
        version.trim().removePrefix("v").removePrefix("V").removeSuffix("-debug")

    /** Bundled notes for [version], or null when this build has none. */
    fun forVersion(version: String): String? = notesByVersion[baseVersion(version)]

    /** Versions that have bundled notes; used by tests and diagnostics. */
    val bundledVersions: Set<String> get() = notesByVersion.keys
}
