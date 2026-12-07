# BuildLog

Offline building-maintenance log (Kotlin, Jetpack Compose) with AdMob ads and a Play Billing subscription.

- Open this folder in Android Studio (JDK 17), Sync, Run.
- Debug builds use Google's TEST ad IDs. Put real IDs in `~/.gradle/gradle.properties` (see `gradle.properties`).
- Subscription product: `buildlog_pro`, base plans `monthly` and `yearly` (see `docs/PLAY_CONSOLE_CHECKLIST.md`).
- Target API 36, Billing Library 8, Mobile Ads SDK 25.5.0.
- **Status: source written but not yet compiled** (the authoring sandbox could not reach Google Maven). Expect to fix small Sync/version issues on first open.

Docs: `docs/REPORT_UA.md` (report), `docs/PLAY_CONSOLE_CHECKLIST.md`, `docs/STORE_LISTING.md`, `docs/PRIVACY_POLICY.md`.
