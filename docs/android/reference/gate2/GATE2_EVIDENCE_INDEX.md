# Gate 2 Evidence Index

**Document ID:** `G2-DOC-010`  
**Storage Root (ignored via `.git/info/exclude`):** `.reverse-engineering/gate2/` and `.reverse-engineering/regain-78.4.2204/`  
**Target APK:** `com.javiersantos.mlmanager/ai.regainapp_v78.4.2204_merged.apk` (`94,136,840 B`, SHA-256 `9457959594a2668c5339483aec03b0d23514cd201eb336bf95d44025b81d79a3`)

---

## 1. REA Tool Evidence IDs

| Log File (`.reverse-engineering/gate2/logs/`) | REA Evidence ID / Code | Operation | Device |
|---|---|---|---|
| `rea_device_real.json` | `ev_cdbf9657782b9bb151df97ec175fc13d0a8f398f7bf9e77911e46cac47a11e6e` | `inspect_adb_device` | `<REAL_DEVICE_SERIAL_REDACTED>` (`vivo V2140`) |
| `rea_display_real.json` | `ev_7abf731072990ed8254a6cf91f83ecdebdebb64a631e0677feb2bb20d1037316` | `inspect_adb_display` | `<REAL_DEVICE_SERIAL_REDACTED>` |
| `rea_install_real.json` | `ev_96ae7750cdd2baf2b25c323b6f72244d690cc6a6a8b15637742f0b55caeb3229` | `install_adb_package` | `<REAL_DEVICE_SERIAL_REDACTED>` |
| `rea_start_real.json` | `unsupported_target` (`am start -W` timed out at `10184ms`) | `start_adb_app` | `<REAL_DEVICE_SERIAL_REDACTED>` |
| `rea_device.json` | `ev_328eb3d570a42b0639a7323d622f3efaa31c31e4d339a791db3dd795207f4730` | `inspect_adb_device` | `emulator-5554` (superseded) |
| `rea_display.json` | `ev_3de14b9dab979f633a2175b7c840d21017a4441ba2acf928e03c2ffbda52e074` | `inspect_adb_display` | `emulator-5554` (superseded) |
| `rea_install.json` | `ev_4dd5d93ae516563cff3a902fb12ea9e2743d147a77217e13000e25527f20e568` | `install_adb_package` | `emulator-5554` (superseded) |
| `rea_start_20261214_162514.json` | `provider_timeout` (30s) | `start_adb_app` | `emulator-5554` (superseded) |
| `rea_window_launch_20261214_162514.json` | `ev_436c03b384197d75907e38465bdaf410540cda8e6c0e3e3248a14cb6da3b10ce` | `inspect_adb_window` | `emulator-5554` (superseded) |
| `rea_logcat_launch_20261214_162514.json` | `ev_629fe03dd23e38908413584c4c03076ac2e1c8373895c97e8840d69f4b1eb6d8` | `read_adb_logcat` *(contains analytics prefs token; redacted in reports)* | `emulator-5554` (superseded) |

*Note on Gate 1 REA IDs carried forward:* `ev_34c9b463...` (`inspect_adb_client`), `ev_8f732aa3...` (`inspect_apktool_client` 3.0.3), `ev_e7755af2...` (`inspect_android_package`), `ev_937ae91f...` (`decode_android_resources`), `ev_f11a23a8...` (`HomePageActivity`), `ev_56c26670...` (`MyApplication.onCreate`), `ev_e40dceb6...` (`Ct.b.m`).  
*Note on emulator screenshots:* Earlier emulator PNGs (`G2_LAUNCH_001`, `G2_ONBOARDING_001..002B`) preceded switching to the physical device and are not present in `.reverse-engineering/gate2/captures/`. All visual claims in Gate 2 reports are backed strictly by the **63 real-device captures** listed below.

---

## 2. Static Code & Resource Evidence IDs

