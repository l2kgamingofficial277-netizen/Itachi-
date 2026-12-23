# Project Itachi Mobile v4.0

Native Android autonomous personal intelligence system built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Firebase AI Logic (Gemini)**, **Google Sign-In (Credential Manager)**, **Cloud Firestore**, **Room Database**, **WorkManager**, and **Android Keystore**.

## Architecture (12 Core Modules)
1. **CORTEX** — Central intent router with visible **Fast Path** and **Deep Path** execution, streaming multi-turn replies, and split-timeout Gemini failover (`gemini-4-hydrogen` -> `gemini-3.5-flash-lite`).
2. **MEMORY** — Dual persistence (Room local cache + per-user Firestore sync), search, categories, pin-to-context, edit/delete, clear category, and JSON export/import.
3. **VISION** — Zero-permission Android Photo Picker, optional Camera frame capture, consent-gated `MediaProjection` snapshot service, OCR/UI walkthrough guidance.
4. **CONTROL** — Disclosed user-activated `AccessibilityService`, Android Intents launcher, **Dry-Run preview mode**, verification log, and **Emergency Stop**.
5. **AVIE** — Real `SYSTEM_ALERT_WINDOW` draggable floating companion bubble & expandable quick panel (Chat, Voice, Vision, Emergency Stop, Close).
6. **VOICE** — Real `SpeechRecognizer` + `TextToSpeech` with **Bengali (`bn-BD`) default**, instant **English (`en-US`)** and **Hindi (`hi-IN`)** switching, RMS waveform orb, barge-in interruption, and speech rate slider.
7. **DISCIPLINE** — Tasks, repeating reminders, focus sprint timer, WorkManager daily briefing, and progress summary.
8. **NEXUS** — Firebase AI Logic default + user-configured OpenAI-compatible/OpenRouter/Local Ollama/MCP endpoints with Android Keystore AES/GCM secret storage.
9. **CLOUD** — Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption`), per-user isolated Firestore database (`firestore_database_id`), offline Room fallback.
10. **RESEARCH** — Structured JSON synthesis strictly separating *Verified Facts*, *Estimates*, *Hypotheses*, and *Missing Information*.
11. **PREDICT** — Proactive non-intrusive workflow suggestions labeled clearly as suggestions.
12. **GUARDIAN** — Permission manager, approval queue, Emergency Stop, audit history, and `$0.00` default extra spending limit.

## Reference Attribution & Licenses
- **OpenSky** (`saadkamal/opensky`, **MIT**): Inspired voice/screen control, element inspection, fast local shortcuts, multi-provider switching, and stop controls.
- **Roamies** (`KenKaiii/Roamies`, **AGPL-3.0**): Inspired persistent companion memory, routines, walkthrough cards, reusable skills, and MCP concepts.
- All Android Kotlin source code, Compose UI, and generated visual assets are authored natively from scratch without copying desktop source code or third-party character assets.

## Security & Privacy Highlights
- Zero hardcoded API keys (`Firebase.ai` + App Check attestation).
- Custom external provider keys are encrypted locally via `AndroidKeyStore` AES/GCM and never synced to Firestore or Memory.
- Zero broad storage permissions (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_IMAGES` omitted in favor of Android Photo Picker).
- Read-only Root detection (`Magisk`, `KernelSU`, `APatch`) with complete Non-Root functionality.
- Overnight Autonomous Work Mode is strictly restricted to non-destructive drafts and summaries.

## Build & Testing
1. Open the project in Android Studio (or run `./gradlew :app:assembleDebug`).
2. `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` are provisioned for Firebase Auth, Firestore, App Check, and AI Logic.
3. Run unit rules tests (when `firebase` CLI + `node` are installed):
   ```bash
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```
4. View the interactive **30-Point Acceptance Checklist** inside **System → About & Diagnostics**.
