# Tela v2.0 — Phase 3: MMS + Messaging Core (Implementation Spec)

**Audience:** any AI model or developer implementing from scratch. Self-contained (§1 = context).
**Target:** `app.tela.sms`, Kotlin 2.0.21, Compose/Material 3, `minSdk 26`, JDK 17.

> **Reality check (read first).** MMS is the hardest feature in v2.0. Unlike SMS, there is no
> simple platform send/receive API for the *default* SMS app: the app must implement the MM1/MMS
> stack (WAP push → retrieve from the carrier MMS proxy → parse multipart → store in
> `content://mms`; and the reverse for sending). It is **carrier-dependent** and **must be tested
> on real devices with live MMS**. Build it incrementally (receive/view first, send second) and
> keep the honest "not supported" fallback until each piece works. Everything else in this phase
> (contact cards, per-contact SIM, translation) is comparatively straightforward.

---

## 0. Product rules

- **On-device / private.** MMS content stays on the phone. Translation must run **on-device**
  (bundled models), never cloud. No MMS content is uploaded.
- **Honesty.** Until MMS send/view works end-to-end on a device, keep the existing honest
  "MMS not supported yet" notification. Never claim MMS works based on code alone.
- **Default SMS app gates MMS too.** MMS send/receive requires the default-SMS role + MMS
  permissions (`RECEIVE_MMS`, `RECEIVE_WAP_PUSH`, and network access for the proxy).
- **Privacy of attachments.** Do not auto-open links in MMS; reuse `LinkRiskAnalyzer` for any URL
  in MMS bodies.

---

## 1. Existing codebase context

| File | Role | Phase 3 use |
|---|---|---|
| `telephony/MmsWapPushReceiver.kt` | `WAP_PUSH_DELIVER` receiver; currently posts an honest "not supported" notification | **Replace** with real WAP-push handling → MMS retrieval |
| `telephony/TelephonyRepository.kt` | `content://sms` read/insert/send/delete; `activeSims`, `simLabel`, `sendSms`, `lookupContactName` | Add `content://mms` read/insert; MMS send; per-contact SIM |
| `telephony/TelephonyPermissions.kt` | role/permission checks, default subscription | Add MMS permission checks |
| `data/Models.kt` | `Conversation`, `Message`, `TelaCategory`, `DeliveryState` | Extend `Message`/`Conversation` for MMS (attachments, contentType) |
| `ui/chat/ConversationScreen.kt` | bubbles, composer, delivery ticks | Render MMS attachments; MMS compose |
| `ui/inbox/InboxScreen.kt` | conversation list | Show MMS indicator/preview |
| `data/LinkRiskAnalyzer.kt` | link risk scoring | Score URLs inside MMS bodies |
| `telephony/TelaPrefs.kt` | pref keys | per-contact SIM, translation prefs |
| `security/SecureStore.kt` | encrypted storage | per-contact SIM map, translation cache |

**Android MMS building blocks to use:**
- `android.provider.Telephony.Mms` (`content://mms`, `content://mms-part`, `content://mms-sms`),
  `Telephony.Mms.Sent`, `Telephony.TextBasedSmsColumns`.
- `android.provider.Telephony.WapPushManager` / the `WAP_PUSH_DELIVER` intent (already wired) for
  the MMS notification push (an HTTP PDU).
- Carrier MMS settings: `android.provider.Telephony.CarrierConfig` (via `TelephonyManager` /
  `CarrierConfigManager` keys `MMS-proxy`, `MMS-port`, `MMS-proxy-enabled`, plus the APN of type
  `mms` from `Telephony.Phones`/`SubscriptionManager`). These vary by carrier/SIM.
- MMS protocol: **MM1** over HTTP (multipart/form-data MM4 for sending; HTTP GET/POST for
  retrieving the MMS body), with the message encoded as a multipart/mixed body of SMIL + parts.
- Permissions already declared: `RECEIVE_MMS`, `RECEIVE_WAP_PUSH`, `INTERNET`, `READ_PHONE_STATE`,
  `ACCESS_NETWORK_STATE` (add `ACCESS_NETWORK_STATE` + `CHANGE_NETWORK_STATE` if needed for the
  MMS APN; `READ_APNNODES`/`READ_CARRIER_CONFIG` are system-only — use `CarrierConfigManager`
  defaults + `SubscriptionInfo` instead).

---

## 2. Workstreams

### 2A. MMS receive + view (build first)
1. **WAP push handling** (`MmsWapPushReceiver`): parse the incoming push PDU to get the MMS
   notification (sender, MMS content-type, expiry, retrieve status/transaction ID). Use
   `WapPushManager`/`PushProtocols` helpers or a minimal PDU parser. On a valid MMS notification:
   - Mark the push retrieved (`WapPushManager` "ack" or store a sent-receipt), then
   - **Retrieve** the MMS: open an HTTP connection to the carrier MMS proxy (`MMS-proxy:MMS-port`)
     over the **MMS APN**, POST/GET the retrieve request (transaction ID), read the multipart
     response.
   - **Store** the message + parts into `content://mms` and `content://mms-part` (address, date,
     mtype, parts: text/plain part and application/smime or image parts). Set `read=0`.
   - Post a notification (reuse `NotificationHelper`; add an MMS variant) and
     `TelephonyEvents.notifyChanged()`.
