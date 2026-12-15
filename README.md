# NOVA — Global Super App (Android Kotlin + Jetpack Compose + Node.js Gateway)

## 1. Architecture Overview
NOVA is structured around a strict **Zero-Trust Mobile + Backend Gateway** model:
- **Android Client (\`app/\`)**: Kotlin 2.1, Jetpack Compose Material 3, Navigation Compose, Hilt DI, Firebase Auth, Cloud Firestore, Firebase Cloud Messaging (FCM), EncryptedSharedPreferences / Keystore for session tokens.
- **Secure Backend Gateway (\`server.mjs\`)**: Node.js + Express gateway handling all sensitive API keys (\`GEMINI_API_KEY\`, market data keys, news provider keys, broker OAuth secrets). **No secret keys are ever compiled into the Android APK or AAB.**

## 2. External Service Credentials & Setup
Configure these variables in the Render service environment (never place their values in the Android app):
- **Firebase Admin**: \`FIREBASE_SERVICE_ACCOUNT_JSON\`
- **NOVA AI (Gemini)**: \`GEMINI_API_KEY\`

In Firebase Console, enable Authentication for the sign-in method used by the app. Enable Cloud Firestore only if using NOVA Social cloud features.

## 3. NOVA AI Gateway
- Backend health check: \`GET /health\`
- Authenticated chat endpoint: \`POST /api/ai/chat\`
- The Android client must obtain a fresh Firebase ID token after sign-in and send it as \`Authorization: Bearer <token>\` (or the supported \`X-Firebase-ID-Token\` fallback header).
- Request JSON: \`{ "prompt": "Hello", "mode": "general", "history": [] }\`
- Successful response JSON: \`{ "reply": "..." }\`
- Supported modes: \`general\`, \`learning\`, \`coding\`, \`creative\`.
- Never expose the Gemini API key or Firebase service-account JSON in the APK, source control, or chat.

## 4. Generating Signed Android APK & AAB
1. Place \`google-services.json\` in \`app/google-services.json\`.
2. Create a release keystore:
   \`\`\`bash
   keytool -genkey -v -keystore nova-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias nova_release
   \`\`\`
3. Export keystore environment variables (\`NOVA_KEYSTORE_PATH\`, \`NOVA_KEYSTORE_PASS\`, \`NOVA_KEY_ALIAS\`, \`NOVA_KEY_PASS\`).
4. Run the included release script:
   \`\`\`bash
   chmod +x scripts/build-release.sh
   ./scripts/build-release.sh
   \`\`\`
   Outputs:
   - Universal / Release APK: \`app/build/outputs/apk/release/app-release.apk\`
   - Play Store App Bundle (AAB): \`app/build/outputs/bundle/release/app-release.aab\`

## NOVA Social WebRTC calling

NOVA Social uses authenticated Firebase ID tokens for call creation and signaling. Audio/video media is exchanged directly between devices with WebRTC; Firestore stores call metadata and signaling records with expiry timestamps; configure Firestore TTL on the `expiresAt` field to automatically clean up expired call records.

For reliable connections across restrictive mobile networks, configure a TURN service on the Render web service:

- `NOVA_TURN_URLS`: comma-separated TURN/TURNS URLs supplied by your TURN provider.
- `NOVA_TURN_USERNAME`: TURN username.
- `NOVA_TURN_CREDENTIAL`: TURN credential/password.

Keep TURN credentials in Render Environment variables; never place them in the Android app or commit them to Git. If these values are absent, NOVA uses the public STUN fallback only, which may not connect users behind restrictive NATs or carrier networks. Incoming call prompts are currently polled while NOVA Social is open; background incoming-call delivery still needs push-notification integration and device testing.
