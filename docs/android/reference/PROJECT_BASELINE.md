# Project Baseline — The Future You

**Document ID:** `FY-BASE-001`  
**Captured:** 2026-12-14T14:53Z (UTC)  
**Scope:** Read-only repository and environment baseline prior to ReGain v78.4.2204 reference analysis. No application code, backend code, database migrations, Supabase configs, or Git branches were modified.

---

## 1. Git & Workspace Identity

| Field | Value | Classification | Confidence |
|---|---|---|---|
| Repository root | `c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp` | DIRECT | High |
| Current branch | `main` | DIRECT | High |
| Current `HEAD` SHA | `5d705db23b604a2a63f995cc41efda3a9e0e7c33` | DIRECT | High |
| `main` ref SHA | `5d705db23b604a2a63f995cc41efda3a9e0e7c33` | DIRECT | High |
| Working tree status at baseline | Clean (zero modified/untracked files) | DIRECT | High |
| Local ignore rule added | `.reverse-engineering/` added to `.git/info/exclude` (untracked local exclude; `.gitignore` unchanged) | DIRECT | High |
| Tracked documentation destination | `docs/android/reference/` | DIRECT | High |
| Ignored raw RE workspace | `.reverse-engineering/regain-78.4.2204/` | DIRECT | High |

---

## 2. Top-Level Repository Layout

| Path | Role | Notes |
|---|---|---|
| `future-you-android/` | Active destination native Android app (Kotlin + Jetpack Compose) | 38 `.kt` files + 2 unit test files |
| `android/` | Legacy empty Android shell | 0 `.kt` files; references branch `Regain` in `android/README.md:220` |
| `backend/ai_engine/` | Python multimodal analysis CLI (`main.py`) | Invoked by `backend/local-processor/server.js` via `child_process.spawn` |
| `backend/local-processor/` | Node/Express API + lease-based queue worker (`server.js`) | Primary Android backend API (`POST /api/recordings/upload`, `GET /api/recordings/:id`) |
| `supabase-organized/supabase/functions/` | 14 Deno Edge Function directories (`_shared` excluded from endpoints) | Auth, onboarding, prompt generation, deprecated `process-recordings` |
| `supabase-organized/supabase/migrations/` | 19 canonical Supabase CLI SQL migrations | Primary schema history through `20261211000005` |
| `supabase-organized/migrations/` | 5 legacy SQL migration files | Retained outside CLI `supabase/` dir |
| `frontend/` | Web app (`yash-reflections-frontend` v1.7.0, React + Vite + Tailwind + shadcn/ui) | Out of scope for Android reference assignment |
| `docs/` | Existing repo documentation | Research docs placed in `docs/android/reference/` |
| `com.javiersantos.mlmanager/` | Git-ignored local folder holding reference APK | Preserved unmodified |
| `DESIGN.md` | Existing "calm editorial" design system specification | Authoritative product visual direction baseline |
| `render.yaml` | Worker deployment descriptor (`Dockerfile.worker`, `PORT=3001`, `ENABLE_QUEUE="true"`) | Matches `backend/docker-compose.yml` |

Sensitive files (`.env`, `.env.local`, `.env.production.local`, `frontend/.env`, `backend/local-processor/.env.azure`, `future-you-android/local.properties`, `google-services.json`) were intentionally **never read or printed**.

---

## 3. Destination Android Stack (`future-you-android/`)

