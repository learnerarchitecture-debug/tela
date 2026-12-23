# Testing Tela

The project has JVM unit tests, Android lint and a manual device checklist. No Android
device or emulator is assumed by CI.

## Automated checks

```powershell
$env:JAVA_HOME = "<path-to-jdk-17>"
$env:ANDROID_HOME = "<path-to-android-sdk>"

.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

What is covered:

- **ShieldEngineTest** — fraud, OTP, delivery codes, bank alerts, spam, promotions,
  personal messages and DLT-style header detection.
- **AdaptiveShieldTest** — adaptive-profile encode/decode round-trips, feedback-driven
  sender/token weight changes, hard-fraud signals overriding learned trust, and
  classification shifts from Trust/Block feedback.
- **IndiaSignalsTest** — link-risk analysis (shortened, raw IP, punycode, risky TLD,
  HTTP, APK), DLT header parsing with brand hints, SMS encoder math (GSM-7 vs Unicode,
  multipart boundaries) and quiet-hours ranges.
- **LinkShieldTest** — offline link checker verdicts: phishing (shortener + KYC, raw IP,
  punycode, brand impersonation, `.apk`/`.exe`, `@` disguise), spam (shortener, risky TLD,
  promo/prize wording), genuine links (clean HTTPS, HTTP caution, official domains,
  subdomains and listed official short links), brand-substring false-positive guard and
  `LinkDetector` integration.
- **SecurityHelpersTest** — PIN hashing/verification, backup passphrase crypto
  (round-trip, wrong passphrase, tamper detection), backup format v2 + legacy decode,
  backup envelope parsing, draft/thread-preference helpers.
- **UpdateManagerTest** — semantic version ordering (including pre-releases, numeric
  identifiers, debug suffix and build metadata), APK channel selection, JSON parsing
  (including JSON `null` digest handling), compatibility notes, highest-release
  selection and debug-file-name detection.
- **TelephonyHelpersTest** — sender-key normalization for Indian numbers and sender
  headers, message/thread/date formatting, and multipart Sending/Sent/Delivered/Failed
  delivery-state transitions.
- **ShieldV3Test** — sender verification (bank/gov claim from a non-matching sender),
  coordinated-scam-wave grouping and fingerprint normalization, duplicate-sender detection,
  and scam-education card lookup.
- **LedgerV3Test** — merchant normalization/grouping, recurring-charge detection, unusual-spend
  flagging, CSV export escaping, and budget JSON round-trips + progress/over-budget math.
- **FlowV3Test** — rule time-window matching (including midnight wrap), rule-pack import
  defaults to disabled, encrypted rule/template transfer round-trips, and sender-reputation
  codec round-trips + labels.
- **lintDebug** — manifest, resource, permission/API-level and accessibility lint checks.
  The current build has zero lint errors; remaining warnings are the oversized splash
  vector, "newer dependency available" notices and similar advisories.

CI runs the same three commands on every push to `main` and every pull request.

## Manual device checklist

Install either a release-signed APK (needed for the full updater flow) or a debug APK
(`app\build\outputs\apk\debug\app-debug.apk`). Real SMS testing needs an active SIM and
cellular network; ideally test on a second device or with a trusted number you control.

> Debug builds use `app.tela.sms.debug`, so they can sit beside a release install, but
> they cannot update a production-signed release in place. Clean Slate **permanently
> deletes real messages** from the Telephony provider — test on a device you can afford
> to clean, and back up first if needed (backups are encrypted `.tela` files in
> app-private storage).

### Google Play Protect blocks the sideloaded APK

Play Protect blocks installing APKs from outside the Play Store that request SMS
permissions (`READ_SMS`, `RECEIVE_SMS`, `SEND_SMS`), even though Tela only uses them
after you grant access and make it the default SMS app. This is a Play Protect policy
block on sensitive permissions, not a build or signature error.

Options when Play Protect shows **"App blocked to protect your device"**:

1. Temporarily turn off **Play Store → profile icon → Play Protect → ⚙ → Scan apps with
   Play Protect**, install the APK again, then (optionally) turn scanning back on.
   On Xiaomi/Redmi POCO devices also check **Security → ⚙** for install/virus scanning.
2. Install over USB with `adb install -r <apk>` from `platform-tools` (allow USB
   debugging on the phone first).
3. If your phone offers **More details → Install anyway**, use it.

Release-signed APKs still request SMS permissions and may be flagged the same way when
sideloaded. Downloading from the Play Store or installing via `adb` avoids the
sideload dialog.

### Launch and onboarding

- [ ] Cold launch shows the branded splash and 2.6 s Compose launch animation, then
      reveals onboarding on first run.
- [ ] Onboarding has three pages; the last page contains the exact credit
      "Developed by Ayush Gupta."
- [ ] Finishing onboarding opens the inbox; without SMS setup the setup card is shown
      and the subtitle says SMS setup is needed.
- [ ] Light, dark and system themes all render readable text and status-bar icons.

### Default SMS role and permissions

- [ ] Tapping **Set Tela as default SMS app** opens the system default-SMS dialog
      (Android 10+: `RoleManager`; Android 8–9: `ACTION_CHANGE_DEFAULT`).
- [ ] After confirming, Settings shows Default SMS app = Active. If Tela is not chosen,
      the setup card remains.
- [ ] Tapping **Allow SMS permissions** requests SMS permissions plus optional contacts,
      phone state and (Android 13+) notifications. Denying core SMS permissions keeps the
      setup card visible; denying contacts/notifications still lets SMS work (contact
      names/notifications simply stay absent).
- [ ] Revoking the default-SMS role or SMS permissions in Android Settings and returning
      to Tela shows the setup card again and blocks reading/sending.
- [ ] With setup complete, the inbox loads existing SMS from the SIM/provider instead of
      sample conversations.

### Real inbox, sending and Shield

- [ ] Existing conversations appear with correct sender names/numbers, latest message
      preview, time and SIM label (dual-SIM labels appear once phone-state permission is
      allowed).
- [ ] Unread messages show badges; opening a thread clears unread state in Tela and
      marks the provider row read.
- [ ] Search and filter chips narrow the real list; empty/filter states are readable.
- [ ] **New message**: entering a number opens a thread with a prefilled draft if given;
      sending from the composer creates an outgoing SMS bubble.
- [ ] Sending to another phone delivers a real SMS; multipart (long) messages arrive
      complete. Under the outgoing bubble the status moves **Sending… → Sent · awaiting
      delivery report → Delivered · time** where the carrier returns delivery reports. If the
      carrier reports a failure it shows **Not delivered** with a reason and **Resend**.
- [ ] Delivery status survives closing the app, swiping it from recents, and rebooting the
      phone; deleting a message removes its status. Delivery records are stored encrypted
      (`SecureStore`, key `delivery_reports_v1`), never as plaintext preferences.
- [ ] Airplane mode / radio-off send failure shows **Not sent** with a plain-English reason
      and **Retry**; retrying sends a fresh message.
- [ ] **Read receipts:** no outgoing bubble ever claims "Read" — standard SMS has no read
      receipt, so only Sent / Delivered / Not delivered are shown.
- [ ] Sending is blocked with a clear notice while Tela lacks default-SMS role or core
      permissions, and the draft stays in the composer.
- [ ] **Incoming SMS** (from another phone) arrives in the right thread, updates unread
      state, and posts a notification when notification permission is granted.
- [ ] Notification tap opens the correct thread; hide-preview and OTP lock-screen
      masking settings take effect on new incoming messages (OTP notification shows
      "New verification code" on the lock screen when masking is on).
- [ ] A blocked sender's thread is hidden/deleted; new SMS from that sender is not saved
      to the inbox.
- [ ] A flagged spam/fraud thread shows the plain-language safety banner; **Trust
      sender** clears spam/fraud flags for that sender, and **Block** removes the thread.
- [ ] `sms:+91...?body=...` links and shared text open Tela's composer; quick reply from
      the system notification/dialer sends through Tela.
- [ ] Attachment tap explains that MMS is not supported; an incoming MMS triggers only
      the honest MMS-not-supported notification (no download).

### Tela Shield link checker (`2.0.0-alpha06`)

Send these samples to Tela from another phone or a test number and confirm:

- [ ] An incoming link card shows the compact **Tela Shield: …** verdict, and tapping
      either the card or the underlined link in the bubble opens the warning dialog
      instead of the browser.
- [ ] `Update KYC now: http://bit.ly/kyc-update-24x7` shows **Phishing warning / Likely
      phishing** with reasons (shortened link, unencrypted link, KYC wording) and **Stay
      safe** / **Open anyway**. **Stay safe** closes the dialog without opening the browser;
      **Open anyway** opens the browser.