2. **Read path** (`TelephonyRepository`): extend `loadConversations` to also query `content://mms`
   (joined with `content://mms-part`) and merge MMS into threads alongside SMS, ordered by date.
   Represent an MMS `Message` with `isMms = true`, `parts` (text + attachment descriptors),
   `contentType`.
3. **Render** (`ConversationScreen`): show the text part; render image attachments with
   `AsyncImage`-style loading (use Compose + a small image loader, or `Coil` — add
   `io.coil-kt:coil-compose` dependency); video/audio show a tap-to-open intent via
   `FileProvider`-free `content://mms-part/<id>` URI with the correct MIME type. Group MMS shows
   all participants.
4. **Inbox**: MMS threads show a paperclip/attachment indicator; preview uses the text part or
   "MMS attachment".
5. **Fallback**: if retrieval fails (no MMS APN, proxy unreachable, not default app), keep the
   honest notification and do not crash.

**MMS APN access (the tricky bit):** the MMS APN/proxy/port come from the carrier config for the
active subscription. Read `CarrierConfigManager`/`Telephony.CarrierConfig` defaults for
`MMS-proxy`, `MMS-port`; get the APN list via `SubscriptionManager`/`TelephonyManager`
(`getDataEnabled`, APN type `mms`). On some devices the platform MMS service already stores
received MMS in `content://mms` — **first check** whether `content://mms` already contains the
message (device-managed MMS) before implementing manual retrieval; if so, only the read/render
path is needed. This device-behavior check must gate how much of the manual stack you build.

### 2B. MMS send (build second)
1. **Compose**: allow attaching images (and optionally audio/video) in `ConversationScreen`
   (attachment picker via `ActivityResultContracts.PickVisualMedia` / `OpenDocument`).
2. **Build MM1**: assemble the multipart/mixed MM4 message (SMIL + parts), base64/quoted-printable
   as required, with the recipient(s) for group MMS.
3. **Send**: POST to the carrier MMS proxy over the MMS APN; handle the send confirmation/retrieve
   status; insert into `content://mms` / `Telephony.Mms.Sent` with status; update delivery ticks.
4. **Limits**: enforce carrier size limits (typically 300 KB–1.2 MB; downscale images before
   send); show progress; fail honestly if the MMS APN/proxy is unavailable.
5. **Permissions/role**: requires default-SMS role + MMS permissions + network.

### 2C. Contact cards (straightforward)
- **Tapping a sender name/avatar** in a conversation opens a **contact card** bottom sheet:
  name/number, "Saved contact" state, message count, first/last seen, quick actions
  (Trust / Block / Secure / Mute / Per-contact SIM / Per-contact DND / Copy number / Send SMS).
- Data comes from `TelephonyRepository` (thread stats) + `lookupContactName` + the encrypted
  stores (`SenderOverrides`, `ThreadPrefs`, `ContactDndStore`, per-contact SIM).
- No new permissions. New UI file `ui/contact/ContactCard.kt`.

### 2D. Per-contact default SIM (straightforward)
- **Storage:** `SecureStore` key `contact_default_sim_v1` → JSON map
  `{normalizedAddress -> subscriptionId}`. New `object ContactSimStore`.
- **Behavior:** when sending from a conversation, use the contact's saved SIM if present, else the
  conversation's `subscriptionId`, else the system default. `TelephonyRepository.sendSms` already
  takes `requestedSubscriptionId`; the ViewModel resolves it via `ContactSimStore` first.
- **UI:** contact card → "Default SIM for this contact" → list `TelephonyRepository.activeSims`.
- **Dual-SIM honesty:** SIM selection works only where the device/telecom layer exposes multiple
  subscriptions (already caveated in-app).

### 2E. On-device translation (optional; privacy-sensitive)
- **Goal:** translate an incoming message's body to English (or the user's language) **on-device**.
- **Approach:** Google **ML Kit Translate** with **bundled** language models (offline). Add
  `com.google.mlkit:translate` and bundle the needed language-pair models, or use the
  `com.google.android.play:core-ktx` conditional/dynamic delivery **only if** the user opts in to
  downloads (default = bundled/offline for privacy). **Decision:** prefer bundled models to honor
  "no cloud"; note the APK size cost (each language pair is several MB).
- **Trigger:** a "Translate" action on a message bubble (only shown when translation is enabled
  and the model is available). Translate the text part; show below the original; never upload.