| Property | Value | Source | Classification |
|---|---|---|---|
| Root project name | `FutureYou` | `future-you-android/settings.gradle.kts:15` | DIRECT (High) |
| Module | `:app` | `future-you-android/settings.gradle.kts:16` | DIRECT (High) |
| Application ID / Namespace | `com.yash.futureyou` (debug adds `.debug`) | `future-you-android/app/build.gradle.kts:39-47, 91-92` | DIRECT (High) |
| Version | `1.0.0` (`versionCode = 1`) | `future-you-android/app/build.gradle.kts:44-45` | DIRECT (High) |
| Gradle Wrapper | `8.7` (`gradle-8.7-bin.zip`) | `gradle/wrapper/gradle-wrapper.properties:3` | DIRECT (High) |
| Version catalog (`libs.versions.toml`) | Absent | Directory listing | DIRECT (High) |
| Android Gradle Plugin | `8.5.2` | `future-you-android/build.gradle.kts:3` | DIRECT (High) |
| Kotlin | `1.9.23` (`jvmTarget = "17"`) | `future-you-android/build.gradle.kts:4`, `app/build.gradle.kts:97-109` | DIRECT (High) |
| Compose Compiler | `kotlinCompilerExtensionVersion = "1.5.11"` | `future-you-android/app/build.gradle.kts:122-126` | DIRECT (High) |
| Compose BOM | `2024.06.00` | `future-you-android/app/build.gradle.kts:130-185` | DIRECT (High) |
| `minSdk` / `targetSdk` / `compileSdk` | `24` / `34` / `34` | `future-you-android/app/build.gradle.kts:40-46` | DIRECT (High) |
| Navigation | `navigation-compose:2.7.7` | `app/build.gradle.kts` | DIRECT (High) |
| Dependency Injection | Hilt `2.50` (`kapt`) + `hilt-navigation-compose:1.2.0` | `build.gradle.kts:5`, `app/build.gradle.kts` | DIRECT (High) |
| Local Persistence | Room `2.6.1` (`kapt`, `exportSchema = false`), DataStore Preferences `1.1.1` | `FutureYouDatabase.kt:17`, `app/build.gradle.kts` | DIRECT (High) |
| Networking | Retrofit `2.11.0` + `converter-gson:2.11.0`, OkHttp `4.12.0` + `logging-interceptor:4.12.0` | `app/build.gradle.kts`, `di/NetworkModule.kt` | DIRECT (High) |
| Async | `kotlinx-coroutines-android:1.7.3` | `app/build.gradle.kts` | DIRECT (High) |
| Audio Capture | Platform `MediaRecorder` (`MPEG_4`/AAC `.m4a`, 128 kbps, 44.1 kHz) | `AudioRecorderManager.kt:15-83` | DIRECT (High) |
| Unused declared deps | `work-runtime-ktx:2.9.0`, `media3:1.4.0` (exoplayer/session/ui), `coil:2.5.0`, `viewBinding = true` | Zero references in `.kt` files | DIRECT (High) |
| Existing Tests | 2 JVM unit test files (`FutureYouViewModelTest.kt`, `RecordingUploadAndSyncTest.kt`); 0 instrumentation tests | `app/src/test/` | DIRECT (High) |
| Stray repo artifacts | `future-you-android/gradle-8.5-bin.zip`, `gradle-8.7-bin.zip`, `gradle-8.5/` | Directory listing (git-ignored) | DIRECT (High) |

---

## 4. Existing Product Design Baseline (`DESIGN.md`)

- Direction: **"calm editorial"** (`ENERGY 2 / RHYTHM 2 / MOTION 1`), identity motif: *"The measured line"* (`DESIGN.md:118-124`).
- Colors: warm paper background (`40 20% 98%`, `#FAF8F5` in Android), ink (`220 20% 12%`), single deep green accent (`167 76% 28%`), slate blue secondary data series (`205 70% 38%`), amber warning (`32 90% 42%`), red destructive (`0 72% 46%`).
- Motion constraint (`DESIGN.md:104`): explicitly forbids infinite float, pulse, bounce, or shimmer animations.
- Current Android drift: `Color.kt:17` comments `DESIGN.md: 167 76% 28%` but sets Material Green `#2E7D32`; `RecordingScreen.kt:149-168` uses an infinite pulse animation; `Type.kt` aliases `FontFamily.SansSerif` as `InterFontFamily` without bundling Inter font assets; light theme only (`Theme.kt`, `DESIGN.md:66-68`).

---

## 5. Host Machine Environment (Relevant to RE & Android)

| Component | Value | Classification |
|---|---|---|
| OS / Arch | Windows (`win32 x64`, `PROCESSOR_ARCHITECTURE=AMD64`) | DIRECT (High) |
| JDK | Microsoft OpenJDK `17.0.21.1+2-LTS` (`C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot`) | DIRECT (High) |
| Node / npm | `v22.23.5` / `10.9.9` | DIRECT (High) |
| Python | `3.13` (`PIL 12.3.0`, `cv2 5.0.0`, `numpy 2.2.2`, `skia 144.1`, `matplotlib 3.10.6`) | DIRECT (High) |
| Android SDK | `C:\Users\Yash\AppData\Local\Android\Sdk` (build-tools `34.0.0`, `35.0.0`, `36.0.0`, `36.1.0`, `37.0.0`) | DIRECT (High) |
| System Images | `android-34/google_apis_playstore/arm64-v8a`, `android-37.0/google_apis_playstore_ps16k/x86_64`, `android-37.1/google_apis_playstore_ps16k/x86_64` | DIRECT (High) |
| AVD | `TFY_Acceptance_Pixel` (Pixel 7, `1080x2400`, `420dpi`, `x86_64`, API 37.0 Play Store 16KB, 2048 MB RAM) | DIRECT (High) |
| Free Disk (`C:`) | ~21.5 GiB (`23,066,341,376` bytes at start of session) | DIRECT (High) |

---

## 6. Unknowns at Baseline

- Live Supabase deployment state (whether migrations `20261211*` are applied remotely).
- Remote Render worker availability and Edge Function secrets.
- Whether `future-you-android` Gradle build/tests and backend Vitest/unittest suites pass currently (no builds/tests executed in read-only Phase 0).
- Whether `backend/ai_engine` Python packages and Whisper model weights are cached locally.
