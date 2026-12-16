# Gate 3 Closure Corrections (Gate 2 Addendum)

**Document ID:** `G3-DOC-001`  
**Date:** 2026-12-14 (`23:32` IST)  
**Mode:** Read-only verification addendum. Zero application source files, Gradle files, backend files, database schemas, or APK binaries were modified.  
**Device identifier:** `<REAL_DEVICE_SERIAL_REDACTED>` (`vivo V2140`, Android 12 / API 31, `arm64-v8a`)

This document formally reconciles and corrects 10 factual/wording gaps identified during Gate 2 review prior to Gate 3 implementation authorization.

---

## 1. Permission-Grant Timeline & Current Device State

Earlier Gate 2 reports stated "zero intrusive permissions granted" — that was true **only** for the initial pre-permission pass (`22:05–22:31` IST). The user subsequently granted permissions on the device so post-permission runtime testing could proceed.

### Exact Verified Timeline (`2026-12-14` IST)
| Time Window (IST) | Event | Intrusive Permission State |
|---|---|---|
| `22:05:04` | Fresh install of `ai.regainapp` (`78.4.2204`, `versionCode=2204`) | Normal install-time permissions only; `BIND_ACCESSIBILITY_SERVICE` recorded an AppOps entry around install time (`+1h27m43s` prior to `23:32` check) without enabling the service |
| `22:05–22:31` | Initial Gate 2 runtime pass (`SCR-01..36`) | Zero intrusive permissions enabled; `dumpsys package` verified `PACKAGE_USAGE_STATS` and `SYSTEM_ALERT_WINDOW` not granted |
| `~22:34` | User granted `SYSTEM_ALERT_WINDOW` (`rejectTime=+58m49s`, `allow time=+58m40s` before `23:32`), `GET_USAGE_STATS`, and battery optimization exemption | Special AppOps active |
| `22:39:42–23:09:03` | Post-permission runtime pass (`G2-DOC-012`: Home, 4 tabs, Profile, Settings, Focus Overlay) | Active under user-granted permissions (`GET_USAGE_STATS` last used ~`23:12` IST) |
| `23:32` | Read-only closure verification (no uninstall, no revocation) | Unchanged from table below |

### Live Permission Verification (`23:32` IST, read-only)
| Permission / Mechanism | Authoritative Source | Current State | Clarification |
|---|---|---|---|
| `PACKAGE_USAGE_STATS` | `cmd appops get ai.regainapp` | **`allow`** (`time=+20m33s ago`) | `dumpsys package` prints `granted=false` because Android tracks this special permission via AppOps, not runtime grant flags |
| `SYSTEM_ALERT_WINDOW` | `cmd appops get ai.regainapp` | **`allow`** (`time=+58m40s ago`) | Same AppOps reporting distinction (`dumpsys package` prints `granted=false`) |
| Battery optimization exemption | `dumpsys deviceidle whitelist` | **Active** (`user,ai.regainapp,10032`) | Exempt from Doze background restrictions |
| `BIND_ACCESSIBILITY_SERVICE` | `cmd appops` + `settings get secure enabled_accessibility_services` + `dumpsys accessibility` | AppOps entry `allow` (`+1h27m43s`), **service NOT enabled** (`null`, `Enabled services:{}`, `Bound services:{}`) | App is not currently bound as an Accessibility Service |
| Notification Listener | `settings get secure enabled_notification_listeners` | **NOT enabled** | `ai.regainapp` absent from listener list |
| Device Admin | `dumpsys device_policy` (with surrounding context) | **NOT an active admin** | Entry `18: ai.regainapp` appeared inside a generic system package array alongside `com.vivo.imanager`, `com.google.android.gm`, `com.bbk.cloud` |
| `POST_NOTIFICATIONS` | API 31 device (`targetSdk=36`) | Auto-allowed pre-API 33 | No runtime prompt on Android 12 |

---

## 2. Performance Conclusions Correction (`gfxinfo`)

