# MoneyTracker

A **private, on-device** personal expense tracker for Android. It captures UPI / bank payment
notifications automatically and turns them into a categorized transaction log — with **zero data
ever leaving the device**.

> Privacy is enforced architecturally: the app declares **no `INTERNET` permission** (and no
> `ACCESS_NETWORK_STATE`), and contains no networking code. The "nothing leaves your phone" claim
> is guaranteed by the OS, not just promised.

## How it works

1. A `NotificationListenerService` listens to notifications from a chosen set of payment/bank apps
   (Google Pay, PhonePe, Paytm, ICICI, HDFC, SBI — toggleable in Settings).
2. A regex-based `TransactionParser` extracts **amount, direction (debit/credit), merchant/payee,
   account hint, and timestamp**.
   - **OTP / verification messages are detected and discarded** — never parsed, never stored.
   - Notifications that don't match a known template are kept in a **Review** queue (never silently
     dropped) so they can be added manually and used to improve the parser.
3. Everything is stored locally in a **Room** database.

## Features

- **Home** — transactions grouped by day; red debits / green credits; tap to assign a category.
- **Insights** — this-week-vs-last-week spend, Top-5 merchants this month, and a month-over-month
  category breakdown. Charts drawn with **Compose Canvas** (no heavy chart library).
- **Review** — manually categorize/convert or dismiss notifications the parser couldn't read.
- **Settings** — per-app monitoring toggles, **CSV export** (local file + share intent), and
  **clear all data**.
- **Weekly nudge** — an on-device `WorkManager` job that posts a local "you spent ₹X this week"
  notification, computed entirely from local data.

## Tech stack

- Kotlin · Jetpack Compose · Material 3
- Room (local persistence) · WorkManager (weekly nudge)
- `NotificationListenerService` for capture
- `minSdk 26`, `targetSdk 35`

## Building & running

> Notification capture requires a **real device** — emulators don't have GPay/PhonePe installed.

```bash
./gradlew installDebug          # build + install on a connected device
./gradlew testDebugUnitTest     # run the parser unit tests
```

On the phone: open **MoneyTracker → Grant Notification Access → enable it in Settings**, then make
or receive a UPI payment.

### Permissions

- `BIND_NOTIFICATION_LISTENER_SERVICE` — declared on the service; granted by the user via system
  Notification Access.
- `POST_NOTIFICATIONS` — local only, for the weekly spend nudge.
- **No internet / network permissions.**

## Project layout

```
app/src/main/java/com/moneytracker/
  service/   NotificationListenerService — capture
  parser/    TransactionParser + ParseResult (pure Kotlin, unit-tested)
  data/      Room entities, DAOs, database, repository, time-window helpers
  ui/        Compose screens (home, insights, review, settings) + onboarding + theme
  work/      SpendNudgeWorker (weekly on-device notification)
app/src/test/java/com/moneytracker/parser/  TransactionParserTest
```

## Note on the debug test hook

In **debug builds only** the listener also accepts notifications from `com.android.shell`, so the
capture pipeline can be exercised on an emulator via `adb shell cmd notification post ...`. This is
`BuildConfig.DEBUG`-gated and has no effect in release builds.
