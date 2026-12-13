# NOVA — Global Super App (Android Kotlin + Jetpack Compose + Node.js Gateway)

## 1. Architecture Overview
NOVA is structured around a strict **Zero-Trust Mobile + Backend Gateway** model:
- **Android Client (`app/`)**: Kotlin 2.1, Jetpack Compose Material 3, Navigation Compose, Hilt DI, Firebase Auth, Cloud Firestore, Firebase Cloud Messaging (FCM), EncryptedSharedPreferences / Keystore for session tokens.
- **Secure Backend Gateway (`backend/`)**: Node.js + Express gateway handling all sensitive API keys (`GEMINI_API_KEY`, market data keys, news provider keys, broker OAuth secrets). **No secret keys are ever compiled into the Android APK or AAB.**

## 2. External Service Credentials & Setup
Before enabling optional third-party modules, configure the following credentials on your backend server (`backend/.env`):
- **Firebase**: Place your `google-services.json` inside `app/` and enable Google Sign-In, Firestore, and Cloud Messaging in Firebase Console.
- **NOVA AI (Gemini)**: Set `GEMINI_API_KEY` on the backend server.
- **NOVA Trading**: Connect a licensed provider such as Polygon.io (`POLYGON_API_KEY`), Alpha Vantage (`ALPHAVANTAGE_API_KEY`), or CoinGecko Pro (`COINGECKO_API_KEY`). Real-money order routing requires a regulated broker account (e.g., Alpaca / Interactive Brokers OAuth2).
- **NOVA News**: Configure `NEWSAPI_KEY` or `GNEWS_API_KEY` on the backend.
- **NOVA Social**: Register official OAuth 2.0 apps for each supported network (X, LinkedIn, Reddit, Discord, YouTube, Meta Graph API). Features unavailable via official APIs (such as private DMs on restricted networks) are excluded by design.

## 3. Generating Signed Android APK & AAB
1. Place `google-services.json` in `app/google-services.json`.
2. Create a release keystore:
   ```bash
   keytool -genkey -v -keystore nova-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias nova_release
   ```
3. Export keystore environment variables (`NOVA_KEYSTORE_PATH`, `NOVA_KEYSTORE_PASS`, `NOVA_KEY_ALIAS`, `NOVA_KEY_PASS`).
4. Run the included release script:
   ```bash
   chmod +x scripts/build-release.sh
   ./scripts/build-release.sh
   ```
   Outputs:
   - Universal / Release APK: `app/build/outputs/apk/release/app-release.apk`
   - Play Store App Bundle (AAB): `app/build/outputs/bundle/release/app-release.aab`