| Evidence ID | Path / Reference | What It Proves |
|---|---|---|
| `G2-TEST-001` | `com.javiersantos.mlmanager/ai.regainapp_v78.4.2204_merged.apk` | Post-session SHA-256 unchanged (`94579595...`); Git branch `regain-1`, HEAD `5d705db2...`, `git diff --stat` empty |
| `G2-TEST-002` | `apksigner verify --print-certs` (Phase 0) | v2/v3 only, `C=VN, O=Universal Anti-Split`, cert SHA-256 `50910ea0...` |
| `G2-DEX-001` | `.reverse-engineering/regain-78.4.2204/src_targeted/Uc_j.java:10427-10502` | `regaftbubble_no_ripple_clickable_4` conditional rendering (`loading_rega` / `U.c.s` / static `Image`) |
| `G2-DEX-002` | `.reverse-engineering/gate2/src/U_c.java:7810-7865` & `.reverse-engineering/gate2/src_od/sources/Od/O.java:58-63` | `U.c.s` `regaFloat` `2400ms` reversing transition + `Od.O` `case 2` (`density * sizeDp * val * 0.025f`) + `case 5` particle engine (`72 bpm` formula) |
| `G2-DEX-003` | `.reverse-engineering/gate2/src/Nc_l.java:1-79` | `invokeSuspend` skipped by JADX (936 instruction units, `JadxOverflowException`) |
| `G2-DEX-004` | Phase 1 DEX string scan | `getIdentifier` across `classes/classes3/classes4.dex`; `"mascot_tap"`, `"rega_goal_widget"`, `"before_after_regain_usage_comparison_share_card"` |
| `G2-DEX-005` | `.reverse-engineering/gate2/src/dk_a0.java`, `src_targeted/dk_d0.java` | M3 15 base + 15 emphasized typography tokens defaulting to `FontFamily.SansSerif` |
| `G2-RES-001` | `.reverse-engineering/regain-78.4.2204/decoded/AndroidManifest.xml`, `res/xml/network_security_config.xml` | SDKs, exported alias `StreakIcon_default`, user-CA trust on `regainapp.ai` |
| `G2-RES-002` | `.reverse-engineering/gate2/verify_aicoach.py` -> `meta/AICoach_copy.db` (`97520f444aeb450f`, `217,088 B`) | Exact 732-row schema, `gpt_model=""` on 732/732, `app_id=""` on 732/732, 8 `action_json` values, baked-in stats sums |
| `G2-RES-003` | `decoded/res/drawable-nodpi/{short_onboarding_rega_greeting,short_onboarding_rega_permission,rega_v1_cheeks,rega_v1_worried,rega_think}.webp` | Visual verification of 3D green bowl-head Rega (active) vs 3D hourglass green Rega |
| `G2-RES-004` | `decoded/res/drawable/{mascot,ds_ic_mascot}.xml` | Legacy `22x20dp` `#ff8000` orange owl vector drawables |
| `G2-RES-005` | Phase 1 animated WebP header scan | `ANIMATED=0`, `STATIC=141` across all `rega`/`mascot` WebP files |
| `G2-RES-006` | `.reverse-engineering/gate2/calibrate.py` | Pixel-sampled hex colors & unclipped PNG button bounds |
| `G2-RES-007` | `meta/lottie_inventory.json` & `decoded/res/raw/` listing | 81 Lotties (54 dotLottie / 0 state machines + 27 JSON) + 47 `ob_story_*.ogg` + `short_onboarding_radar.mp4` + `user_reviews.json` |

---

## 3. Runtime Logs & Analysis Artifacts (`.reverse-engineering/gate2/logs/`)

