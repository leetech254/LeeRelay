<p align="center">
  <img src="android/app/src/main/res/drawable/ic_app_logo.webp" alt="LeeRelay logo" width="128" height="128">
</p>

<h1 align="center">LeeRelay</h1>

<p align="center">
  A local, phone-only Android SMS relay that stores account state and message history on the phone and sends SMS through the phone's own SIM.
</p>

<p align="center">
  <a href="https://github.com/leetech254/LeeRelay"><b>Repository</b></a> ·
  <a href="https://leetech.xyz"><b>LeeTech</b></a> ·
  <a href="#building-the-android-app"><b>Build</b></a> ·
  <a href="#terms-and-responsible-use"><b>Terms</b></a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/platform-Android%207%2B-3ddc84?style=flat&logo=android&logoColor=white" alt="Android 7 or newer">
  <img src="https://img.shields.io/badge/package-com.leetec.relay-0b1f3a?style=flat" alt="com.leetec.relay">
  <img src="https://img.shields.io/badge/storage-local%20phone-4cc9f0?style=flat" alt="Local phone storage">
  <img src="https://img.shields.io/badge/license-AGPLv3-blue?style=flat" alt="AGPLv3 license">
</p>

## What LeeRelay is

LeeRelay turns an Android phone into a local SMS gateway. The Android app creates or unlocks a local account, generates a local device identity, stores SMS data on the phone, and sends messages directly with Android `SmsManager`.

The `prodDirect` Android variant is the primary phone-only build. It does not require a LeeTech website, browser-based device linking, cloud login, hosted subscription, or API key to use the local SMS workflow. The optional `api/` and `web/` directories are retained in this monorepo for compatibility and development; they are not required by the direct local phone workflow.

> A real phone and an active SIM are required for SMS delivery. A build server cannot prove carrier delivery, SIM switching, or carrier rate-limit behavior.

## Features

### Local phone operation

- Local account creation and unlock on the Android phone
- Generated local device identity
- Local account, preferences, SMS history, and incoming messages
- Direct `SmsManager` sending without an external SMS provider
- Android sent, delivered, and failed callbacks
- Actual failure reasons retained in message history
- Live history refresh so queued messages transition to `Sent`, `Delivered`, `Failed`, or `Delivery failed`
- In-app Terms of Service and LeeRelay About information

### Sending and bulk messaging

- Single-recipient and multi-recipient SMS sending
- Bulk recipient entry
- CSV recipient import
- Independent status tracking for every recipient
- SMS history CSV export
- Configurable delay between messages
- Automatic local pacing and adaptive cooldowns
- Exponential rate-limit backoff from 30 seconds up to 15 minutes
- Protection against immediately retrying known carrier/device rate-limit failures

### SIM and phone controls

- Available-SIM discovery
- Preferred SIM selection
- Sending through a selected subscription with `SmsManager.getSmsManagerForSubscriptionId`
- Default-SIM fallback when no SIM is selected
- Permission recovery guidance for SMS and phone-state access
- Device-health checks for SMS permissions, battery restrictions, notifications, and SIM access

## Requirements

- Android 7.0 / API 24 or newer
- A physical Android phone
- An active SIM with SMS service and sufficient carrier allowance
- Permission to send SMS; receive-SMS and phone-state permissions are needed for the corresponding features
- A charger and suitable battery/background settings for a dedicated gateway phone

LeeRelay cannot bypass carrier anti-spam rules, Android permission restrictions, Premium SMS restrictions, network outages, or carrier delivery delays.

## Download the app

Download the latest validated phone-only APK from the official GitHub release:

<p align="center">
  <a href="https://github.com/leetech254/LeeRelay/releases/download/leerelay-v2.12.0/LeeRelay-v2.12.0-phone-only.apk"><strong>Download LeeRelay v2.12.0 APK</strong></a>
</p>

