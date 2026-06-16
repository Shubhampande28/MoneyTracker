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
3. A built-in **`MerchantCategorizer`** knowledge engine auto-assigns a category from the merchant
   name (Uber → Transport, Zomato → Food, Netflix → Entertainment, …). User-set rules win over it.
4. Everything is stored locally in a **Room** database.

## Features

- **Splash** — a brief branded intro (animated ₹ coin + floating money emojis) on launch.
- **Home** — gradient "spent this month" hero with month switcher + animated count-up; transactions
  grouped by day with gradient avatars; **search + Debit/Credit filters**; **swipe** a row to delete
  or categorize; tap a row for a **detail sheet** (full info, edit name, change category, delete);
  a **＋ FAB** to add cash / missed payments manually.
- **Insights** — a **smart-nudges** feed (budget alerts, week-over-week, top category, biggest spend,
  new merchant), animated **sparkline** + **daily-spend bars** + a draw-in **donut** with center total,
  **Budgets** progress, detected **Subscriptions** (₹/month), and Top merchants. Tap to drill into any
  category/merchant. All charts are **Compose Canvas** (no chart library).
- **Review** — manually categorize/convert or dismiss notifications the parser couldn't read.
- **Settings** — Light/Dark/System theme, **biometric app lock**, per-app monitoring toggles,
  custom **categories** (emoji + color), **monthly budgets**, **CSV export** (share intent),
  smart-categorize backfill, capture-health guidance, and clear-all-data.
- **Auto-categorization** — remembers merchant→category and applies the knowledge engine on capture.
- **Weekly nudge** — an on-device `WorkManager` job that posts a local "you spent ₹X this week"
  notification, computed entirely from local data.

## Privacy & on-device intelligence

Everything "smart" is computed locally and is unit-tested pure-Kotlin: the parser, the merchant
knowledge engine, the **subscription detector** (recurring-charge heuristic), and the **nudge engine**.
No data, not even aggregates, leaves the device.

## Tech stack

- Kotlin · Jetpack Compose · Material 3 (custom dark + light theme, gradients, animations)
- Room (local persistence) · DataStore (theme / lock prefs) · WorkManager (weekly nudge)
- AndroidX Biometric (app lock) · `NotificationListenerService` for capture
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

> ⚠️ **Capture depends on notifications.** A payment is only seen if its app posts a notification.
> Keep transaction notifications **on** for your payment apps (silent is fine). If an app never
> notifies (some banks only send SMS), add those payments with the **＋** button. Home shows a quiet
> banner if nothing's been captured for several days.

## Project layout

```
app/src/main/java/com/moneytracker/
  service/    NotificationListenerService — capture
  parser/     TransactionParser, ParseResult, MerchantCategorizer (pure Kotlin, unit-tested)
  analysis/   SubscriptionDetector, NudgeEngine (pure Kotlin, unit-tested)
  data/       Room entities, DAOs, database, repository, PreferencesRepository (DataStore)
  ui/         Compose screens (home, insights, review, settings) + onboarding + splash + theme
  work/       SpendNudgeWorker (weekly on-device notification)
app/src/test/java/com/moneytracker/  parser/ + analysis/ unit tests (33 tests)
```

## Release builds

A signing keystore + `keystore.properties` (both git-ignored) drive the release config:

```bash
./gradlew assembleRelease   # -> app/build/outputs/apk/release/app-release.apk (signed)
```

## Note on the debug test hook

In **debug builds only** the listener also accepts notifications from `com.android.shell`, so the
capture pipeline can be exercised on an emulator via `adb shell cmd notification post ...`. This is
`BuildConfig.DEBUG`-gated and has no effect in release builds.
