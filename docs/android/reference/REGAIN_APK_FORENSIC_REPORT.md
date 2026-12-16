# ReGain APK Forensic Report (`ai.regainapp` v78.4.2204)

**Evidence ID:** `APK-FORENSIC-001`  
**Analyzed:** 2026-12-14T14:53Z–15:20Z (UTC)  
**Target File:** `com.javiersantos.mlmanager/ai.regainapp_v78.4.2204_merged.apk` (preserved unmodified; read-only inspection)

---

## 1. Authoritative Identity & Verification

| Property | Expected | Observed | Tool / Status | Classification |
|---|---|---|---|---|
| Package name | `ai.regainapp` | `ai.regainapp` | `aapt2`, REA `inspect_android_package`, Apktool 2.12.1 | DIRECT (High) |
| Version name | `78.4.2204` | `78.4.2204` | `aapt2`, REA `inspect_android_package`, Apktool 2.12.1 | DIRECT (High) |
| Version code | `2204` | `2204` | `aapt2`, REA `inspect_android_package`, Apktool 2.12.1 | DIRECT (High) |
| File size | — | `94,136,840` bytes (`89.78 MiB`) | PowerShell `Get-Item` | DIRECT (High) |
| Last modified (UTC) | — | `2026-12-14T14:41:25.2926111Z` | PowerShell `Get-Item` | DIRECT (High) |
| SHA-256 | `9457959594a2668c5339483aec03b0d23514cd201eb336bf95d44025b81d79a3` | `9457959594a2668c5339483aec03b0d23514cd201eb336bf95d44025b81d79a3` | `Get-FileHash SHA256` (**exact match**) | DIRECT (High) |
| ZIP integrity | Readable | Valid (`testzip()` returned `None`, 0 corrupt entries) | Python `zipfile` | DIRECT (High) |
| `minSdk` / `targetSdk` / `compileSdk` | `24` / `36` / `36` | `24` / `36` / `36` (Android 16) | `aapt2 dump badging`, REA `inspect_android_package` | DIRECT (High) |
| Application label | — | `\u00a0Regain` (leading non-breaking space) | `aapt2 dump badging`, `strings.xml` | DIRECT (High) |

---

## 2. Signing & Provenance Verification (`apksigner`)

Tool: `C:\Users\Yash\AppData\Local\Android\Sdk\build-tools\36.0.0\apksigner.bat verify --verbose --print-certs` (exit 0)

| Field | Value | Classification |
|---|---|---|
| Overall verification | `Verifies` | DIRECT (High) |
| v1 (JAR signing) | `false` | DIRECT (High) |
| v2 (APK Signature Scheme v2) | `true` | DIRECT (High) |
| v3 (APK Signature Scheme v3) | `true` | DIRECT (High) |
| v3.1 / v4 / SourceStamp | `false` / `false` / `false` | DIRECT (High) |
| Number of signers | `1` | DIRECT (High) |
| Signer #1 DN | `C=VN, O=Universal Anti-Split, CN=Universal Anti-Split` | DIRECT (High) |
| Signer #1 cert SHA-256 | `50910ea0b64afdb7452918c097a8e5a80b999a90a95bb26bef6999a6b5595d7d` | DIRECT (High) |
| Signer #1 key | RSA 2048-bit | DIRECT (High) |

**Provenance Limitation (CRITICAL):** This APK is **not** signed with ReGain's original Play Store developer key. It was merged from split APKs and re-signed using **Universal Anti-Split** (`com.android.vending.merged.merged__` and `com.android.vending.merged` metadata also present in `AndroidManifest.xml`). The merge also left duplicate `RES_TABLE_TYPE_SPEC_TYPE` chunks for `drawable` and `style` in `resources.arsc`, causing Apktool `3.0.3` to fail while Apktool `2.12.1` skips the duplicate specs with warnings. Authenticity relative to the original Google Play release cannot be cryptographically established from this file alone.

---

## 3. Archive Inventory Summary

Complete member-level JSON inventory (path, compression type, compressed/uncompressed sizes, CRC-32, SHA-256 for DEX/lib/raw/font/META-INF/peeps manifest) is persisted at `.reverse-engineering/regain-78.4.2204/meta/zip_inventory.json`.

| Metric | Preliminary Expectation | Verified Count | Classification |
|---|---:|---:|---|
| Total ZIP entries | 5,394 | **5,394** | DIRECT (High) |
| Uncompressed total size | — | `108,781,063` bytes (`103.74 MiB`) | DIRECT (High) |
| `res/` entries | 4,270 | **4,270** | DIRECT (High) |
| `assets/` entries | 882 | **882** | DIRECT (High) |
| `META-INF/` entries | — | **165** | DIRECT (High) |
| Root entries | — | **48** | DIRECT (High) |
| `google/` / `kotlin/` / `io/` / `lib/` / `okhttp3/` / `firebase/` / `org/` | — | 10 / 7 / 5 / 3 / 2 / 1 / 1 | DIRECT (High) |
| DEX files | 4 | **4** (`classes.dex` .. `classes4.dex`) | DIRECT (High) |
| `res/raw/` files | — | **890** | DIRECT (High) |
| `res/raw/*.lottie` (dotLottie ZIPs) | 58 ("Lottie files") | **54** `.lottie` ZIPs + **27** Lottie `.json`s = **81** total Lottie animations (+ 10 non-Lottie data `.json`s) | DIRECT (High) |
| `res/font/` files | 16 | **16** | DIRECT (High) |
| `assets/peeps/` files | ~174 components | **314** entries (`manifest.json` declares 174 components; 312 `.svg`, 1 `.json`, 1 `.backup`) | DIRECT (High) |