- [APK download](https://github.com/leetech254/LeeRelay/releases/download/leerelay-v2.12.0/LeeRelay-v2.12.0-phone-only.apk)
- [SHA-256 checksum](https://github.com/leetech254/LeeRelay/releases/download/leerelay-v2.12.0/LeeRelay-v2.12.0-phone-only.apk.sha256)
- [Release notes and all assets](https://github.com/leetech254/LeeRelay/releases/tag/leerelay-v2.12.0)

The APK is not distributed through Google Play. On Android, allow installation from the source you used to download it, review the requested permissions, and install only on a phone you control. Verify the checksum when downloading outside GitHub:

```text
fd8c1d1fa91b77f35eaa8545f7f3b116d277ca9ee093ce29db48f19e35a6fabf  LeeRelay-v2.12.0-phone-only.apk
```

## Install and first run

1. Download or build the `prodDirectDebug` APK.
2. Install it on a physical Android phone. Because the application ID is now `com.leetec.relay`, Android treats it as a new app identity separate from older `com.vernu.sms` installations.
3. Open LeeRelay and choose local account creation.
4. Create the local account and unlock it using the local credentials on that phone.
5. Grant only the Android permissions required for the features you intend to use.
6. Open the SMS area, select the preferred SIM if the phone has more than one, and send a test message to a number you control.
7. Confirm the final status in history. LeeRelay displays delivery only when Android reports a delivery callback.

## CSV bulk sending

The bulk workflow is designed for one local phone and one or more SIM subscriptions:

1. Prepare a CSV containing phone numbers. The importer accepts a recipient column and can also use the first usable phone-number value in each row.
2. Import the CSV in the compose screen.
3. Enter the SMS body and review the recipient count.
4. Choose the preferred SIM or allow the default SIM.
5. Set the delay in Settings. A longer delay is safer for carrier limits.
6. Start sending and monitor each recipient in the live history view.
7. Export history to CSV when you need an audit of queued, sent, delivered, or failed messages.

Use only numbers whose owners have consented to receive your messages. Do not use bulk sending for spam, fraud, harassment, or unlawful content.

## Status model

LeeRelay deliberately does not claim carrier delivery before Android confirms it:

| Status | Meaning |
|---|---|
| `Queued` | Stored locally and waiting for its send slot or cooldown to finish |
| `Sent` | Android reported that the SMS send operation succeeded |
| `Delivered` | Android reported a delivery callback from the carrier/recipient path |
| `Failed` | Android reported a send failure; the recorded reason is shown |
| `Delivery failed` | Android reported that delivery confirmation failed |

Carrier systems may report no delivery receipt even when a recipient eventually sees a message. Conversely, a successful send callback is not a guarantee that the recipient handset received it.

## Permissions and privacy

LeeRelay stores local account state, generated device identity, settings, SMS records, and imported message data on the Android device. Clearing app data or uninstalling the app can permanently remove that local data.

The app uses Android SMS permissions because those permissions are required to send and receive SMS. Review the permission disclosure inside the app before enabling SMS access. Keep the phone secured with Android screen protection and do not share local account credentials.

## Building the Android app

From the repository root:

```bash
cd android
./gradlew testProdDirectDebugUnitTest assembleProdDirectDebug
```

The production direct APK is generated at:

```text
android/app/build/outputs/apk/prodDirect/debug/app-prod-direct-debug.apk
```

Useful additional variants:

```bash
# Development direct build
./gradlew assembleDevDirectDebug

# Store-flavor build, if its source-set packaging requirements are available
./gradlew assembleProdStoreDebug
```

The Android namespace and production application ID are:

```text
namespace:    com.leetec.relay
application:  com.leetec.relay
```

The development application ID is `com.leetec.relay.dev`.

Before distributing an APK, validate it and calculate a checksum:

```bash
unzip -t -q app/build/outputs/apk/prodDirect/debug/app-prod-direct-debug.apk
sha256sum app/build/outputs/apk/prodDirect/debug/app-prod-direct-debug.apk
```

Warnings from AndroidX or deprecated Android APIs do not necessarily indicate a build failure; the Gradle task result is authoritative.

## Repository layout

| Directory | Purpose |
|---|---|
| [`android/`](android) | LeeRelay Android application, local storage, direct SMS sending, UI, tests, and build variants |
| [`android/app/src/main/java/com/leetec/relay/`](android/app/src/main/java/com/leetec/relay) | Canonical Android package structure |
| [`api/`](api) | Optional retained NestJS/API compatibility code from the original monorepo |
| [`web/`](web) | Optional retained web project; not required by `prodDirect` local phone operation |
| [`artifacts/`](artifacts) | Local generated APK outputs; generated files are not part of the source commit |

## Architecture

The local direct path is intentionally phone-first:

```text
Local account and settings
          │
          ▼
  Local SQLite SMS store
          │
          ▼
  Compose / CSV bulk queue
          │
          ▼
 Rate-limit guard + pacing
          │
          ▼
 Android SmsManager + selected SIM
          │
          ▼
 Android sent/delivery callbacks
          │
          ▼
 Live local message history
```

Incoming SMS are captured by the local Android receiver and written to local storage. Outgoing messages are written before sending so failures and final callback states remain visible even when a carrier rejects a message.

## Terms and responsible use

The in-app LeeRelay Terms of Service are the authoritative user-facing terms. In summary:

- You are responsible for SMS consent, lawful content, and compliance with carrier rules.
- LeeRelay does not guarantee carrier availability, delivery time, or end-to-end delivery.
- Rate-limit protection reduces avoidable failures but cannot override carrier limits.
- You are responsible for securing the phone and backing up information you need.
- Local data may be lost if the app is uninstalled, app data is cleared, or the device is lost.

See [leetech.xyz](https://leetech.xyz) for LeeTech information.

## Testing limitations

Automated validation can prove package migration, Kotlin/Java compilation, unit-test behavior, resource processing, and APK archive integrity. It cannot simulate a real modem or carrier network.

Before production use, test on the actual phone and SIM combination you intend to operate:

- Grant and revoke SMS permissions.
- Test the default SIM and each selected subscription.
- Send to a controlled test number.
- Confirm sent, delivered, failed, and delivery-failed behavior.
- Test airplane mode, weak signal, carrier rejection, duplicate recipients, and rate-limit cooldowns.
- Verify that incoming SMS are stored locally and that CSV import/export works as expected.

## Contributing

1. Fork or clone [leetech254/LeeRelay](https://github.com/leetech254/LeeRelay).
2. Create a focused branch from `main`.
3. Make the change and add or update tests.
4. Run `./gradlew testProdDirectDebugUnitTest assembleProdDirectDebug` from `android/`.
5. Run `git diff --check`.
6. Open a pull request describing the device and Android versions tested.

Please do not include real phone numbers, SMS contents, API credentials, Firebase credentials, or private device logs in issues or pull requests.

## License

LeeRelay is distributed under the [GNU Affero General Public License v3.0](LICENSE).


## LeeRelay website, accounts, and API integrations

The repository now includes a deployable LeeRelay website in [`site/`](site/). It provides the public APK download homepage, installation guidance, Terms and Privacy pages, and account registration/login backed by Turso/libSQL. Website account records, password hashes, sessions, API-key metadata, and webhook definitions are stored in Turso; secrets are never committed to GitHub.

Deploy `site/` as the Vercel project root on the Hobby plan and configure `TURSO_DATABASE_URL`, `TURSO_AUTH_TOKEN`, `SESSION_SECRET`, `NEXT_PUBLIC_SITE_URL`, `NEXT_PUBLIC_RELEASE_VERSION`, `NEXT_PUBLIC_RELEASE_APK_URL`, and `NEXT_PUBLIC_RELEASE_SHA256` in Vercel Project Settings. The schema is created automatically on the first server request.

Authenticated integrations use `Authorization: Bearer <API key>`. The site exposes `GET /api/v1/me`, `GET/POST /api/v1/webhooks`, and `DELETE /api/v1/webhooks/:id`. Webhook signing secrets are returned once at creation and stored only as hashes. These web routes manage account and integration metadata; SMS sending, SIM selection, queue processing, and message history remain local to the Android phone.

Signed-in users can also open the web console at `/dashboard` to queue single or CSV bulk messages, manage device/SIM records, and review durable web history. `POST /api/messages` creates `QUEUED` records in Turso, while Android transport callbacks are still required before a message can become SENT or DELIVERED.

See [`site/README.md`](site/README.md) for the complete Vercel/Turso setup and endpoint details.
