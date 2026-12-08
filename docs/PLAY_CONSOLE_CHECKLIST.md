# Google Play: від репозиторію до магазину

Усе, що збирається, збирає GitHub Actions (workflow **Debug APK**). Тобі треба лише акаунти, ключі та кліки в консолях.

## 1. Ключ підпису (upload key), один раз, ~5 хв
Ключ генеруєш **сам**, на своєму комп'ютері. Хто має ключ і пароль, той може оновлювати застосунок.
```
keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
```
(keytool є в Android Studio: `<Android Studio>/jbr/bin/keytool`)
Збережи `upload.jks` і паролі в надійному місці (менеджер паролів + резервна копія). У репозиторій НЕ комітити.

Додай секрети: GitHub → репозиторій → Settings → Secrets and variables → Actions → New repository secret:
| Секрет | Значення |
|---|---|
| UPLOAD_KEYSTORE_BASE64 | вміст `base64 -w0 upload.jks` (Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("upload.jks"))`) |
| UPLOAD_KEYSTORE_PASSWORD | пароль keystore |
| UPLOAD_KEY_ALIAS | upload |
| UPLOAD_KEY_PASSWORD | пароль ключа |

Після цього кожен push у main збирає **підписаний app-release.aab** і кладе його в реліз `debug-latest` поруч з APK.

## 2. Реклама: Unity LevelPlay
1. Зареєструйся на unity.com → Grow → LevelPlay, створи застосунок Android (package `app.buildlog.maintenance`).
2. Створи 3 ad units: Banner, Interstitial, Rewarded.
3. Додай у GitHub Secrets: `LEVELPLAY_APP_KEY`, `LEVELPLAY_BANNER_ID`, `LEVELPLAY_INTERSTITIAL_ID`, `LEVELPLAY_REWARDED_ID`.
4. Тестуй через LevelPlay test suite / тестові пристрої в дашборді; не клікай по рекламі на своєму пристрої.
5. app-ads.txt: LevelPlay дасть рядки; їх треба розмістити на сайті розробника (той, що в Play-лістингу).
Без ключів застосунок працює повністю, просто без реклами (PDF у debug віддається без перегляду реклами).

## 3. Play Console
1. Create app: **BuildLog**, App, Free. Package: `app.buildlog.maintenance`.
2. **Закритий тест** (для особистих акаунтів, створених після 13.11.2023): Testing → Closed testing → реліз з `app-release.aab`, ≥12 тестувальників, 14 днів поспіль.
3. Play App Signing: погоджуйся (Google зберігає ключ застосунку, твій `upload.jks` лише для завантаження).
4. App content: Privacy policy URL (`docs/PRIVACY_POLICY.md`, опублікувати на сайті/GitHub Pages), Ads: **Yes**, Target audience 18+, Content rating, Data safety (п.4).
5. Monetize → Subscriptions: product `buildlog_pro`, base plans `monthly` ($2.99) і `yearly` ($19.99) + free trial 7 днів на yearly. Активувати.
6. Settings → License testing: додай свій e-mail, щоб тестувати підписку без оплати.
7. Store listing: тексти з `STORE_LISTING.md`; графіка з `store/play/`:
   - `icon-512.png` (іконка 512×512)
   - `feature-graphic-1024x500.png`
   - `phone/01..05.png` (скріншоти 1080×1920)
8. Production → Apply for production access → реліз.

## 4. Data safety (для поточного коду)
- Об'єкти/задачі/історія: не збираються, лише на пристрої.
- Через Unity LevelPlay: Device or other IDs (advertising ID), App interactions, Diagnostics; цілі Advertising, Analytics; передаються рекламній мережі.
- Покупки обробляє Google Play.
- Шифрування в дорозі: так. Видалення даних: разом з деінсталяцією.

## 5. Після запуску
Бюджет $50 і метрики: див. `REPORT_UA.md` п.4.