- [ ] `Offer at https://mega-deal.xyz/today` shows **Spam warning / Looks like spam** with
      **Cancel** / **Open anyway**.
- [ ] `Read more at https://example.com/help` shows **Link looks genuine / Looks genuine**
      with the offline disclaimer and **Cancel** / **Open link**; **Open link** opens the
      browser.
- [ ] A real official domain such as `https://sbi.co.in/...` or
      `https://www.hdfcbank.com/...` shows **Looks genuine** with the "Official … domain"
      reason even if the message contains KYC wording. A listed official short link (for
      example `https://amzn.to/...`) is also recognised as official.
- [ ] Links in messages you sent yourself open in the browser directly with no warning.
- [ ] With airplane mode / no network, the check still works and the dialog says it was
      checked offline without opening the website.
- [ ] **Honesty:** a genuine verdict never claims the site is guaranteed safe, and no link
      tap in an incoming message fetches or opens the URL before the user confirms.

### Shield tab, adaptive learning and Settings

- [ ] Shield tab shows category counts, flagged threads, reporting guidance
      (1930, cybercrime.gov.in, Chakshu / Sanchar Saathi) and a "Report SMS to 1909"
      action.
- [ ] Shield tab shows adaptive-learning stats (trusted / blocked / replied senders,
      learned word weights). Trust a sender, then confirm the stats update.