**Previous overstatement:** Earlier wording implied ReGain's particle Canvas beats alone caused `33.31%` jank.  
**Corrected factual statement:** Both `gfxinfo_real.txt` (`79,058` frames, `33.31%` jank, p50 `27ms`, p90 `38ms`, `26,112` slow draw commands) and `gfxinfo_postperm.txt` (`135,555` frames, `32.77%` jank, p50 `26ms`, p90 `36ms`, `42,122` slow draw commands) are **cumulative, unreset process-lifetime counters** aggregated across:
- `short_onboarding` ExoPlayer video (`1,128` frames, `4.96%` jank, p50 `14ms` snapshot early in launch),
- `exam_story` Canvas particle scenes,
- `regaFloat` transitions,
- `FTOverlayActivity` aurora backdrop and countdown timers,
- PRO banner shimmer animations and screen transitions,
- **Measurement confounder:** concurrent `adb shell screenrecord` encoding and `uiautomator dump` invocations on the same physical phone.

**Correct conclusion:** Continuous animated scenes correlated with elevated cumulative jank and slow draw-command submission (`26,112 -> 42,122`), but **no controlled A/B isolation** (`dumpsys gfxinfo reset` per screen without `screenrecord`) was run. Do not cite `33.31%` as isolated proof against one single animation.

---

## 3. Memory Conclusions Correction (`meminfo`)

**Previous overstatement:** Post-permission summary implied `Activities: 6` proved retained Activity leaks.  
**Corrected factual statement:** `meminfo` captured an aggregate increase from:
- Onboarding pass (`meminfo_real.txt`): `155,249 KB` PSS / `222,172 KB` RSS / `1` Activity / `16` Views / `1` ViewRootImpl
- Post-permission pass (`meminfo_postperm.txt`): `448,463 KB` PSS / `452,644 KB` RSS / `6` Activities / `111` Views / `8` ViewRootImpl (`Native Heap: 150 MB`, `Graphics: 112 MB`, `Java Heap: 51 MB`)

**Important limitation:** No Java heap dump (`am dumpheap` / `.hprof`), MAT analysis, or LeakCanary trace was performed. Therefore, the `293 MB` PSS growth and `6` live Activities represent a **measured resource-growth observation and retention risk signal**, **NOT a proven memory leak**. Expected contributors may include cached textures/ExoPlayer buffers, multiple overlay/window roots, legitimate back-stacked Activities, or non-collected finished instances.

---

## 4. Git Status Clarification

Earlier summaries said "zero tracked changes." Precisely:
- **Tracked files modified:** `0` (`git diff --stat` is empty).
- **Untracked deliverables present:** `?? docs/android/` (contains all Gate 1, Gate 2, and Gate 3 Markdown documentation).
- **Locally ignored raw evidence:** `.reverse-engineering/` is excluded via `.git/info/exclude` (tracked `.gitignore` untouched). All raw captures, logs, decompilations, and helper scripts remain preserved on disk.

---

## 5. Active Branch (`regain-1`) & Relationship to `main`

Verified read-only via `git branch -vv`, `git merge-base main regain-1`, and `git diff --stat main..regain-1`:
- **`regain-1`** -> `5d705db23b604a2a63f995cc41efda3a9e0e7c33` (`Merge pull request #30 from yashmagar01/play-polish-ux`)
- **`main` / `origin/main` / `origin/HEAD`** -> **`5d705db23b604a2a63f995cc41efda3a9e0e7c33`** (identical commit)
- **`git merge-base main regain-1`** -> `5d705db23b604a2a63f995cc41efda3a9e0e7c33`
- **`git diff --stat main..regain-1`** -> **empty (0 lines diff)**