| Evidence ID | File | Size / Content |
|---|---|---|
| `G2-LOG-001` | `logcat_real_launch.txt` | `7,240 B`, launch window redacted (`$RCAnonymousID`, keys, analytics tokens scrubbed) |
| `G2-LOG-002` | `logcat_real_full_redacted.txt` | `2,083,453 B` (`10,224` filtered lines, `0` crashes, `0` ANRs, `66` RC network errors, `0` unredacted secrets) |
| `G2-LOG-003` | `runtime_summary.txt` (from `summarize_runtime.py`) | `21,634 B`, `gfxinfo` + `meminfo` + logcat scan + `VID04` float stats + 63-file SHA-256 table |
| `G2-LOG-004` | `gfxinfo_real.txt` (`6,360 B`), `meminfo_real.txt` (`15,980 B`) | `79,058` frames (`33.31%` jank, `27ms` p50), `155,249 KB` PSS / `222,172 KB` RSS, `16` Views, `1` Activity |
| `G2-LOG-005` | `ui_REAL_*.xml` | Paired UIAutomator XML hierarchy dumps for every captured screen |

---

## 4. Real-Device Capture Inventory (`63` Files: `59` PNGs + `4` MP4s)

Directory: `.reverse-engineering/gate2/captures/` (device `<REAL_DEVICE_SERIAL_REDACTED>`, `720x1600 @ 288dpi`)

### Videos (`4` MP4s)
| Evidence ID | Filename | Size | SHA-256 (12) | Proves |
|---|---|---|---|---|
| `G2-VID-001` | `G2_REAL_ONBOARDING_VID01_20261214_163737.mp4` | `2,733,071 B` | `8faa449afbe5` | `6.12s` (`359` frames), `short_onboarding` ExoPlayer radar loop + footer rotation |
| `G2-VID-002` | `G2_REAL_ONBOARDING_REGA_VID02_20261214_163824.mp4` | `3,210,915 B` | `3bbefb464f44` | `7.99s` (`60.10 fps`), `exam_story` Rega vertical bob `8.52px` (`4.73dp`), contact sheet `vid02_frames/sheet_vid02.png` |
| `G2-VID-003` | `G2_REAL_STORY_VID03_20261214_164418.mp4` | `3,132,451 B` | `4c709f46edf3` | `exam_story` dot-matrix box-opening particle beat |
| `G2-VID-004` | `G2_REAL_MASCOT_VID04_20261214_165820.mp4` | `2,093,719 B` | `142ee84965cb` | `Uc.j` (`regaftbubble_no_ripple_clickable_4`) vertical bob `10.11px` (`5.62dp`) |