- [ ] **Reset learned behaviour** clears the adaptive profile and refreshes counts.
- [ ] Settings cards render without clipping in light and dark themes.
- [ ] Developer credit reads exactly "Developed by Ayush Gupta."
- [ ] Theme chips switch the app theme; Shield and notification toggles persist across
      relaunch (Shield scanning changes classification after refresh).

### App lock and sender management

- [ ] **Enable app lock:** choose a 4–6 digit PIN, confirm it, and relaunch — Tela shows
      the lock screen and hides the inbox until unlocked.
- [ ] Wrong PIN shows remaining attempts; 5 wrong attempts trigger a 30-second lockout.
- [ ] **Device screen lock** (when the phone has one) unlocks via Android's credential UI.
- [ ] Screenshots and the recents preview are blocked while app lock is enabled.
- [ ] **Auto-lock:** set Instant / 1 / 5 / 15 min, background the app, return after the
      delay, and confirm it relocks.
- [ ] **Change PIN** verifies the current PIN; **Turn off** verifies the current PIN.
- [ ] **Manage senders:** blocked senders can be unblocked and trusted senders removed;
      counts update and the inbox refreshes.

### Tela Flow

- [ ] **Encrypted drafts:** type a draft, leave the thread, reopen it — the draft is
      restored (stored encrypted, debounced).
- [ ] **OTP auto-delete:** set 5/15/30/60 min, receive an OTP, and confirm it is removed
      from the inbox after the interval (alarms can be delayed by Doze; reopening Tela
      also sweeps expired OTPs).
- [ ] **Quiet hours:** enable and set start/end hours; notifications are silenced in
      range (messages still saved) and trusted senders still alert.
- [ ] **Pin / mute:** from the conversation menu, pin and mute a thread; pinned threads
      sort first and muted threads stay silent.
- [ ] **Retry:** a failed send shows "Not sent • Retry"; tapping it resends.
- [ ] **Parts counter:** long messages show encoding, character count and SMS parts in the
      composer.

### MMS read/view (`2.0.0-alpha07`)

- [ ] An incoming MMS (picture/group message already stored by the provider) appears in
      its thread with an "MMS" preview and MMS icon on the inbox row.
- [ ] Image parts decode and render locally inside the conversation bubble.
- [ ] Non-image parts (video/audio/document) show a label and an "Open MMS attachment?"
      dialog; tapping Open copies the part to the app cache and offers another app via
      FileProvider.
- [ ] The composer **Attach** button still shows "MMS attachments are not supported yet"
      — MMS send is not implemented.
- [ ] An honest WAP-push MMS notification still posts (MmsWapPushReceiver).

### Per-contact default SIM (`2.0.0-alpha07`)

- [ ] Opening the contact card from a conversation shows active SIMs with radio buttons.
- [ ] Choosing a SIM sets it as the default for new messages to that contact; sending uses
      that SIM.
- [ ] Clearing the choice makes the contact fall back to the thread/default SIM again.