### 3.1 `res/raw/` Extension Breakdown
`.mp3`: 653, `.ogg`: 56, `.lottie`: 54, `.xml`: 50, `.json`: 37 (27 Lottie + 10 data), `.m4a`: 18, `.wav`: 11, `.mp4`: 7, `.binarypb`: 1, `.pem`: 1, `.js`: 1, no extension: 1.

### 3.2 `assets/` Top-Level Breakdown
- `assets/io/michaelrocks/libphonenumber/`: 543 files (phone number metadata library)
- `assets/peeps/`: 314 files (Open Peeps SVG avatar component kit)
- `assets/c68/`: 11 SVGs (icons/illustrations for C68 feature)
- `assets/onboarding/`: 6 JSONs (`exam_search_in.json`, `exam_story_reviews.json`, `exam_story_stats.json`, `exam_story_voice.json`, `reinstall_v1_pictures.json`, `reinstall_v1_voice.json`)
- `assets/dexopt/`: 2 baseline profile files
- `assets/AICoach.db`: 217,088-byte pre-populated Room SQLite database (732 `AICoachResponseData` rows)
- `assets/ab_tests.json`: 123 A/B test definitions (`version: 1`, `app: "regain"`)
- `assets/font_licenses/cabinet_grotesk.txt`: ITF Free Font License v2.0 (17 Aug 2026)
- `assets/ob_hammer/scene.html`: 913,030-byte Three.js r128 (MIT) WebView 3D offer scene
- `assets/study_streak/sound_manifest.json`: Streak celebration audio/haptic cue timings
- `assets/logback.xml`: Logging config

---

## 4. DEX Inventory

| File | Uncompressed Bytes | SHA-256 | DEX Class Defs |
|---|---:|---|---:|
| `classes.dex` | `12,780,408` | `c637555acbe39a0bb217adb8493ca926cc927726c7005aecc6f27a1d5123e388` | 13,442 |
| `classes2.dex` | `287,264` | `40bc415637a4ac42146186a95d8122a7b0dc50bb8263195d4b5612032a9d030d` | 153 |
| `classes3.dex` | `11,172,484` | `57479f6bd406e29ed893f17c9a405239be7efbb1a24d0c7332d15c1198b3651d` | 11,421 |
| `classes4.dex` | `8,482,236` | `bc31ca36320440b6c5e428c6ba960161b5b4de648f387ee2cb41ae53f83b4d20` | 8,558 |
| **Total** | **`32,722,392`** | — | **33,574** |

Note: REA `inspect_android_package` (JADX 0.8.0) reported `class_count: 30,581`; the 2,993 difference reflects synthetic/inner/filtered classes vs. raw DEX `class_defs_size` (33,574). Both figures are retained accurately.

---

## 5. Native Library (`lib/`) & ABI Compatibility Analysis

Only **one ABI** is packaged: `arm64-v8a` (3 shared libraries, all ELF64 little-endian AArch64 `e_machine=183`, `PT_LOAD` alignment `0x4000` = **16 KB page-size aligned**).

| Library | Size (B) | SHA-256 | ELF Align | Origin (INFERRED, High) |
|---|---:|---|---|---|
| `lib/arm64-v8a/libandroidx.graphics.path.so` | 10,096 | `41e9a793c43a0f4fddb19e33f346bace464f30f888ba7b9eaf96294ea115bfb6` | `0x4000` | AndroidX Graphics Path |
| `lib/arm64-v8a/libimage_processing_util_jni.so` | 29,008 | `3e0071afcdc7e321f839e196d266014182f18d0988e4455acc9857a085b2184e` | `0x4000` | AndroidX CameraX image processing |
| `lib/arm64-v8a/libsurface_util_jni.so` | 4,832 | `ee3f0d56f81cc0a301db32dc4fd51274c3216733b4c40172768e38bc5049a265` | `0x4000` | AndroidX CameraX surface util |

**Critical Technology Finding:**
- **No** `librive-android.so` (Rive native runtime absent).
- **No** `libflutter.so`, `libhermes.so`, `libunity.so`, or `libreactnativejni.so`.
- Combined with DEX evidence, ReGain v78.4.2204 is a **100% native Kotlin + Jetpack Compose** Android app.

**Emulator Compatibility Impact (for Gate 2):**
- Host is `AMD64` (`x86_64`). The only installed `arm64-v8a` image (`android-34/arm64-v8a`) cannot use Intel/AMD hardware acceleration on x86_64 hosts.
- Installed AVD `TFY_Acceptance_Pixel` runs `android-37.0/google_apis_playstore_ps16k/x86_64` (16 KB page size — compatible with `0x4000` alignment). Whether this image includes `ndk_translation`/ARM64 binary translation for `arm64-v8a` native libs will be tested directly at Gate 2 when running `adb install`. (Wait: because the 3 `.so` files are pure `arm64-v8a`, if `ndk_translation` is absent, installation will fail with `INSTALL_FAILED_NO_MATCHING_ABIS` unless an API 34/35/36 Google Play `x86_64` image with `ndk_translation` or a physical ARM64 device is used.)