### Screenshots (`59` PNGs)
| Evidence ID Range | Filename(s) | SHA-256 (12) | Screen / Event |
|---|---|---|---|
| `G2-IMG-L01` | `G2_REAL_LAUNCH_001_20261214_163608.png` | `f59ebbec79a0` | `SCR-01` cold-start splash |
| `G2-IMG-001..002` | `G2_REAL_ONBOARDING_001..002_20261214_1636{26,51}.png` | `015677fc8cbd`, `f66310c59fd4` | `SCR-01` splash settling during SDK DNS retry |
| `G2-IMG-003` | `G2_REAL_ONBOARDING_003_20261214_163711.png` | `dd2bd64ccd47` | `SCR-02` `short_onboarding` hero + radar + footer |
| `G2-IMG-004..006` | `G2_REAL_ONBOARDING_004..006_20261214_1638{07,33}-163901.png` | `c2c91d4111f3`, `60d91ba686e8`, `bdfdee50f88a` | `SCR-03..04` hourglass particles -> 3D Rega + typewriter |
| `G2-IMG-007..008` | `G2_REAL_ONBOARDING_007..008_20261214_1639{17,32}.png` | `f55a7664b4f6`, `d18019175c29` | `SCR-05` Q1 Attribution (unselected & YouTube selected) |
| `G2-IMG-009..011` | `G2_REAL_ONBOARDING_009..011_20261214_163947-164014.png` | `b5ead37fbdeb`, `8ea5bc315ef8`, `41bc5fdf64d3` | `SCR-06` Q2 Birth year wheel (default disabled, blocked tap, 2006 selected) |
| `G2-IMG-012..013` | `G2_REAL_ONBOARDING_012..013_20261214_1640{28,42}.png` | `d3ec375cac97`, `a9f602955495` | `SCR-07` Q3 Exam prep (`No`) |
| `G2-IMG-014..015` | `G2_REAL_ONBOARDING_014..015_20261214_164048-164116.png` | `f25bd96fb228`, `9f880b321a92` | `SCR-08` Q4 Study frequency (`Sometimes`) |
| `G2-IMG-016..017` | `G2_REAL_ONBOARDING_016..017_20261214_1641{22,49}.png` | `12ef7b764e09`, `064f7d0190c7` | `SCR-09` Q5 Biggest distraction (`Shorts and reels`) |
| `G2-IMG-018..019` | `G2_REAL_ONBOARDING_018..019_20261214_164155-164219.png` | `7e9bab5a06ca`, `1bcc827814a9` | `SCR-10` Q6 Phone problems (`Weakening my focus`) |
| `G2-IMG-020..021` | `G2_REAL_ONBOARDING_020..021_20261214_1642{25,52}.png` | `20d5af09e293`, `2c13ecf0c6de` | `SCR-11` Q7 Screen time (`3–6 hours`) |
| `G2-IMG-022..023` | `G2_REAL_ONBOARDING_022..023_20261214_164258-164327.png` | `2e4be09ac13c`, `b7efbc3b4c69` | `SCR-12` Q8 Recall check (`6 hours` interpolated) |
| `G2-IMG-024..031` | `G2_REAL_ONBOARDING_024..031_20261214_164333-164720.png` | `6e7d123aaa9a`, `053c5a06c103`, `38187a5f0c5c`, `d68b75f4ddad`, `d20f5173214b`, `f48d9ce5fa5c`, `a3a86421d388`, `9ea9f9a8b9f2` | `SCR-13..18` Red loss-aversion particle story arc |
| `G2-IMG-032` | `G2_REAL_ONBOARDING_032_20261214_164753.png` | `04ad43d49865` | `SCR-19` Social proof flip (`50 lakh` reviews wall) |
| `G2-IMG-033..038` | `G2_REAL_ONBOARDING_033..038_20261214_164823-165057.png` | `48e4fa65c2d4`, `f0e5f743cfdb`, `9d337212a865`, `8566355c5c4d`, `09e09f236550`, `f8368683bfb9` | `SCR-20..25` Green mission mirror particle arc |
| `G2-IMG-039..041` | `G2_REAL_ONBOARDING_039..041_20261214_165136-165211.png` | `1e2399aa0e34`, `290b13aa1170`, `5a2a8d808a20` | `SCR-26` Q9 Study goal (`4 hr` dot-ring preview) |
| `G2-IMG-042..044` | `G2_REAL_ONBOARDING_042..044_20261214_165301-165415.png` | `f726dc9a0212`, `80cf7fe73b03`, `7175d4b54088` | `SCR-27..28` Gift teaser + 80% OFF reveal |
| `G2-IMG-045` | `G2_REAL_ONBOARDING_045_20261214_165456.png` | `2b2af1d5f22a` | `SCR-29` Soft Paywall (`Regain PRO`) |
| `G2-IMG-046` | `G2_REAL_ONBOARDING_046_20261214_165547.png` | `6d867b54c729` | `SCR-30` Retention bottom sheet (`rega_v1_worried.webp`) |
| `G2-IMG-047..048` | `G2_REAL_ONBOARDING_047..048_20261214_165609-165709.png` | `e2ec9f1fd8fd`, `b9ca408ab32b` | `SCR-31` First study schedule (`regabubbleonright`) |
| `G2-IMG-049` | `G2_REAL_ONBOARDING_049_20261214_165716.png` | `73171772127f` | `SCR-32` Morning Study set up! |
| `G2-IMG-050` | `G2_REAL_ONBOARDING_050_20261214_165750.png` | `3180ab94b054` | `SCR-33` Pre-permission prompt (`Uc.j` / `regaftbubble`) |
| `G2-IMG-051` | `G2_REAL_ONBOARDING_051_20261214_165900.png` | `ad2ae702eca4` | `SCR-34` Google Sign-In bottom sheet over `SCR-35` |
| `G2-IMG-AD01` | `G2_REAL_AUTH_DISMISS_001_20261214_165927.png` | `051cd945a22c` | `SCR-35` Usage Permission screen after auth dismiss |
| `G2-IMG-P01` | `G2_REAL_PERM_INFO_001_20261214_165957.png` | `95030a597d74` | `SCR-36` Permission rationale sheet |
| `G2-IMG-M01..M02` | `G2_REAL_MASCOT_001..002_20261214_165647-165817.png` | `377f25f5e09a`, `16c716840b54` | Flow C mascot tap tests (`regabubbleonright`, `Uc.j`) |
| `G2-IMG-LC01..LC03` | `G2_REAL_LIFECYCLE_001..003_20261214_170022-170110.png` | `4b79059945f5`, `4df27284c12e`, `97558b26279b` | Back sheet, Back blocked, BG/FG resume |