**Why `regain-1` exists in the repo:** Branching convention in this repo previously used `regain/next-phase` (`0f780ba`, merged via PR #31), `backup/Regain-before-main-integration` (`7a50b9c`, tracking `origin/Regain`), and `integration/regain-main` (`35299f5`). `regain-1` was created cleanly at `main` (`5d705db`) with zero divergent commits yet.

**Recommended implementation baseline:** Use `main` (`5d705db`) — equivalently `regain-1` today — as the baseline, and confirm whether Gate 3 edits should land directly on `regain-1` or on a new dedicated branch (e.g., `feat/android-p0-fixes`). No branches were deleted, renamed, or merged.

---

## 6. Physical Device Serial Redaction

All 20 occurrences of the full physical ADB serial string across 10 shareable Markdown files in `docs/android/reference/gate2/` have been replaced with `<REAL_DEVICE_SERIAL_REDACTED>`. Zero occurrences remain in `docs/android/reference/`. Raw forensic files under ignored `.reverse-engineering/` remain untouched to preserve original evidence integrity.

---

## 7. Secret-Scan Scope & Wording Correction

Previous reports used overly broad phrases like "zero secrets exposed." **Exact factual statement:**

The automated regex scan executed across `docs/android/reference/gate2/*.md` and `docs/android/reference/gate3/*.md` checked **only** these 5 patterns:
1. `@gmail\.com`
2. `AIza[0-9A-Za-z_\-]{20,}`
3. `\$RCAnonymousID:[0-9a-fA-F]{6,}`
4. `analytics-android-[A-Za-z0-9]{10,}`
5. Exact physical ADB serial string

**Explicit limitations of this scan:**
- It does **not** prove universal absence of sensitive data.
- It does **not** scan non-Gmail email domains, arbitrary usernames/display names, bearer JWT formats outside those patterns, or pixel text inside PNG/MP4 binaries.
- Unredacted raw evidence (`rea_logcat_launch_20261214_162514.json`) remains inside locally ignored `.reverse-engineering/` and must not be committed or shared externally without separate scrubbing.

---

## 8. APK Installation & Current Device Verification

Verified read-only (`adb devices`, `dumpsys package ai.regainapp`):
- Device connected in `device` state (`<REAL_DEVICE_SERIAL_REDACTED>`).
- `ai.regainapp` remains installed:
  - `codePath=/data/app/~~wngy2ycopgd0cPdWD9kMbQ==/ai.regainapp-1veD0cH67kaj0gi01XRHtA==`
  - `versionName=78.4.2204`, `versionCode=2204`, `minSdk=24`, `targetSdk=36`
  - `firstInstallTime=2026-12-14 22:05:04`, `lastUpdateTime=2026-12-14 22:05:04`
- Local APK SHA-256 unchanged: `9457959594a2668c5339483aec03b0d23514cd201eb336bf95d44025b81d79a3`.
- **No uninstall or permission revocation was executed.** Confirm whether all `.reverse-engineering/gate2/` evidence is backed up / sufficient before uninstalling `ai.regainapp` or revoking `GET_USAGE_STATS` / `SYSTEM_ALERT_WINDOW` / battery exemption.

---

## 9. Independent Audit of All 11 Future You Bugs

Completed independently in [GATE3_BUG_REPRODUCTION_MATRIX.md](GATE3_BUG_REPRODUCTION_MATRIX.md). Key corrections discovered on re-reading exact source lines:
- `FY-BUG-04` (`phase1StructureScore` vs `validatedStructureScore`) is a **deliberate calibration gate** in `scoring.js:160-181`, NOT a blind typo rename.
- `FY-BUG-06` (`allowBackup="true"`) interacts differently across API levels: `backup_rules.xml` (`fullBackupContent`, API <= 30) uses an `<include>` allowlist (omitting `future_you_auth.preferences_pb`), whereas `data_extraction_rules.xml` (API 31+) `<cloud-backup>` uses an `<exclude>` blocklist (leaving `future_you_auth.preferences_pb` **exposed to cloud backup**!).
- `FY-BUG-11` (`Color.kt:16-17`): exact RGB hex for `HSL(167, 76%, 28%)` computed via Python `colorsys` is **`#117E66`** (`rgb(17, 126, 102)`), not `#117D66`.

---

## 10. Implementation Target Clarification

The repository contains **three separate client codebases** (NOT interchangeable) plus one shared backend — detailed in [GATE3_CURRENT_ARCHITECTURE_BASELINE.md](GATE3_CURRENT_ARCHITECTURE_BASELINE.md):
- **`future-you-android/`** (`com.yash.futureyou`, 36 main + 2 test `.kt` files): **Active native Android implementation target** (wired to `backend/local-processor`, Supabase Auth, Room, Hilt, WorkManager dependency present).
- **`android/`** (`com.thefutureyou.app`, 23 `.kt` files, single WIP commit `345170a`): **Stale ReGain-inspired prototype** — do NOT build on this.
- **`frontend/`** (`yash-reflections-frontend` v1.7.0, React 18 + Vite + TS): **Separate web product** (Play, Learn, Companion, Record, Analysis) — do NOT mix with Android rebuild unless explicitly scoped.
- **`backend/local-processor/`** (`yash-ai-local-processor` v1.5.0, Express + Whisper/Python + Transformers.js + Gemini): **Shared backend API** used by both web and `future-you-android/`.