- **Settings:** Settings → "Message translation" toggle + source/target language pickers.
- **Honesty:** if models are not bundled/available, hide the feature (do not claim translation).
- **Risk:** ML Kit adds a Google dependency and size; if that conflicts with the project's
  no-Google goal, **defer** translation to a later phase and ship 2A–2D first.

---

## 3. Data model changes

```kotlin
// data/Models.kt additions
data class MessageAttachment(
    val partId: Long,          // content://mms-part id
    val contentType: String,   // image/jpeg, video/mp4, audio/amr, text/plain, application/smime
    val name: String?,         // filename if present
    val sizeBytes: Long,
)
data class Message(
    // ...existing fields...
    val isMms: Boolean = false,
    val attachments: List<MessageAttachment> = emptyList(),
    val mmsContentType: String? = null,   // e.g. application/vnd.wap.mms-message
    val participants: List<String> = emptyList(), // group MMS recipients
)
```
`Conversation` gains `hasMms: Boolean` (for the inbox indicator) and keeps `threadId` grouping so
SMS + MMS in the same thread merge by date.

---

## 4. New/changed files

- `telephony/mms/MmsRetriever.kt` — WAP-push parse + HTTP retrieval + store into `content://mms`.
- `telephony/mms/MmsSender.kt` — MM1/MM4 build + send over the MMS APN.
- `telephony/mms/MmsCarrierConfig.kt` — resolve MMS proxy/port/APN per subscription.
- `telephony/mms/MmsParts.kt` — multipart encode/decode helpers.
- `telephony/ContactSimStore.kt` — encrypted per-contact SIM map.
- `ui/contact/ContactCard.kt` — contact card bottom sheet.
- `ui/chat/AttachmentRenderer.kt` — image/video/audio rendering + pickers.
- Modify: `MmsWapPushReceiver`, `TelephonyRepository`, `TelephonyPermissions`, `Models.kt`,
  `ConversationScreen`, `InboxScreen`, `TelaViewModel`, `TelaPrefs`, `AndroidManifest.xml`.

---

## 5. Manifest / permissions

- Already present: `RECEIVE_MMS`, `RECEIVE_WAP_PUSH`, `INTERNET`, `READ_PHONE_STATE`.
- Add if needed: `ACCESS_NETWORK_STATE`, `CHANGE_NETWORK_STATE` (MMS APN), and
  `android.hardware.telephony` feature is already optional.
- Keep `MmsWapPushReceiver` `exported="true"` with the `WAP_PUSH_DELIVER` intent filter (system
  sends the push); it is already declared — verify the intent filter
  `android.provider.Telephony.WAP_PUSH_DELIVER` + mimeType `application/vnd.wap.mms-message`.

---

## 6. Acceptance criteria (Phase 3 done when…)

1. **Receive/view:** an incoming MMS (with image) from another device appears in the correct
   thread, renders the image, and shows group participants for group MMS. Verified on ≥2 real
   devices/carriers.
2. **Send:** a composed MMS (image + text) is delivered to another device; delivery tick updates;
   size limits are enforced with a clear message.
3. **Fallback:** on a device/carrier without MMS APN access, the honest "not supported" path
   remains and nothing crashes.
4. **Contact card:** opens from a conversation with correct stats + working quick actions.
5. **Per-contact SIM:** sending uses the contact's saved SIM where the device supports multi-SIM.
6. **Translation (if shipped):** translates on-device with no network; hidden when unavailable.
7. **Privacy:** no MMS content or attachments leave the device; URLs in MMS bodies are risk-scored.
8. `testDebugUnitTest`, `lintDebug`, `assembleDebug` pass; PDU/multipart encode-decode and
   `content://mms` mapping have unit tests where pure.

---

## 7. Testing plan

- **Unit (JVM):** MMS multipart encode/decode round-trip; SMIL parse; `content://mms` row mapping;
  size-limit logic; contact-card stat aggregation; per-contact SIM resolution.
- **Device matrix (required):** ≥2 carriers, ≥1 dual-SIM device, group MMS, MMS with image +
  text, MMS delivery reports, airplane-mode/no-MMS-APN fallback.
- **Regression:** SMS send/receive/Clean Slate unaffected; notifications still respect
  hide-preview/OTP masking.

---

## 8. Risks & honest limitations

- **Carrier variability:** MMS proxy/APN behavior differs by carrier and OEM; some devices manage
  MMS in the platform (check `content://mms` first). Manual retrieval may fail on locked-down
  devices — keep the honest fallback.
- **Testing burden:** MMS cannot be validated by unit tests alone; it needs live devices/SIMs.
- **Size:** bundled translation models increase APK size significantly; consider deferring 2E.
- **Dependencies:** ML Kit pulls Google libraries — conflicts with a strict no-Google stance; make
  translation optional/deferrable.
- **Recommended order:** 2A (receive/view) → 2C (contact card) → 2D (per-contact SIM) → 2B (send)
  → 2E (translation, optional). Ship 2A–2D as `2.0.0-alphaNN` before touching send/translation.