---

## 5. Post-Permission Runtime Evidence Addendum (`56` Captures: `54` PNGs + `2` MP4s)

Full breakdown and SHA-256 index saved in `.reverse-engineering/gate2/logs/postperm_summary.txt` and analyzed in [GATE2_POST_PERMISSION_HOME_TABS_AND_FOCUS.md](GATE2_POST_PERMISSION_HOME_TABS_AND_FOCUS.md).

- **Logs:** `gfxinfo_postperm.txt` (`135,555` frames, `32.77%` jank), `meminfo_postperm.txt` (`448,463 KB` PSS / `452,644 KB` RSS, `6` Activities, `111` Views), `logcat_postperm_redacted.txt` (`7,359` lines, `0` crashes, `0` ANRs, `186` Segment HTTP 400 lines, `60` RevenueCat errors).
- **Videos (`2` MP4s):**
  - `G2_REAL_FOCUS_VID05_20261214_171340.mp4` (`2,176,771 B`, `sha256:b8098659207e`) — `FTOverlayActivity` live timer & aurora backdrop
  - `G2_REAL_HOME_VID06_20261214_171904.mp4` (`644,739 B`, `sha256:665e33ab7bcf`) — Home dashboard ring & PRO banner shimmer
- **PNG groups (`54` PNGs):**
  - `G2_REAL_HOME_001..018` (`18` PNGs): first-run 2-min prompt, post-focus save, odometer celebration, 1-day streak, system widget-pin cancel, Home dashboard clean/scrolled, Progress (`Day/Week/Month`, `Goal/Streak`), PRO glitter hourglass.
  - `G2_REAL_FOCUS_001..010`, `015..021` (`17` PNGs): `Select Apps to Block` sheet, `FTOverlayActivity` (with live Open Peeps avatars), `Timer/Stopwatch/Pomodoro` picker, `Focus Music`, `Themes` skeleton, `Premium Themes`, `Stop focusing?`, post-stop summary, `Delete` dialog.
  - `G2_REAL_TAB_SCHEDULE_001..003`, `G2_REAL_TAB_GROUPS_001`, `G2_REAL_TAB_BLOCKS_001..002` (`6` PNGs): `Schedule`, `Groups`, `Blocks` tabs and sheets.
  - `G2_REAL_PROFILE_001`, `002`, `004`, `005` (`4` PNGs): Profile signed-out, Login sheet, `Overview`, `1H FOCUS` badge, `Weekly Reports` empty state.
  - `G2_REAL_SETTINGS_001..009` (`9` PNGs): `Account Settings`, `Add Widgets` (`rega_goal_widget_reading`), `Notification sound`, `Language`, `Privacy Corner`.
- **Deleted for privacy (excluded from disk and reports):** `G2_REAL_PROFILE_003_ACHIEVEMENTS_*` (account chooser), `G2_REAL_FOCUS_011_MUSIC_*`, `012_STOP_DIALOG_*`, `013_RESUMED_*`, `014_SETTLED_*` (accidental launcher/dialer frames).
