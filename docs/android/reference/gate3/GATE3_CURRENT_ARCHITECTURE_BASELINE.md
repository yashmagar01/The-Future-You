# Gate 3 Current Architecture Baseline

**Document ID:** `G3-DOC-002`  
**Git Baseline:** `regain-1` = `main` = `origin/main` at `5d705db23b604a2a63f995cc41efda3a9e0e7c33`  
**Purpose:** Disambiguate every application root in the repository so Gate 3 modifies the right codebase with zero confusion.

---

## 1. Repository Targets Are NOT Interchangeable

| Directory | Stack / Package | Size / History | Backend Integration | Gate 3 Status |
|---|---|---|---|---|
| **`future-you-android/`** | Native Android, Kotlin `1.9.23`, Jetpack Compose BOM `2024.06.00`, AGP `8.5.2`, `minSdk=24`, `targetSdk=34`, `compileSdk=34`, package `com.yash.futureyou` | **36 main `.kt` + 2 test `.kt` files**; actively updated (`494574d`, `7a50b9c`, `691c4c2`) | Retrofit + OkHttp + Supabase Auth DataStore + Room (`futureyou.db`) + `POST /api/recordings/upload`, `GET /api/recordings/{id}`, `GET /api/recordings`, `POST /api/chat` | **PRIMARY ANDROID TARGET** |
| **`android/`** | Native Android prototype, package `com.thefutureyou.app` | **23 `.kt` files**; single WIP commit `345170a` (`initial ReGain-inspired Android prototype`) | Prototype README lists CameraX, ML Kit Face Detection, Lottie, Moshi — separate from `future-you-android` | **STALE PROTOTYPE — DO NOT TARGET** (do not delete without approval) |
| **`frontend/`** | React `18.3.1` + Vite + TypeScript + Tailwind + shadcn/ui + `framer-motion` (`yash-reflections-frontend` v1.7.0) | Full web app (`/`, `/record`, `/analysis/:id`, `/gallery`, `/dashboard`, `/companion`, `/play`, `/learn/*`, `/profile`, `/settings`, `/waitlist`, `/admin/*`) | Supabase JS + `backend/local-processor` (SSE default on `/api/chat`) | **SEPARATE WEB PRODUCT — OUT OF SCOPE** for native Android Gate 3 (keep untouched; `AGENTS.md` Learn-mode rules apply if ever edited) |
| **`backend/local-processor/`** | Node.js/Express `4.21.2` (`yash-ai-local-processor` v1.5.0) + Python (`worker_whisper.py`) + `@xenova/transformers` + `@google/generative-ai` + Supabase JS | `server.js` (1,995 lines), `scoring.js` (234 lines), `tests/{auth,scoring,server}.test.js`, `worker_test.py` | Serves **both** `frontend/` and `future-you-android/` | **SHARED BACKEND** (coordinate any contract fix carefully against web!) |

---

## 2. Active Native Android Target (`future-you-android/`) Inventory

### Build & Dependencies (`app/build.gradle.kts`, `build.gradle.kts`)
- AGP `8.5.2`, Kotlin `1.9.23`, Compose compiler `1.5.11`, Hilt `2.50` (`kapt`), `compileSdk=34`, `minSdk=24`, `targetSdk=34`, Java `17`.
- **Already installed (no new deps required for Gate 3 P0):**
  - `androidx.work:work-runtime-ktx:2.9.0` (WorkManager already present!)
  - `androidx.room:room-runtime:2.6.1` / `room-ktx:2.6.1`
  - `androidx.datastore:datastore-preferences:1.1.1`
  - `androidx.navigation:navigation-compose:2.7.7`
  - `androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0` / `lifecycle-runtime-compose:2.7.0`
  - `androidx.media3:media3-{exoplayer,session,ui}:1.4.0`
  - `com.squareup.retrofit2:{retrofit,converter-gson}:2.11.0`, `okhttp3:{okhttp,logging-interceptor}:4.12.0`
  - `io.coil-kt:coil-compose:2.5.0`
  - `junit:4.13.2`, `kotlinx-coroutines-test:1.7.3`, `androidx.arch.core:core-testing:2.2.0`, Compose UI test BOM.
