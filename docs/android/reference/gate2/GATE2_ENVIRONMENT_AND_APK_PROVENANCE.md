# Gate 2 Environment and APK Provenance

**Document ID:** `G2-DOC-003`  
**Target Package:** `ai.regainapp` (`78.4.2204`, `versionCode=2204`)  
**Primary Test Device:** Physical `vivo V2140` (`<REAL_DEVICE_SERIAL_REDACTED>`, Android 12 / API 31, `arm64-v8a`)  
**Supersedes Emulator Run:** Emulator `TFY_Acceptance_Pixel` (`emu64xa16k`, API 37) was stopped after the user instructed testing on the connected physical device (`<REAL_DEVICE_SERIAL_REDACTED>`).  
**Date:** 2026-12-14 (IST)

---

## 1. Authoritative Input APK Provenance

| Property | Value | Evidence |
|---|---|---|
| Path | `com.javiersantos.mlmanager/ai.regainapp_v78.4.2204_merged.apk` | `G2-TEST-001` |
| File size | `94,136,840` bytes | `ev_96ae7750...` |
| SHA-256 | `9457959594a2668c5339483aec03b0d23514cd201eb336bf95d44025b81d79a3` | `G2-TEST-001` (unchanged post-Gate 2) |
| Duplicate APKs in `.reverse-engineering/` | None (0 other `.apk` files) | `G2-TEST-001` |
| Package / version | `ai.regainapp` / `78.4.2204` (`versionCode=2204`) | `dumpsys package`, `ev_e7755af2...` |
| SDK range | `minSdk=24`, `targetSdk=36`, `compileSdk=36` | `dumpsys package`, `G2-RES-001` |
| Native ABI | `arm64-v8a` | `G2-RES-001` |
| Signing schemes (`apksigner`) | v1=false, v2=true, v3=true, v3.1=false, v4=false | `G2-TEST-002` |
| Signing certificate subject | `C=VN, O=Universal Anti-Split, CN=Universal Anti-Split` | `G2-TEST-002` |
| Signing certificate SHA-256 | `50910ea0b64afdb7452918c097a8e5a80b999a90a95bb26bef6999a6b5595d7d` | `G2-TEST-002` |
| Provenance assessment | **Merged from split APKs and re-signed.** Not Play Store developer-signed. Behavior may differ from Play Store installs (e.g., `Finsky ItemStore: getItems RPC failed for item ai.regainapp`, resource warning `No package ID 6b found for ID 0x6b0b0013`, Apktool 3.0.3 `Repeated type spec` error). | `G2-LOG-002`, `G2-TEST-002` |

---

## 2. Host & Repository Baseline

| Property | Value |
|---|---|
| Host OS / Shell | Windows, PowerShell 5.1 |
| Git branch | `regain-1` (changed from `main` in Gate 1) |
| HEAD SHA | `5d705db23b604a2a63f995cc41efda3a9e0e7c33` |
| Tracked working tree changes | None (`git diff --stat` empty; only untracked `docs/android/`) |
| Ignored analysis directory | `.reverse-engineering/` (excluded via `.git/info/exclude`; tracked `.gitignore` untouched) |
| REA CLI | `rea-agents@7.1.0` (REA MCP not registered in `mcp_config.json`; CLI used directly) |
| ADB | `37.0.0-14910828` (`C:\Users\Yash\AppData\Local\Android\Sdk\platform-tools\adb.exe`) |
| JDK | Microsoft OpenJDK `17.0.21.1+2-LTS` |
| JADX | Standalone `1.5.6`; REA JAR `jadx-headless-mcp-0.8.0-all.jar` (SHA-256 `4b9a01c23845c123c217840182d2b5f2c26a7ca20dec3d08810b310fc80a2372`) |
| Apktool | `3.0.3` (failed on merged APK type-spec) and `2.12.1` (succeeded exit 0 with drawable/style ignore warnings) |
| Media tooling | `ffmpeg` / `ffprobe` (`N-128251-g6d1bfd7609-20261031`), Python Pillow + NumPy |

---

## 3. Runtime Device Comparison

