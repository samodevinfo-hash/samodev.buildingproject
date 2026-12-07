# Checklist: від проєкту до магазину

## A. Збірка (Android Studio, JDK 17)
1. File > Open > папка проєкту; дочекайся Gradle Sync. Якщо студія просить оновити AGP/Kotlin — погоджуйся.
2. Запусти на емуляторі/телефоні (debug = тестова реклама, підписки ще не працюватимуть).
3. Build > Generate Signed Bundle > Android App Bundle; створи upload keystore, **збережи його і паролі поза репозиторієм**.

## B. AdMob (admob.google.com)
1. Створи app (Android) → отримаєш App ID `ca-app-pub-…~…`.
2. Створи 3 ad units: Banner, Interstitial, Rewarded.
3. У `~/.gradle/gradle.properties` додай ADMOB_APP_ID, ADMOB_BANNER_ID, ADMOB_INTERSTITIAL_ID, ADMOB_REWARDED_ID.
4. Privacy & messaging: створи GDPR-повідомлення (UMP) для EEA/UK; без нього реклама там не покажеться.
5. Не клікай по власній рекламі й не тестуй з реальними ID на своєму пристрої (бан) — для цього тестові ID у debug.

## C. Play Console
1. Create app: BuildLog, Free, app (не гра). Package: `app.buildlog.maintenance`.
2. **Закритий тест**: Testing > Closed testing > створи реліз з AAB, додай ≥12 тестувальників (e-mail або Google Group), 14 днів поспіль. (Якщо акаунт створено до 13.11.2023 або це organization — пропускається.)
3. App content: Privacy policy (URL на PRIVACY_POLICY.md, виклади на GitHub Pages/сайті), Ads = Yes, Data safety (див. нижче), Target audience = 18+, Content rating questionnaire.
4. Monetize > Subscriptions: product ID `buildlog_pro`; base plans `monthly` ($2.99) і `yearly` ($19.99); offer free trial 7 днів на `yearly`. Активуй.
5. Додай license-тестерів (Settings > License testing), перевір покупку з закритого треку.
6. Store listing: тексти з STORE_LISTING.md, іконка 512×512, feature graphic 1024×500, ≥2 скриншоти.
7. Production access → Apply → Production release.

## D. Data safety (відповіді для цього коду)
- Дані задач/об'єктів: **не збираються і не передаються** (лише на пристрої).
- Через AdMob збирається: Device or other IDs (advertising ID), App interactions/diagnostics — цілі: Advertising, Analytics; ділиться з рекламною мережею.
- Purchases: обробляє Google Play.
- Шифрування в дорозі: так. Видалення: дані видаляються разом із деінсталяцією.

## E. Після запуску
- Витрата $50: див. REPORT_UA.md п.4. Перший тиждень дивись: installs → trial starts → paid, retention D1/D7.
