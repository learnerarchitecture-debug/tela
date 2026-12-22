# Tela v2.0 — Phase 2: Flow 2.0 Automation Engine (Implementation Spec)

**Audience:** any AI model or developer implementing this feature set from scratch.
**Self-contained:** §1 gives the codebase context needed; you do not need prior conversation history.
**Target:** `app.tela.sms`, Kotlin 2.0.21, Jetpack Compose (Material 3), `minSdk 26`, JDK 17.
**Status:** implemented and shipped in **`2.0.0-alpha04`** (originally slotted as `alpha03`; see
[CHANGELOG.md](../CHANGELOG.md)). Honest limitations are listed in §9 and in the README.

---

## 0. Product rules (must not be violated)

- **On-device only.** No cloud, no network calls for automation, no telemetry. Rules, templates
  and schedules live in encrypted app storage.
- **Honesty.** Never claim an automation runs when Android could delay it (alarms are inexact).
  Label best-effort behavior in the UI and docs.
- **Privacy.** Automation must not read or act on other apps' data. Only SMS Tela is allowed to
  access (as default SMS app) plus the user's own rules/templates.
- **Default SMS app gates everything SMS-related.** If Tela is not the default SMS app or lacks
  permissions, automation that sends/deletes must no-op with a clear reason.

---

## 1. Existing codebase context (integrate with these)

