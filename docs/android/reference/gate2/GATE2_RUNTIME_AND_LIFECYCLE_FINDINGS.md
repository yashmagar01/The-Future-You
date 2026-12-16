# Gate 2 Runtime and Lifecycle Findings

**Document ID:** `G2-DOC-008`  
**Device:** `vivo V2140` (`<REAL_DEVICE_SERIAL_REDACTED>`, Android 12 / API 31, `arm64-v8a`)  
**Process:** `ai.regainapp` (PID `7148` primary process; secondary child `7942` briefly seen during launch)  
**Test Window:** `2026-12-14 22:05:37` to `22:31:16` IST (~26 minutes active observation)

---

## 1. Stability & Crash Audit (`logcat_real_full_redacted.txt`)

| Metric | Value | Evidence |
|---|---|---|
| Filtered logcat lines analyzed | `10,224` | `G2-LOG-003` (`runtime_summary.txt`) |
| `FATAL EXCEPTION` / `AndroidRuntime` crashes | **`0`** | `G2-LOG-003` |
| `ANR in` / ANR events (physical device) | **`0`** *(contrast: emulator had SystemUI ANRs under 2 GB cold boot)* | `G2-LOG-003` |
| RevenueCat network error log entries | `66` (`Unable to resolve host "api.revenuecat.com"` + `unexpected end of stream`) | `G2-LOG-001`, `G2-LOG-003` |
| Firebase Crashlytics settings error | `IOException: unexpected end of stream` / `EOFException` | `G2-LOG-003` |
| Play Store RPC warning (`Finsky`) | `ItemStore: getItems RPC failed for item ai.regainapp` (expected on re-signed merged APK) | `G2-LOG-001` |
| Resource package ID error | `E ai.regainapp: No package ID 6b found for ID 0x6b0b0013` (merged APK / dynamic resource warning) | `G2-LOG-001` |
| Unredacted secret check (`AIza` / `$RCAnonymousID:` / `analytics-android-`) | **`0 / 0 / 0`** | `G2-LOG-003` |

**Offline/DNS resilience observation:** Even while `api.revenuecat.com` and Firebase Crashlytics failed DNS/stream resolution during initial launch and throughout the session, the app **gracefully stayed functional** — cold start took longer (~30s total from `am start` until `short_onboarding` rendered; `WaitTime: 10184ms` caused `rea start-adb-app` to fail with `unsupported_target`), and `SCR-29` still displayed fallback hardcoded/cached INR plans (`₹199/year`, `₹99/month`).

---

## 2. Frame Performance & Memory Telemetry

| Metric | Early `short_onboarding` (ExoPlayer) | Cumulative Full Session (Particle Story + `regaFloat` + Paywall) |
|---|---|---|
| Total frames rendered | `1,128` | `79,058` |
| Janky frames | `56` (**`4.96%`**) | `26,331` (**`33.31%`**) |
| Janky frames (legacy) | `48` (`4.26%`) | `38,126` (`48.23%`) |
| 50th percentile frame time | `14 ms` | **`27 ms`** |
| 90th percentile frame time | `26 ms` | **`38 ms`** |
| 95th / 99th percentile | N/A | `38 ms` / `42 ms` |
| 50th / 90th GPU percentile | `11 ms` / `20 ms` | `16 ms` / `20 ms` |
| `Slow issue draw commands` | N/A | **`26,112`** |
| `Slow UI thread` / `Slow bitmap uploads` | N/A | `3,785` / `9` |
| `Number Missed Vsync` | N/A | `351` |
| Memory: `TOTAL PSS` / `TOTAL RSS` / `SWAP PSS` | N/A | **`155,249 KB` (~152 MB)** / **`222,172 KB` (~217 MB)** / `23,741 KB` |
| Breakdown: Java Heap / Native Heap / Graphics | N/A | `21.6 MB` / `30.1 MB` / `23.0 MB` |
| `Views` / `ViewRootImpl` / `Activities` / `WebViews` | N/A | `16` / `1` / `1` / `0` |