- **Not installed (do NOT add without explicit approval):** Rive, Lottie Compose, `security-crypto` (`EncryptedSharedPreferences` — note Keystore AES-GCM helper can wrap DataStore values using standard Android Keystore APIs with zero new dependencies, OR seek approval before adding a library).

### Existing Presentation Layer (`presentation/`)
- Single-Activity host: `MainActivity.kt` (`@AndroidEntryPoint`), routes: `"onboarding"`, `"home"`, `"recording"`, `"analysis/{recordingId}"`, `"profile"`.
- Screens (5): `OnboardingScreen.kt`, `HomeScreen.kt`, `RecordingScreen.kt`, `AnalysisScreen.kt`, `ProfileScreen.kt`.
- ViewModels (5): `OnboardingViewModel.kt`, `HomeViewModel.kt`, `RecordingViewModel.kt`, `AnalysisViewModel.kt`, `ProfileViewModel.kt`.
- Theme (4): `Color.kt`, `Shape.kt`, `Theme.kt`, `Type.kt`.

### Existing Data & Security Posture
- **Network security:** `res/xml/network_security_config.xml` already sets `<base-config cleartextTrafficPermitted="false" />` for production builds (strictly stronger than ReGain's user-CA trust config).
- **Backup rules:** `AndroidManifest.xml:16` has `android:allowBackup="true"`.
  - API <= 30 (`backup_rules.xml`): `<include>` allowlist omits `future_you_auth.preferences_pb`.
  - API 31+ (`data_extraction_rules.xml`): `<cloud-backup>` uses `<exclude>` blocklist covering only `futureyou.db`, `futureyou_preferences.xml`, and `recordings/` — **does NOT exclude `datastore/future_you_auth.preferences_pb`**!
- **Existing tests (2 files):**
  - `future-you-android/app/src/test/java/com/yash/futureyou/FutureYouViewModelTest.kt`
  - `future-you-android/app/src/test/java/com/yash/futureyou/RecordingUploadAndSyncTest.kt`
- **Backend tests (4 files):**
  - `backend/local-processor/tests/auth.test.js`
  - `backend/local-processor/tests/scoring.test.js`
  - `backend/local-processor/tests/server.test.js`
  - `backend/local-processor/tests/worker_test.py`

---

## 3. Product Design Alignment (`DESIGN.md` vs ReGain Adaptations)

**Critical tension to resolve explicitly before UI work:**
- `DESIGN.md` defines The Future You's canonical visual identity:
  - **Light warm-paper theme** (`#FAF8F5` bg, `#1E1E1E` ink, single deep green accent `HSL(167, 76%, 28%)` = **`#117E66`**),
  - **`10px` radius, no pills** (`DESIGN.md:135`),
  - **Hairlines over shadows** (`DESIGN.md:132`),
  - **MOTION 1 — NO infinite float, pulse, bounce, or shimmer** (`DESIGN.md:104`), `prefers-reduced-motion` support (`DESIGN.md:106`).
- ReGain reference (`G2-DOC-007`, `G2-DOC-012`) is **dark mode**, **full pills**, **`#83D65C` lime green**, and uses infinite `regaFloat` / shimmer / particle animations.

**Decision required in `GATE3_IMPLEMENTATION_AUTHORIZATION.md`:** Do NOT silently overwrite `DESIGN.md` with ReGain's dark pill aesthetic. Adopt ReGain's **layout geometry, IA, progress hierarchy, permission rationale sheet, muted discard dialog, and post-session review structure** rendered inside **The Future You's own `DESIGN.md` tokens** (unless the user explicitly approves revising `DESIGN.md`).