| File | Role | How Phase 2 uses it |
|---|---|---|
| `telephony/FlowAutomation.kt` | OTP auto-delete via inexact `AlarmManager` + app-open catch-up (`cleanupExpiredOtps`) | Extend the same alarm pattern for scheduled send and rule triggers |
| `telephony/QuietHours.kt` | Pure `isQuiet(hour, start, end)` + `formatHour` | Reuse for per-contact DND windows |
| `telephony/DraftStore.kt` | Encrypted per-sender drafts via `SecureStore` (JSON map) | Template for an encrypted `TemplateStore` / `RuleStore` |
| `telephony/ThreadPrefs.kt` | Encrypted thread id sets (pin/mute/**secure**) via `SecureStore.putStringSet` | Add `archivedThreadIds` the same way |
| `telephony/SenderOverrides.kt` | Encrypted blocked/trusted sets + `normalizeKey(address)` | Reuse `normalizeKey` for rule sender matching |
| `telephony/ShieldLearning.kt` | Encrypted adaptive Shield profile | Pattern for persisting rule-match stats |
| `security/SecureStore.kt` | Android Keystore AES-256-GCM `getString/putString/getStringSet/remove` | **All** new automation storage goes through it |
| `telephony/TelephonyRepository.kt` | `content://sms` read/insert/send/delete, `sendSms(...)`, `deleteMessage`, `restoreConversations`, `lookupContactName`, `activeSims`, `simLabel` | Rules act through these; auto-reply uses `sendSms` |
| `telephony/SmsDeliverReceiver.kt` | `SMS_DELIVER`: inserts incoming SMS, classifies with `ShieldEngine`, notifies | **Hook point**: run the rule engine here for every incoming SMS |
| `telephony/NotificationActionReceiver.kt` | Non-exported receiver for notification quick actions | Pattern for a `FlowActionReceiver` (rule/schedule triggers) |
| `telephony/TelaPrefs.kt` | Shared-preference keys | Add automation toggles/keys here |
| `data/ShieldEngine.kt` | `classify(sender, body, isContact, adaptive)` → category | Auto-labeling reuses it |
| `ui/TelaViewModel.kt` | Single `AndroidViewModel` state holder | Expose rules/templates/schedules + actions |
| `ui/settings/SettingsScreen.kt` | Settings cards + dialogs (has `FlowSection`, `SecuritySection`, dialogs) | Add "Automation" section + rule/template editors |
| `ui/chat/ConversationScreen.kt` | Composer, delivery ticks, pin/mute/secure menu | Add "insert template", per-contact DND indicator |

**Key existing signatures to reuse (do not duplicate):**
- `TelephonyRepository.sendSms(context, address, body, existingThreadId, requestedSubscriptionId): SendReceipt`
- `TelephonyRepository.insertIncoming(context, address, body, timestamp, subscriptionId): Long`
- `SenderOverrides.normalizeKey(address: String): String`
- `ThreadPrefs.togglePin/toggleMute/toggleSecure(context, threadId): Boolean`
- `SecureStore.putString(context, key, value)` / `getString` / `putStringSet` / `getStringSet`

---

## 2. Feature set (build in this order)

1. Message templates (S)
2. Scheduled send (M)
3. Archiving (S)
4. Per-contact DND (M)
5. Auto-clean by age/category (S)
6. Auto-labeling (M)
7. Auto-reply (M)
8. User-defined rules engine — if/then (L) ← the centerpiece; build last
9. Daily digest (M)

---

## 3. Data models & storage (all encrypted via `SecureStore`)

Create `telephony/automation/` package. Store each collection as one JSON blob under a
`SecureStore` key (same approach as `DraftStore`), capped in size.

### 3.1 Message templates
```kotlin
data class MessageTemplate(val id: String, val name: String, val body: String)
// SecureStore key: "flow_templates_v1" -> JSON array [{id,name,body}]
// Cap: 100 templates.
object TemplateStore {
    fun all(context): List<MessageTemplate>
    fun save(context, template): List<MessageTemplate>   // upsert by id
    fun delete(context, id): List<MessageTemplate>
}
```

### 3.2 Scheduled messages
```kotlin
data class ScheduledMessage(
    val id: String,
    val address: String,
    val body: String,
    val sendAtEpochMs: Long,
    val subscriptionId: Int,          // -1 = default
    val status: ScheduledStatus,      // PENDING, SENT, FAILED, CANCELLED
)
enum class ScheduledStatus { PENDING, SENT, FAILED, CANCELLED }
// SecureStore key: "flow_scheduled_v1" -> JSON array. Cap: 200 (drop oldest SENT/FAILED).
object ScheduledStore {
    fun pending(context): List<ScheduledMessage>
    fun upsert(context, msg): List<ScheduledMessage>
    fun updateStatus(context, id, status)
    fun delete(context, id)
}
```

### 3.3 Archived threads
```kotlin
// ThreadPrefs extension (encrypted set of thread ids):
object ThreadPrefs { fun archivedThreadIds(context): Set<Long>; fun toggleArchive(context, threadId): Boolean; fun isArchived(context, threadId): Boolean }
// New SecureStore key: "threads_archived_v1"
```

### 3.4 Per-contact DND
```kotlin
data class ContactDnd(val addressKey: String, val startHour: Int, val endHour: Int, val enabled: Boolean)
// SecureStore key: "flow_contact_dnd_v1" -> JSON map {addressKey -> ContactDnd}
object ContactDndStore {
    fun get(context, address): ContactDnd?
    fun set(context, dnd): Unit
    fun remove(context, addressKey): Unit
    fun all(context): Map<String, ContactDnd>
}
```

### 3.5 Automation rules (the engine)
```kotlin
data class AutomationRule(
    val id: String,
    val name: String,
    val enabled: Boolean,
    val trigger: RuleTrigger,
    val actions: List<RuleAction>,
    val cooldownMinutes: Int = 0,     // 0 = every match; else min gap between firings for same sender
    val lastFiredEpochMs: Long = 0,
)
data class RuleTrigger(
    val senderContains: String = "",   // matched against normalizeKey(sender) OR raw sender OR contact name
    val senderIsHeader: Boolean? = null, // true = DLT-style header, false = phone number, null = any
    val bodyContainsAny: List<String> = emptyList(),
    val bodyContainsAll: List<String> = emptyList(),
    val bodyRegex: String = "",        // optional; compiled defensively, ignore if invalid
    val category: String? = null,      // TelaCategory name from ShieldEngine.classify, null = any
    val isContact: Boolean? = null,
)
sealed class RuleAction {
    data class SetCategory(val category: String) : RuleAction()      // re-label thread
    data class Archive(val archive: Boolean) : RuleAction()
    data class Mute(val mute: Boolean) : RuleAction()
    data class BlockSender(val block: Boolean) : RuleAction()
    data class TrustSender(val trust: Boolean) : RuleAction()
    data class Notify(val title: String, val bodyPreview: Boolean) : RuleAction()
    data class AutoReply(val templateId: String? = null, val literalText: String = "") : RuleAction()
    data class DeleteMessage(val delete: Boolean) : RuleAction()
}
// SecureStore key: "flow_rules_v1" -> JSON array. Cap: 50 rules.
object RuleStore {
    fun all(context): List<AutomationRule>
    fun enabled(context): List<AutomationRule>
    fun upsert(context, rule): List<AutomationRule>
    fun delete(context, id)
    fun setEnabled(context, id, enabled)
    fun markFired(context, id, epochMs)
}
```
**JSON encoding:** follow `DraftStore.encode/decode` style — a single `JSONObject`/`JSONArray`,
`runCatching { }.getOrDefault(empty)` on decode, never crash on corrupt data.

---

## 4. Feature specs

### 4.1 Message templates
- **Storage:** `TemplateStore` (§3.1).
- **UI:** In `ConversationScreen` composer, a "templates" icon opens a bottom sheet listing
  templates; tapping inserts the body into the draft (append or replace — choose append with a
  space). In Settings → Automation, a "Templates" card to add/edit/delete (name + body).
- **ViewModel:** `templates(): List<MessageTemplate>`, `saveTemplate(name, body)`,
  `deleteTemplate(id)`.
- **Edge cases:** empty body not allowed; name defaults to first 20 chars of body; cap 100
  (reject with a snackbar when full).

### 4.2 Scheduled send
- **Flow:** Composer "send later" → pick date/time → create `ScheduledMessage(PENDING)` in
  `ScheduledStore` → schedule an inexact alarm via `FlowAutomation.scheduleMessageSend(...)`.
- **Alarm:** reuse the `PendingIntent` → `FlowActionReceiver` (new non-exported receiver) pattern
  from `OtpCleanupReceiver`. Action `app.tela.sms.action.FLOW_TICK`. Request code derived from
  the scheduled id hash. Use `AlarmManager.setAndAllowWhileIdle(RTC_WAKEUP, sendAt, pi)`.
- **On fire (`FlowActionReceiver`):** load the `ScheduledMessage`; if still PENDING and not
  cancelled and `sendAt <= now + 60s`, send via `TelephonyRepository.sendSms(...)`; set status
  SENT/FAILED; `TelephonyEvents.notifyChanged()`. If the message is in the future (alarm drifted),
  reschedule.
- **Catch-up:** on app resume (`TelaViewModel.onAppResume`), call
  `FlowAutomation.deliverDueScheduled(context)` to send anything PENDING whose `sendAt` passed
  while the app was closed (alarms can be delayed by Doze/reboot — be honest about this).
- **UI:** Settings → Automation → "Scheduled messages" list with cancel; a badge/count in the
  composer when a message is scheduled.
- **ViewModel:** `scheduleMessage(address, body, atEpochMs, subscriptionId)`,
  `cancelScheduled(id)`, `scheduledMessages()`.
- **Edge cases:** cannot schedule if not default SMS app (disable with reason); past times clamp
  to "send on next resume"; cap 200; double-fire guard via status transition to SENT.

### 4.3 Archiving
- **Storage:** `ThreadPrefs.archivedThreadIds` (§3.3).
- **Behavior:** archived threads are hidden from the main inbox list (add an "Archived" filter
  chip in `InboxScreen` to view them). Archiving does NOT delete SMS. Unarchive restores.
- **UI:** conversation menu → "Archive conversation"; inbox filter chip "Archived".
- **ViewModel:** `toggleArchiveConversation(id)`, `archivedThreadIds` state; `InboxScreen`
  filters `viewModel.conversations` to exclude archived unless the Archived filter is active.
- **Edge cases:** draft (threadId == null) conversations cannot be archived (notice, like pin).

### 4.4 Per-contact DND
- **Storage:** `ContactDndStore` (§3.4).
- **Behavior:** in `SmsDeliverReceiver`, after the global `QuietHours` check, also check
  `ContactDndStore.get(context, address)`; if that contact's window is active, suppress the
  notification (still save the SMS). Trusted senders bypass (consistent with global quiet hours).
- **UI:** conversation menu → "Silence this contact" → set a window (reuse `HourStepperRow`
  pattern from SettingsScreen `FlowSection`). Shows a small "muted clock" badge in the inbox row.
- **Edge cases:** reuse `QuietHours.isQuiet` for overnight ranges; disabled contact DND = no-op.

### 4.5 Auto-clean by age/category
- **Behavior:** extend the existing OTP auto-delete concept. A Settings control
  "Auto-delete <category> older than <N days>" (categories: OTP, Transactions, Promotions, Spam).
  Implement via a new `TelephonyRepository.deleteIncomingOlderThan(context, categories, beforeMs)`
  (reuse the query+classify loop already in `deleteIncomingByCategory`, add a `date <=` filter).
- **Trigger:** run on app resume (like `cleanupExpiredOtps`) and optionally after each incoming
  SMS. Store the setting in `TelaPrefs` (`flow_autoclean_<category>_days`, 0 = off).
- **UI:** Settings → Automation → "Auto-clean" card with per-category day chips (Off/7/30/90).
- **Edge cases:** never auto-delete Personal; require Shield enabled for category classification
  except OTP (mirror `deleteIncomingByCategory` logic); honest "best-effort" note.

### 4.6 Auto-labeling
- **Behavior:** when a rule (or a setting) says "categorize incoming SMS," run
  `ShieldEngine.classify(...)` (already done at insert/notify) and additionally apply a user
  default category mapping if the user set one. Keep it simple: auto-labeling = trust the
  existing Shield category; the *new* part is letting a **rule** override the stored category via
  `RuleAction.SetCategory`.
- **Storage of overrides:** when a rule sets a category, update the thread's dominant category in
  the in-memory `Conversation` and (optionally) a `SecureStore` map `flow_category_overrides_v1`
  {threadId -> category} so the inbox shows the overridden label until the thread changes.
- **Edge cases:** overrides are advisory (Shield still flags fraud); never downgrade a FRAUD
  category via a rule (safety).

### 4.7 Auto-reply
- **Behavior:** a `RuleAction.AutoReply` sends a reply to the sender via
  `TelephonyRepository.sendSms(...)` using either a template body or literal text.
- **Safety rails (important):**
  - Default **OFF**; the user must explicitly enable auto-reply per rule.
  - **Rate limit:** at most one auto-reply per sender per `cooldownMinutes` (default 60) to avoid
    loops/spam. Track via `RuleStore.markFired`.
  - **Loop guard:** never auto-reply to known auto-reply/machine senders if detectable (e.g.,
    body contains "STOP", "auto-reply", "do not reply"); and never auto-reply to a sender who is
    blocked.
  - Require default-SMS-app + SEND_SMS; otherwise skip silently and log a local notice.
- **UI:** rule editor has an "Auto-reply" toggle + template/text picker + cooldown field, with a
  visible warning about loops/carrier charges.
- **Edge cases:** multipart replies allowed (SmsManager handles); failed replies set rule
  `lastFired` but do not retry forever.

### 4.8 Rules engine — if/then (centerpiece)
- **Evaluation point:** in `SmsDeliverReceiver`, after inserting the incoming SMS and computing
  the Shield `category`, call a new `FlowEngine.onIncomingSms(context, address, body, category,
  isContact, subscriptionId)`.
- **`FlowEngine` (new, `telephony/automation/FlowEngine.kt`):**
  ```kotlin
  object FlowEngine {
      fun onIncomingSms(context, address, body, category, isContact, subscriptionId) {
          if (!TelephonyPermissions.hasCoreSmsPermissions(context)) return
          val rules = RuleStore.enabled(context)
          for (rule in rules) {
              if (!matches(rule.trigger, address, body, category, isContact)) continue
              if (!withinCooldown(rule)) continue
              applyActions(context, rule, address, body, category, subscriptionId)
              RuleStore.markFired(context, rule.id, System.currentTimeMillis())
          }
      }
      private fun matches(t: RuleTrigger, address, body, category, isContact): Boolean { ... }
      private fun withinCooldown(r: AutomationRule): Boolean { ... }
      private fun applyActions(...) { /* dispatch each RuleAction */ }
  }
  ```
- **`matches`:** all non-empty trigger fields must pass (AND). `senderContains` matches if it is a
  substring of the raw sender, OR equals `SenderOverrides.normalizeKey(address)`, OR matches the
  contact name (`TelephonyRepository.lookupContactName`). `bodyContainsAny/All` are case-insensitive
  substring checks. `bodyRegex` compiled with `runCatching { Regex(it, IGNORE_CASE) }`, invalid =
  ignored. `senderIsHeader` uses `ShieldEngine.isLikelyHeader`. `category` compares to the
  computed `TelaCategory.name`.
- **`applyActions`:** map each `RuleAction` to the existing repository/ThreadPrefs/SenderOverrides
  calls (`SetCategory` → category override; `Archive`/`Mute` → ThreadPrefs; `BlockSender`/
  `TrustSender` → SenderOverrides + ShieldLearning feedback; `Notify` → NotificationHelper;
  `AutoReply` → §4.7 with rails; `DeleteMessage` → TelephonyRepository.deleteMessage).
- **Threading:** `FlowEngine.onIncomingSms` runs on the receiver's thread (background). All store
  access is `@Synchronized`/`SecureStore` (already thread-safe). UI refresh via
  `TelephonyEvents.notifyChanged()`.
- **UI (rule editor):** Settings → Automation → "Rules" card → "New rule". Editor: name, enabled
  switch, trigger fields (sender contains, header toggle, body contains any/all, regex, category,
  is-contact), action list (add/remove actions), cooldown. Save → `RuleStore.upsert`.
- **Edge cases:** rule cap 50; invalid regex ignored; a rule that blocks the sender should not then
  auto-reply; ordering = list order; cooldown per-rule.

### 4.9 Daily digest
- **Behavior:** an inexact daily alarm (or on-first-resume-after-6pm logic) posts a single
  notification summarizing unread/important counts: "N unread • M flagged by Shield • K OTPs
  waiting." Tapping opens the inbox.
- **Implementation:** `FlowAutomation.scheduleDailyDigest(context, hour)` → `FlowActionReceiver`
  action `app.tela.sms.action.FLOW_DIGEST` → `NotificationHelper.notifyDigest(...)`. Catch-up on
  resume if the digest hour passed and no digest posted today (track last digest date in
  `TelaPrefs`).
- **UI:** Settings → Automation → "Daily digest" toggle + hour stepper (reuse `HourStepperRow`).
- **Edge cases:** skip if zero unread/flagged; respect notification permission; do not include
  message bodies if hide-preview is on (count only).

---

## 5. New receivers & manifest

- `telephony/automation/FlowActionReceiver.kt` (non-exported) handles:
  - `ACTION_FLOW_TICK` (scheduled send fire),
  - `ACTION_FLOW_DIGEST` (daily digest),
  - `ACTION_FLOW_REVIEW` (app-open catch-up is handled in the ViewModel, not a receiver).
- Register in `AndroidManifest.xml` with `android:exported="false"` (mirror
  `OtpCleanupReceiver`/`NotificationActionReceiver`).
- Add `TelaPrefs` keys: `flow_digest_enabled`, `flow_digest_hour`, `flow_autoclean_<cat>_days`.

---

## 6. ViewModel surface (add to `TelaViewModel`)

```kotlin
// Templates
fun templates(): List<MessageTemplate>
fun saveTemplate(name: String, body: String)
fun deleteTemplate(id: String)
// Scheduled
fun scheduleMessage(address: String, body: String, atEpochMs: Long, subId: Int): String?
fun cancelScheduled(id: String)
fun scheduledMessages(): List<ScheduledMessage>
// Archive
var archivedThreadIds: Set<Long> (state)
fun toggleArchiveConversation(id: String)
// Contact DND
fun contactDnd(address: String): ContactDnd?
fun setContactDnd(address: String, dnd: ContactDnd?)
// Rules
fun rules(): List<AutomationRule>
fun saveRule(rule: AutomationRule)
fun deleteRule(id: String)
fun setRuleEnabled(id: String, enabled: Boolean)
// Auto-clean / digest
fun updateAutoCleanDays(category: TelaCategory, days: Int)
fun updateDigest(enabled: Boolean, hour: Int)
```
Expose enough for the UI to recompose; keep heavy work on `Dispatchers.IO`.

---

## 7. Acceptance criteria (Phase 2 done when…)

1. A saved template appears in the composer sheet and inserts into the draft.
2. A scheduled message fires at the chosen time while the app is open, and is delivered on next
   resume if it fell due while closed; status updates to SENT/FAILED; cancel works.
3. Archiving hides a thread from the main list; the Archived filter shows it; SMS is not deleted.
4. Per-contact DND silences notifications for that contact's window; trusted senders still alert.
5. Auto-clean removes only the chosen category older than N days; Personal is never removed.
6. A rule with a body-keyword trigger fires the chosen actions on a real incoming SMS; cooldown
   prevents rapid re-fire; disabling the rule stops it.
7. Auto-reply is off by default, respects cooldown + loop guards, and requires default-SMS role.
8. Daily digest posts a count-only summary and respects hide-preview.
9. All automation storage is encrypted (`SecureStore`); clearing app data removes it.
10. `testDebugUnitTest`, `lintDebug`, `assembleDebug` pass; new pure logic has unit tests.

---

## 8. Testing plan

- **Pure/unit (JVM):** `RuleTrigger.matches` (sender/body/regex/category/contact), cooldown math,
  JSON encode/decode round-trips for `TemplateStore`/`ScheduledStore`/`RuleStore`/`ContactDndStore`
  (use the `org.json` test dependency already present), archive set parsing.
- **Instrumented/manual (device):** scheduled send across app-kill; rule firing on a real incoming
  SMS; auto-reply loop guard; digest timing; archive filter.
- **Regression:** SMS read/send/receive unchanged; Clean Slate still deletes; auto-clean never
  touches Personal.

---

## 9. Honest limitations to document in-app and in README

- Alarms are **inexact**; Doze and reboot can delay scheduled sends/OTP cleanup. Catch-up runs on
  app resume, so delivery may be late but not lost (while the app is installed).
- Auto-reply can incur carrier charges and can loop with other auto-responders; it is off by
  default and rate-limited.
- Rules act only on SMS Tela receives as the default app; they cannot act on other apps' data.
- No cloud sync of rules/templates (by design).
