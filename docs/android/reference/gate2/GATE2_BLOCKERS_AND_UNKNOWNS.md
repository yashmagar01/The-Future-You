# Gate 2 Blockers and Unknowns

**Document ID:** `G2-DOC-011`  
**Target:** `ai.regainapp` (`78.4.2204`), `<REAL_DEVICE_SERIAL_REDACTED>` (`vivo V2140`, Android 12)

---

## 1. Hard Boundaries Blocking Post-Onboarding Runtime Inspection

| Blocker ID | Affected Area | Status | Notes / What Would Be Required |
|---|---|---|---|
| `BLK-01` | **Home Dashboard & Main Navigation** (Flow B) | **RESOLVED** | Explored live post-permissions (`G2-DOC-012`: `Focus`, `Schedule`, `Groups`, `Blocks`, `Day/Week/Month` Progress). |
| `BLK-02` | **Focus Timer & Active Session** (Flow D) | **RESOLVED** | Completed 2-min session + inspected `FTOverlayActivity`, `Focus Music`, `Themes`, `Stop focusing?`, post-session save & delete (`G2-DOC-012`). |
| `BLK-03` | **Profile, Settings & Open Peeps Avatar Builder** (Flow E) | **PARTIALLY RESOLVED** | Profile, Settings (`Add Widgets`, `Sounds`, `Language`, `Privacy Corner`), and **live Open Peeps avatars inside `FTOverlayActivity`** verified (`G2-DOC-012`). `View all` Achievements and Profile avatar editing remain blocked behind Google Sign-In. |
| `BLK-04` | **Focus Groups & `clap/salute/wow` Reaction Runtime** | **STILL BLOCKED** | Joining/entering a live Focus Group requires signed-in account. |
| `BLK-05` | **`loading_rega.lottie` Runtime Trigger** | **STILL BLOCKED** | `Uc.j` loading branch (`z16 == true`) was not triggered during explored flows. |
| `BLK-06` | **`AICoach.db` Runtime Query & Display** | **STILL BLOCKED** | Intervention nudges require triggering an actual blocked-app intercept; `Nc.l.invokeSuspend` skipped by JADX (936 units). |
| `BLK-07` | **Subscription / Purchase Checkout Flow** | **OUT OF SCOPE** | Explicitly prohibited by Gate 2 safety rules. |

---

## 2. Technical & Environmental Unknowns

| Unknown ID | Description | Current Evidence Status | Impact on The Future You |
|---|---|---|---|
| `UNK-01` | **`VID04` (`Uc.j`) vs `VID02` (`exam_story`) float cycle period mismatch:** `U.c.s` decomp specifies `2400ms` reverse (`4.8s` full cycle), matching `VID02` (`~4.5–4.8s`), whereas `VID04` (`5s` clip) showed trough-to-trough `~2.0–2.4s` (`t=0.5s` `962.2` -> `t=2.5s/3.0s` `963.9/963.4`) while matching exact amplitude (`5.62dp` vs `5.80dp`). | `PARTIALLY_VERIFIED` — amplitude verified; exact period on `SCR-33` warrants a longer 10s capture only if needed. | None — Future You defines its own motion token (`2400ms` reverse). |
| `UNK-02` | **Indirect `getIdentifier` usage of legacy orange owl (`mascot_{center,left,right}.lottie`) & `before_after_regain.lottie`:** No direct `R.raw.*` refs found, yet `getIdentifier` exists in DEX. | `UNKNOWN` | None — legacy owl is excluded from Future You anyway. |
| `UNK-03` | **Exact inline `TextStyle` `sp` font sizes & letter spacing** for `exam_story` and `short_onboarding` | `APPROX` pixel line-box heights only (`19.4dp`, `23.9dp`, `52.8dp`) | Low — Future You uses Material 3 type scale + its own brand fonts. |
| `UNK-04` | **Merged/re-signed APK differences vs Play Store binary:** `No package ID 6b found`, `Finsky ItemStore` failure, Apktool 3.0.3 `Repeated type spec`, `am start -W` 10s cold-start timeout | Observed in `G2-LOG-001` / `G2-TEST-002` | None — do not assume ReGain's cold-start latency reflects Play Store AOT-compiled installs. |
| `UNK-05` | **Device rotation, `am kill` process recreation, airplane mode, and background frame-stop verification** | Deliberately skipped to avoid modifying the user's personal physical phone state (`LC-07..10`) | Test these thoroughly on **The Future You** itself in Gate 3 emulator/device QA. |
| `UNK-06` | **Exam-prep `"Yes"` onboarding branch & returning-user flow** | Only `"No"` branch explored on fresh install | Low — onboarding pattern is already completely understood. |
| `UNK-07` | **`POST_NOTIFICATIONS` prompt timing on Android 13+** | Observed on API 37 emulator (before `exam_story`) via earlier run; not triggered on API 31 vivo V2140 (`POST_NOTIFICATIONS` introduced in API 33) | Important for Future You: request `RECORD_AUDIO` / `POST_NOTIFICATIONS` with rationale on API 33+. |
| `UNK-08` | **Uninspected `ob_story_*.ogg` exact mapping & gift-reveal animation implementation** | `47` SFX files exist in `res/raw`; exact trigger table not decompiled | None — Future You will not copy ReGain's story arc or SFX. |
| `UNK-09` | **Unrelated floating overlay visible on physical phone captures** | User's device had a small floating widget on screen edge (outside `ai.regainapp` tree) | Visual noise only; ignored during pixel sampling and XML bounds extraction. |

---

## 3. REA Tooling Limitations Encountered

1. **`rea start-adb-app` (`unsupported_target` on `<REAL_DEVICE_SERIAL_REDACTED>`):** `am start -W` returned `Status: timeout` at `10,184ms` during cold start; REA classified it as non-retryable `unsupported_target` even though the app finished launching cleanly seconds later.
2. **Apktool `3.0.3` failure on merged APK:** Failed with `Repeated type spec: pkgId=0x7f, typeId=0x08, typeName=drawable`; resolved with patched Apktool `2.12.1` (warnings only).
3. **JADX `JadxOverflowException`:** Skipped `Nc.l.invokeSuspend` (936 units); parallel JVMs previously caused Windows paging-file error `1455` (mitigated by running a single `jadx -j 2` JVM at a time).
4. **REA MCP unconfigured:** `rea-agents@7.1.0` CLI worked cleanly; MCP registration in `mcp_config.json` was left untouched to avoid changing unrelated host config.
