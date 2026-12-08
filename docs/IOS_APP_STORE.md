# iOS / App Store

Код: `ios/` (SwiftUI, iOS 16+). Проєкт Xcode генерується з `ios/project.yml` (XcodeGen).
GitHub Actions (workflow **iOS**) збирає застосунок на Mac і запускає його на iPhone-симуляторі; скріншоти лежать у гілці `ios-screenshots`.

## Що потрібно від тебе
1. **Apple Developer Program**: $99/рік (developer.apple.com). Без нього iOS-застосунок не можна ні поставити на свій iPhone надовго, ні опублікувати.
2. **Mac** не обов'язковий: збірку і завантаження в App Store Connect можна робити з GitHub Actions. Для цього треба сертифікат розповсюдження і App Store Connect API key (дам інструкцію і workflow, коли буде акаунт).

## Кроки після появи акаунта
1. App Store Connect → My Apps → + New App: BuildLog, bundle ID `app.buildlog.maintenance`.
2. Subscriptions → група "BuildLog Pro":
   - `app.buildlog.pro.monthly` ~$2.99
   - `app.buildlog.pro.yearly` ~$19.99, Introductory offer: Free trial 1 week
3. Unity LevelPlay: створи окремий застосунок **iOS**, 3 ad units; ключі в GitHub Secrets (`LEVELPLAY_IOS_APP_KEY` і т.д.). Додати SKAdNetwork IDs з документації LevelPlay в Info.plist.
4. App Privacy: Identifiers (Device ID), Usage Data → Third-Party Advertising. Застосунок питає дозвіл ATT лише якщо додати виклик; зараз текст NSUserTrackingUsageDescription уже є.
5. Скріншоти 6.9": workflow робить їх (1206×2622 з симулятора iPhone Pro; для 6.9" можна додати iPhone Pro Max).
6. TestFlight → бета-тест → Submit for Review.

## Локально на Mac (за бажанням)
```
brew install xcodegen
cd ios && xcodegen generate && open BuildLog.xcodeproj
```
Потрібен Xcode 26+ (SDK LevelPlay 9.8 зібраний ним).
