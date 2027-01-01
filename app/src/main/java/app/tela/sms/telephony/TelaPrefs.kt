package app.tela.sms.telephony

/** Shared preference names and keys used by the UI and SMS receivers. */
object TelaPrefs {
    const val NAME = "tela_prefs"
    const val KEY_ONBOARDED = "onboarded_v1"
    const val KEY_AUTO_CHECK_UPDATES = "auto_check_updates"
    const val KEY_AUTO_DOWNLOAD_UPDATES = "auto_download_updates"
    const val KEY_UPDATE_WIFI_ONLY = "update_wifi_only"
    const val KEY_UPDATE_CHANNEL = "update_channel"
    const val KEY_LAST_UPDATE_CHECK_MS = "last_update_check_ms"

    /** Release tag the user chose to skip; auto-checks stay quiet until something newer ships. */
    const val KEY_SKIPPED_UPDATE_TAG = "update_skipped_tag"

    /** Epoch millis until which the new-release popup stays quiet after "Remind me later". */
    const val KEY_UPDATE_SNOOZE_UNTIL_MS = "update_snooze_until_ms"

    /** Version name that last showed (or skipped) the bundled after-update "What's new". */
    const val KEY_LAST_SEEN_VERSION = "update_last_seen_version"
    const val KEY_SHIELD_ENABLED = "shield_enabled"
    const val KEY_HIDE_OTP_LOCK = "hide_otp_on_lock_screen"
    const val KEY_HIDE_PREVIEW = "hide_notification_content"

    // Tela Flow automation
    const val KEY_AUTO_DELETE_OTP_MINUTES = "flow_auto_delete_otp_minutes"
    const val KEY_QUIET_HOURS_ENABLED = "flow_quiet_hours_enabled"
    const val KEY_QUIET_START_HOUR = "flow_quiet_start_hour"
    const val KEY_QUIET_END_HOUR = "flow_quiet_end_hour"

    /** v3.1.0-alpha08: opt-in all-day silence on India's fixed national holidays. */
    const val KEY_QUIET_HOLIDAYS_ENABLED = "flow_quiet_holidays_enabled"

    // Flow 2.0 automation
    const val KEY_FLOW_DIGEST_ENABLED = "flow_digest_enabled"
    const val KEY_FLOW_DIGEST_HOUR = "flow_digest_hour"
    const val KEY_FLOW_LAST_DIGEST_DATE = "flow_last_digest_date"
    const val KEY_FLOW_AUTOCLEAN_PREFIX = "flow_autoclean_"

    /** Shared-preference key holding auto-clean days (0 = off) for [categoryName]. */
    fun autoCleanKey(categoryName: String): String =
        KEY_FLOW_AUTOCLEAN_PREFIX + categoryName.lowercase() + "_days"

    // App lock
    const val KEY_AUTO_LOCK_MINUTES = "app_lock_auto_minutes"
    const val KEY_LOCK_ON_MINIMIZE = "app_lock_on_minimize"
    const val KEY_LOCK_ON_NOTIFICATION_OPEN = "app_lock_on_notification_open"

    // Clipboard OTP guard (auto-clear copied one-time codes)
    const val KEY_CLIPBOARD_GUARD_ENABLED = "security_clipboard_guard_enabled"
    const val KEY_CLIPBOARD_GUARD_SECONDS = "security_clipboard_guard_seconds"
    const val KEY_CLEAR_CLIPBOARD_ON_EXIT = "security_clear_clipboard_on_exit"
    const val KEY_CLEAR_MESSAGE_CLIPBOARD = "security_clear_message_clipboard"

    /** Last successful vault key rotation, epoch millis; 0 = never. */
    const val KEY_LAST_KEY_ROTATION_MS = "security_last_key_rotation_ms"

    // v3.0 appearance
    const val KEY_DYNAMIC_COLOR = "appearance_dynamic_color"
    const val KEY_SMS_SIGNATURE_ENABLED = "messaging_sms_signature_enabled"

    // Shield 3.0 smart bundle
    const val KEY_SHIELD_SENSITIVITY = "shield_sensitivity"
    const val KEY_SHIELD_DIGEST_ENABLED = "shield_digest_enabled"
    const val KEY_SHIELD_DIGEST_LAST_WEEK = "shield_digest_last_week"

    /** Set by the Quick Settings tile, consumed on the next app resume or launch. */
    const val KEY_EMERGENCY_LOCK_PENDING = "emergency_lock_pending"

    // v3.0.0-alpha07 bundle
    /** Optional monthly count-only Ledger summary (off by default). */
    const val KEY_LEDGER_SUMMARY_ENABLED = "ledger_summary_enabled"
    const val KEY_LEDGER_SUMMARY_LAST_MONTH = "ledger_summary_last_month"

    /** v3.1.0-alpha07: optional budget threshold alerts (off by default). */
    const val KEY_LEDGER_BUDGET_ALERTS_ENABLED = "ledger_budget_alerts_enabled"

    /** Scheduled encrypted backup interval in days; 0 = off. */
    const val KEY_SCHEDULED_BACKUP_DAYS = "scheduled_backup_days"
    const val KEY_SCHEDULED_BACKUP_LAST_MS = "scheduled_backup_last_ms"
}
