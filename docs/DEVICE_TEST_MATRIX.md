# Tela 3.1.0 device test matrix

> **Honest status:** the 3.1.0 build environment has no attached emulator or device, so
> nothing in this matrix was executed on real hardware for the 3.1.0 build. Everything
> marked "unit tested" is covered by the 384 JVM unit tests; everything else needs a
> real phone (and for carrier items, a real SIM with an active MMS plan). This matrix is
> the checklist to run on a device before and after updating.

How to use: install the release APK, set Tela as the default SMS app, and walk the rows.
Mark each row pass/fail on your device. Carrier behaviour (MMS upload, delivery
reports, group MMS) varies by operator — record your carrier and result.

## 1. SMS core (real carrier)

| # | Step | Expected | Unit tested |
| --- | --- | --- | --- |
| 1.1 | Set Tela as default SMS app from the setup card | Role granted, inbox loads | - |
| 1.2 | Send a short SMS to a real number | Optimistic bubble -> Sending -> Sent (or Delivered with carrier report) | state machine + reason mapping |
| 1.3 | Send a long (>160 char) SMS | Correct GSM-7/Unicode part counter; recipient gets all parts | SmsEncoder |
| 1.4 | Receive an SMS from another phone | Message appears, notification posts, unread badge updates | - |
| 1.5 | Turn off delivery reports (airplane mode mid-send) | Bubble shows Not sent with reason; Retry works | - |
| 1.6 | Dual-SIM device: send from each SIM | Correct SIM label on the bubble and in sent items | - |

## 2. MMS

| # | Step | Expected | Unit tested |
| --- | --- | --- | --- |
| 2.1 | Send 1 photo MMS | Recipient receives it; bubble shows Sent (never Delivered/Read) | PDU composition |
| 2.2 | Send 10 photos MMS | All photos arrive; composer counts 10 photos | count cap + multi-part PDU |
| 2.3 | Try to add an 11th photo | Composer stops at the limit; no crash | rejectionForCount |
| 2.4 | Send a large photo | Compressed on-device to fit; if it cannot fit, plain-English failure | compression ladder |
| 2.5 | Receive an MMS from another phone | Honest "cannot download from carrier" notification; thread shows MMS stored on the phone if the system stores it | - |
| 2.6 | Group MMS (multi-participant) from a real group | Bubble labelled "Group picture message"; details list participants | isGroupMms detection |
| 2.7 | Failed MMS -> Retry | Rebuilt from stored parts, no duplicate bubble | - |

## 3. Notifications

| # | Step | Expected | Unit tested |
| --- | --- | --- | --- |
| 3.1 | Receive an OTP SMS | OTP channel notification with Copy OTP action; code copied on tap | routing |
| 3.2 | Receive a bank/transaction SMS | Transactions channel notification | routing |
| 3.3 | Receive a personal SMS | Quieter messages channel; Reply action for numeric senders | InlineReplyPolicy |
| 3.4 | Silencing the OTP channel in Android settings | OTP alerts stop; other channels unaffected | - |
| 3.5 | Archive action on a notification | Conversation disappears from inbox; SMS untouched | - |
| 3.6 | Hidden-preview conversation notification | Lock screen shows only "Tela / New message" | PreviewPolicy |
| 3.7 | "Lock Tela" notification action (lock on) | Tela locks, clipboard cleared, notifications cancelled | - |

## 4. Scheduling and Flow

| # | Step | Expected | Unit tested |
| --- | --- | --- | --- |
| 4.1 | Schedule an SMS ("Send later") | Alarm set; message sends at the chosen time | - |
| 4.2 | Edit a pending scheduled message | Text/time/repeat change; only one send occurs | - |
| 4.3 | Schedule a daily repeat; let it send once | Next occurrence queued at the same time next day | ScheduledRecurrence |
| 4.4 | A scheduled send fails (airplane mode) | Marked Failed; never retried automatically | - |
| 4.5 | Reboot the phone with a pending schedule | Alarm re-armed; missed send goes out on next app open | - |
| 4.6 | Reboot with a pending reminder | Reminder posts once (like a late alarm) | - |
| 4.7 | Set a rule that auto-replies | Reply sent at most once per 60 min per rule; skips headers/STOP | RuleMatcher |

## 5. Security

| # | Step | Expected | Unit tested |
| --- | --- | --- | --- |
| 5.1 | Set a PIN; wrong PIN x5 | 30s lockout; break-in log shows count+time only | PinHasher, FailedUnlockLog |
| 5.2 | Enable biometric unlock | Fingerprint/face unlocks; PIN still works | - |
| 5.3 | Rotate the Vault key | All data readable after rotation; device-bound backups exported before rotation stop opening (dialog says so) | KeyRotation, KeyAliasRotation |
| 5.4 | Enable Ledger privacy lock | Opening Ledger asks for PIN/biometric | - |
| 5.5 | Export a passphrase backup; restore on another device (or after data clear) | Restore works; device-bound export does not open elsewhere | BackupCodec |
| 5.6 | Hide a conversation's preview; receive a message | Notification hidden on lock screen; recents preview blocked while open | PreviewMaskStore |
| 5.7 | Clear clipboard on leave (enabled); copy an OTP; leave Tela | Clipboard empty after leaving | - |

## 6. Ledger

| # | Step | Expected | Unit tested |
| --- | --- | --- | --- |
| 6.1 | Send/receive real bank SMS | Transactions parsed with amounts/categories | TelaLedger |
| 6.2 | Set a category budget; spend past 80%/100% (with alerts on) | One notification per state per month | BudgetAlertPolicy |
| 6.3 | Tap a transaction -> mark "not a transaction" | Row leaves the ledger; corrections card shows it; Undo restores | applyLedgerEdits |
| 6.4 | Check trends card | Months, top category, month-over-month change, 3-month average | LedgerTrendAnalyzer |

## 7. India-first and platform

| # | Step | Expected | Unit tested |
| --- | --- | --- | --- |
| 7.1 | Templates -> Samples -> add a language | Samples appear in Templates; editing works; no duplicates on re-add | TemplateSamples |
| 7.2 | Enable national holiday mode; set device date to 26 Jan / 15 Aug / 2 Oct | Notifications silent all day; trusted senders still alert; SMS saved | IndiaHolidays |
| 7.3 | Long-press the Tela icon | "New message" and "Search messages" shortcuts appear and work | - |
| 7.4 | Enable "Remove animations" in Android accessibility | Launch fade and screen transitions are instant | - |
| 7.5 | TalkBack: walk inbox, conversation, composer, settings | Every actionable element has a label | audit (static) |
| 7.6 | Widget on home screen | Count-only widget updates; no message previews | - |

## 8. Updates

| # | Step | Expected | Unit tested |
| --- | --- | --- | --- |
| 8.1 | Install an older 3.1 alpha, then update to 3.1.0 | Update popup with notes; download; Android confirms install | UpdatePolicy |
| 8.2 | Early-access vs Stable channel | Early sees alphas; Stable sees only 3.1.0 | channelAllows |
| 8.3 | SHA-256 mismatch (simulate) | Download deleted, error shown | - |

Record: device model, Android version, carrier, app version (Settings -> About).
File results as a GitHub issue or attach them to the release for the record.