### Tela Ledger (`2.0.0-alpha07`)

- [ ] Opening the Ledger tab shows a month summary with money in / money out totals and a
      transaction count.
- [ ] Bank/UPI/card/ATM messages are parsed into transactions with merchant titles,
      categories and amounts.
- [ ] OTPs, failed transactions, payment requests and reversals are ignored (not parsed).
- [ ] Nothing connects to a bank, starts a payment or moves money.

### Fraud reporting (`2.0.0-alpha07`)

- [ ] From a fraud-flagged conversation, **Report fraud** prepares a report summary and
      offers: Copy report, Open SMS to 1909, Call 1930, cybercrime.gov.in.
- [ ] Each action opens the corresponding system app; Tela never sends the SMS, places
      the call or submits the web form itself.
- [ ] Shield tab reporting guidance links 1930 / cybercrime.gov.in / Chakshu.

### Flow history + emergency lock (`2.0.0-alpha07`)

- [ ] Settings → Automation → Flow history toggles on/off; when on, fired rules appear
      with rule name, sender and action summary.
- [ ] Rule simulator in the rule editor shows whether a rule would fire for an example
      message.
- [ ] **Emergency lock** (visible when app lock is on) locks Tela immediately, closes the
      open conversation and clears the clipboard.

### Clean Slate

- [ ] Clean Slate: deleting all conversations requires typing `DELETE`; cancel does
      nothing; backup-first writes an encrypted `.tela` file to app-private storage and
      reports its name; turning backup off deletes without a backup.
- [ ] Optional **passphrase** protection encrypts the backup with PBKDF2 + AES-256-GCM;
      restoring a passphrase-protected backup prompts for the passphrase and rejects a
      wrong one.
- [ ] **Restore latest backup** re-imports messages, skipping duplicates already in the
      inbox.
- [ ] Selective scopes (**Delete OTP messages**, **Delete spam & promotions**) remove only
      the matching categories and leave the rest intact.
- [ ] Deletion is permanent in the Telephony provider (check another SMS app or the
      system's SMS store after restoring Tela's role); there is no undo.
- [ ] With backup-first on and storage unavailable/failing, nothing is deleted and an
      error is shown.
- [ ] Reset app clears onboarding/settings/overrides and returns to onboarding; system
      role assignment is controlled by Android and may remain set.
- [ ] Legacy plain `.json` backups from older builds are removed on upgrade.

### Updates

Prerequisite: a release must exist on the project's release channel.

- [ ] **No releases:** with an empty Releases page, **Check for updates** shows a
      friendly "no updates have been published yet" message rather than an error.
- [ ] **Manual check:** with an older installed version, **Check for updates** finds the
      newest non-draft release (including pre-releases).
- [ ] **Debug build:** the release card appears, explains that this debug build cannot
      install the production-signed APK because the package/signing key differs, and
      offers **View release page** instead of an install button.
- [ ] **Release build, automatic updates on:** on app launch after onboarding, the
      update checks and downloads automatically over HTTPS, ending at **Ready to
      install**.
- [ ] **Periodic recheck:** with the app left open/backgrounded for more than 6 hours and
      unlocked, resuming checks the channel again automatically.
- [ ] **Install permission:** tapping **Install update** opens the system "install
      unknown apps" screen when needed, then Android's package installer.
- [ ] **Confirmation:** Android asks for confirmation; cancelling leaves the installed
      version unchanged and Tela still offers **Install update**.
- [ ] **Install succeeds:** confirming updates the app in place; Settings shows the new
      version and a subsequent check reports up to date.
- [ ] **Offline:** with network disabled, a manual check shows a readable error and
      **Try again**; an automatic launch check leaves the updater idle.
- [ ] **Storage:** downloaded APKs live under app-private `files/updates/`; no other app
      data is exposed by the FileProvider.
- [ ] **Wording:** the update card never names the hosting platform (uses "signed update
      channel" and "View release page").

### Regression checks

- [ ] `testDebugUnitTest`, `lintDebug` and `assembleDebug` pass locally.
- [ ] The release workflow successfully produces `tela-<tag>-release.apk` for a test tag
      (see [RELEASING.md](RELEASING.md)).
- [ ] README and in-app copy do not claim MMS support, a trained ML model or backup
      export/import that is not implemented yet, and do describe the encryption, app
      lock and adaptive Shield that are implemented.