| Property | Physical Device (Primary) | Emulator (Superseded) |
|---|---|---|
| Serial | `<REAL_DEVICE_SERIAL_REDACTED>` | `emulator-5554` (`TFY_Acceptance_Pixel`) |
| Model / Brand | `V2140` / `vivo` (`product:2131i`) | `emu64xa16k` |
| Android / API | Android `12` / API `31` | Android `17` / API `37` |
| Build ID / Patch | `SP1A.210812.003` / `2025-01-01` | Play Store image |
| ABI list | `arm64-v8a,armeabi-v7a,armeabi` (native ARM64) | `x86_64,arm64-v8a` (`libndk_translation.so`) |
| Physical size | `720x1600` | `1080x2400` |
| Density (physical / override) | `300 dpi` / `288 dpi` (**`1.8 px/dp`** -> `400 dp x 888.9 dp`) | `420 dpi` (`2.625 px/dp`) |
| Navigation bar | 3-button bar (`action_bar_root` clips at `y=1475`) | Gesture / standard |
| Free storage | `21G` free on `/data/user/0` (of `48G`) | Sufficient |
| Pre-installed `ai.regainapp` | No (fresh install via `rea install-adb-package`) | No |
| REA device evidence ID | `ev_cdbf9657782b9bb151df97ec175fc13d0a8f398f7bf9e77911e46cac47a11e6e` | `ev_328eb3d570a42b0639a7323d622f3efaa31c31e4d339a791db3dd795207f4730` |
| REA display evidence ID | `ev_7abf731072990ed8254a6cf91f83ecdebdebb64a631e0677feb2bb20d1037316` | `ev_3de14b9dab979f633a2175b7c840d21017a4441ba2acf928e03c2ffbda52e074` |
| REA install evidence ID | `ev_96ae7750cdd2baf2b25c323b6f72244d690cc6a6a8b15637742f0b55caeb3229` | `ev_4dd5d93ae516563cff3a902fb12ea9e2743d147a77217e13000e25527f20e568` |
| REA launch result | `unsupported_target` (`am start -W` reported `Status: timeout` at `WaitTime: 10184ms`; app finished loading afterward) | `provider_timeout` (30s) with SystemUI ANR loop |
| `POST_NOTIFICATIONS` behavior | Auto-granted at install time on API 31 (no runtime prompt) | Prompted runtime dialog on API 37 |

**Important environment caveat:** Testing on a physical personal phone (`<REAL_DEVICE_SERIAL_REDACTED>`) introduces one unrelated floating overlay widget visible on screen edge in captures (not part of `ai.regainapp`'s UIAutomator tree) and precluded granting intrusive system permissions, signing into Google, or toggling device-wide airplane mode.

---

## 4. Security & Permission Verification Post-Session

Install-time / normal permissions granted (from `dumpsys package ai.regainapp`, `G2-LOG-004`):
- `INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `RECEIVE_BOOT_COMPLETED`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `USE_FULL_SCREEN_INTENT`, `SCHEDULE_EXACT_ALARM`, `VIBRATE`, `QUERY_ALL_PACKAGES`, `WAKE_LOCK`, `BILLING`, `RECEIVE`, `AD_ID`, `ACCESS_ADSERVICES_*`, `BIND_GET_INSTALL_REFERRER_SERVICE`, `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.

**Intrusive permissions NOT granted:**
- Accessibility Service: NOT granted.
- Usage Access (`PACKAGE_USAGE_STATS`): NOT granted.
- Overlay (`SYSTEM_ALERT_WINDOW`): NOT granted.
- Notification Listener: NOT granted.
- Device Administrator: NOT granted.
- No Google account signed in, no payment initiated, no security warning bypassed.

**Note on APK network security config:** `res/xml/network_security_config.xml` trusts `user` certificates on `regainapp.ai` (`VERIFIED_STATIC`). Do NOT copy this pattern to The Future You production builds.

**Security warning note:** `ai.regainapp` remains installed on `<REAL_DEVICE_SERIAL_REDACTED>` in unauthenticated, pre-permission state after Gate 2 returned the device to Launcher. Uninstall via `adb -s <REAL_DEVICE_SERIAL_REDACTED> uninstall ai.regainapp` if no further inspection is needed.

---

## 5. Redaction Verification

All Gate 2 redacted logs (`logcat_real_launch.txt`, `logcat_real_full_redacted.txt`) were scanned by `.reverse-engineering/gate2/summarize_runtime.py`:
- `AIza...` Google API key occurrences: `0`
- Unredacted `$RCAnonymousID:<hex>` occurrences: `0`
- Unredacted `analytics-android-<token>` occurrences: `0`

Unredacted emulator logcat (`rea_logcat_launch_20261214_162514.json`) stays strictly in ignored `.reverse-engineering/` and its analytics prefs filename token is redacted in all Markdown reports.
