# BuildLog

Offline building-maintenance log (Kotlin, Jetpack Compose) with Unity LevelPlay ads and Play Billing / StoreKit subscriptions. iOS version in `ios/`.

- Open this folder in Android Studio (JDK 17), Sync, Run.
- Ads: Unity LevelPlay keys via GitHub Secrets; without keys ads are off.
- Subscription product: `buildlog_pro`, base plans `monthly` and `yearly` (see `docs/PLAY_CONSOLE_CHECKLIST.md`).
- Target API 36, Billing Library 8, LevelPlay 9.8.0.
- CI: `Debug APK` (APK + signed AAB when secrets exist + emulator screenshots), `iOS` (simulator build + screenshots).

Docs: `docs/REPORT_UA.md` (report), `docs/PLAY_CONSOLE_CHECKLIST.md`, `docs/STORE_LISTING.md`, `docs/PRIVACY_POLICY.md`.