**Performance diagnosis:**
- Compose kept the View hierarchy tiny (`16` views, `1` Activity, `0` WebViews) and GPU work light (`16ms` p50).
- However, CPU/render-thread draw command submission (`Slow issue draw commands: 26,112`) jumped jank from **`4.96%`** to **`33.31%`** (`p50=27ms`, below 60fps!) during the particle-heavy `exam_story` Canvas beats and continuous `JankTracker` spam (`~10k` lines in logcat).
- **Direct engineering lesson for The Future You:** Do NOT ship continuous full-screen particle Canvas loops on mid-range Android devices. Use short GPU-composited `graphicsLayer` transforms, `Crossfade`, and bounded Lottie/VectorDrawable clips.

---

## 3. Lifecycle Test Cases Executed

| Test ID | Scenario | Steps | Observed Result | Classification |
|---|---|---|---|---|
| `LC-01` | Modal sheet Back dismissal | Open `"Why these permissions?"` (`SCR-36`) -> `KEYCODE_BACK` | Sheet dismissed cleanly back to `SCR-35`; rotating trust footer resumed normally | `VERIFIED_RUNTIME` (`G2_REAL_LIFECYCLE_001`) |
| `LC-02` | Hard Back interception | On `SCR-35` -> `KEYCODE_BACK` | Stayed on `SCR-35`; no accidental return to paywall or onboarding questions | `VERIFIED_RUNTIME` (`G2_REAL_LIFECYCLE_002`) |
| `LC-03` | Background -> Foreground resume | On `SCR-35` -> `KEYCODE_HOME` -> sleep 3s -> `am start` | OS logged `"Activity not started, its current task has been brought to the front"`. Exact `SCR-35` state, PID `7148`, and `regaFloat` motion preserved. Zero crash/reset. | `VERIFIED_RUNTIME` (`G2_REAL_LIFECYCLE_003`) |
| `LC-04` | Tap during transition / animation | Rapid `Continue` tap on `SCR-26` (`041`) shortly after selecting `4 hr` | First tap did NOT advance while dot-ring animation/reveal settled; retry succeeded cleanly without crash or double-skip | `VERIFIED_RUNTIME` (`G2_REAL_ONBOARDING_040..042`) |
| `LC-05` | Notification side effect on skip | Tap `"Skip the offer"` (`SCR-30`) | Heads-up countdown notification posted (`"2:58:05 left to avail welcome offer"`) without runtime prompt on API 31 | `VERIFIED_RUNTIME` (`G2_REAL_ONBOARDING_047`) |
| `LC-06` | Mascot tap idempotence | Tap `regabubbleonright` (`047`) and `Uc.j` (`050`) | No-op, no glitch, animation stayed synchronized | `VERIFIED_RUNTIME` (`G2_REAL_MASCOT_001..002`) |
| `LC-07` | Device rotation | Not triggered | Skipped to avoid altering user's phone orientation settings; app stayed portrait across entire session | `NOT_TESTABLE` |
| `LC-08` | Process death / `am kill` recreation | Not triggered | Skipped safely to preserve clean onboarding inspection state | `NOT_TESTABLE` |
| `LC-09` | Airplane / forced offline toggle | Not triggered | Would alter physical device radio; passive DNS errors already showed graceful fallback behavior | `NOT_TESTABLE` |
| `LC-10` | Animate-off / background pause | Not measurable directly while screen off | Cannot verify frame stopping without Choreographer/frame trace while backgrounded | `NOT_TESTABLE` |

---

## 4. Network & Telemetry Observations (Passive Only)

No MITM, certificate bypass, or packet interception was performed. Only passive app logcat output was examined:
- RevenueCat (`api.revenuecat.com`) attempted offerings, customer info, subscriber attribute sync, and entitlement mapping on cold start and resume (`66` error lines on DNS failure).
- Firebase Crashlytics attempted settings fetch (`EOFException`).
- `Finsky` attempted Play Store item lookup (failed on re-signed APK).
- Emulator logcat (`ev_629fe03d...`) previously showed a Segment analytics shared-prefs file reference (`analytics-android-<REDACTED>.xml`).
- **Takeaway:** SDK initialization noise on cold start slowed first-screen arrival; The Future You should defer non-critical analytics/billing init off the first-frame critical path.
