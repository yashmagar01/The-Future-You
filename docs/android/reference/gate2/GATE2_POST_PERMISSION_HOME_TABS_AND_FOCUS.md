# Gate 2 Post-Permission Runtime Analysis: Home, Tabs, Profile, Settings & Focus

**Document ID:** `G2-DOC-012`  
**Device:** Physical `vivo V2140` (`<REAL_DEVICE_SERIAL_REDACTED>`, Android 12 / API 31, `720x1600 @ 288 dpi` = `1.8 px/dp`)  
**Session Window:** `2026-12-14 22:40:07` to `23:09:03` IST  
**New Captures:** `56` files (`54` PNGs + `2` MP4s: `VID05`, `VID06`) under `.reverse-engineering/gate2/captures/`.  
**Privacy Action:** The user's accidental Google Account chooser screenshot (`G2_REAL_PROFILE_003_ACHIEVEMENTS`) and two accidental Launcher/Dialer screenshots (`G2_REAL_FOCUS_011_MUSIC`, `012_STOP_DIALOG`, `013_RESUMED`, `014_SETTLED`) were **deleted immediately**. No personal emails, names, or app lists are recorded here.

---

## 1. Major New Runtime Discoveries

1. **Second Activity verified live:** `ai.blox100.FTOverlayActivity` (task `t797`) hosts the active focus timer overlay, separate from `ai.blox100.HomePageActivity` (task `t793`).
2. **`assets/peeps/` upgraded to `VERIFIED_RUNTIME`:** The live pill at the top of `FTOverlayActivity` (`4.3k+ focusing` / `3.9k+ focusing`) renders overlapping Open Peeps SVG avatars (`S` monogram + 2–3 illustrated portraits) beside a green live dot and hourglass icon (`G2_REAL_FOCUS_006_NOW`, `018_STOP_DIALOG`).
3. **Additional 3D green bowl-head Rega poses verified live:**
   - First-run focus prompt (`G2_REAL_HOME_001`): centered floating Rega (`"Let's start your 2 min focus timer"`).
   - Profile PRO card (`G2_REAL_PROFILE_001`): pointing right/left 3D green Rega (`Upgrade to Pro`).
   - Settings `Add Widgets` sheet (`G2_REAL_SETTINGS_003_WIDGETS`): `rega_goal_widget_reading` pose inside purple-blue card (`"Keep going!"`, `1h 30m of 5h`).
4. **Live memory & rendering cost warning (`meminfo_postperm.txt` / `gfxinfo_postperm.txt`):**
   - Post-permission multi-tab + overlay session climbed from **`155 MB` PSS / `1` Activity / `16` Views** to **`448 MB` PSS (`453 MB` RSS) / `6` live Activities / `111` Views / `8` ViewRootImpl** (`Native Heap: 150 MB`, `Graphics: 112 MB`, `Java Heap: 51 MB`)!
   - Cumulative frame stats: **`135,555` frames**, **`44,420` janky (`32.77%`)**, p50 **`26ms`**, p90 **`36ms`**, p99 **`44ms`**, **`42,122` slow issue draw commands**, `9,578` slow UI thread, `1,293` missed vsync.
   - **Key takeaway:** Retaining 6 Activity instances plus continuous overlay/shimmer/particle animations drives heavy RAM & jank on mid-range hardware. Keep **The Future You** strictly **single-Activity** with clean lifecycle release!
5. **Logcat telemetry findings (`7,359` lines, `0` crashes, `0` ANRs):**
   - `SegmentErrorHandler` hit **`186` HTTP 400 lines** (`"An invalid write key was provided"` on `analytics.regainapp.ai`, dropping batches cleanly).
   - `RevenueCat` logged **`60` error lines** (`api.revenuecat.com` DNS failure) AND attempted a remote font download for `Instrument Sans` (`fonts.pawwalls.com` timeout).
   - Zero unredacted secrets (`AIza: 0`, `$RCAnonymousID: 0`, `analytics-android-: 0`).

---

## 2. Complete Post-Permission Screen Inventory

| Screen ID | Surface / Entry | Key UI Elements & Copy | Reusable Pattern / Observation | Capture(s) |
|---|---|---|---|---|
| `PP-01` | First-run Focus Prompt (`HomePageActivity`) | `"Let's start your 2 min focus timer"`, floating green Rega, `pill_button_start_focus` (Back blocked) | Guided first-action hook before showing complex dashboard | `G2_REAL_HOME_001..003` |
| `PP-02` | `Select Apps to Block` sheet | Search bar, removable chip row (`Unblock YouTube/Browser/Settings`), `Special Apps` accordion (`Block/Allow/Study Mode PRO`), floating white snackbar (`"Removed from blocked apps"`) | Clean removable selection chips + floating pill confirmation toast above primary CTA | `G2_REAL_FOCUS_001..003` |
| `PP-03` | Active Focus Overlay (`FTOverlayActivity`, `t797`) | Aurora backdrop, top `3.9k+ / 4.3k+ focusing` pill (live **Open Peeps avatars**), circular ring timer (`01:57` / `24:58`, `Untagged v`, `Take a break`), dual pills (`Stop focusing` / `Pause`), amber PRO countdown strip, bottom bar (`Music`, `Theme`, `Max blocking`, `Apps`) | Calm fullscreen focus/recording layout; note `"focussing"` double-s typo | `G2_REAL_FOCUS_004..006`, `010`, `015`, `VID05` |
| `PP-04` | `Focus Music` modal sheet | `No music`, `Lofi Beats`, `Deep Focus Ambience`, `Rain Focus Ambience`, `Cafe Jazz` + amber PRO carousel (`Brown Noise`, `Pink Noise`) | Clean radio list with circular art thumbnails + upsell teaser at bottom | `G2_REAL_FOCUS_016_MUSIC_SHEET` |
| `PP-05` | `Themes` & `Premium Themes` sheets | 3-col skeleton loading grid (`#20211F`-family) + 7-dot PRO carousel | Good skeleton placeholder for remote thumbnail grids | `G2_REAL_FOCUS_017..018` |
| `PP-06` | `Stop focusing?` retention sheet | `"Are you sure you want to stop focusing? / Take a deep breath before you decide!"` + muted dark pill `"Stop focusing"` | Intentionally avoids high-contrast white button on destructive/early-exit action — ideal for `"Discard recording?"` | `G2_REAL_FOCUS_019_STOP_CONFIRM` |
| `PP-07` | Post-Focus Session Summary | Hero `2m` (`6m`), `10:42 pm - 10:44 pm`, 2-up dot metric cards (`Productive` green / `Distracting` orange), editable title (`Night session`), Notes input, `Tag >`, full-pill `Save`, `#FF3244` text `Delete` -> M3 confirm dialog (`Cancel` / `Yes, delete`) | **Direct template** for Future You's post-recording review/save screen | `G2_REAL_HOME_004_POST_FOCUS`, `G2_REAL_FOCUS_020..021` |
| `PP-08` | Celebration Ring (`Great start`) | Rolling odometer digits (`0m -> 2m`) + glowing spark particles + `Focus goal 4h` + `"Great start / Your focus journey begins here"` | Lightweight Compose Canvas ring + vertical digit slide reward | `G2_REAL_HOME_005..006` |
| `PP-09` | `1 day streak` + Widget Promo | Glowing flame icon, `M T W T F S S` strip, inline widget card (`"Keep it in sight"`) -> system pin dialog (`CANCEL` tapped) -> `"Keep your streak in sight"` bottom sheet (`Not now`) | Friendly milestone cadence; avoid double-prompting widget install | `G2_REAL_HOME_007..009` |
| `PP-10` | **Home Dashboard (`Focus` tab)** | Top bar (`study_home_profile`, `🔥 1` streak pill, `regainglitter` PRO icon); `193.3dp` `study_home_ring` (`2m / Focus goal 4h`); shimmer amber PRO banner (`#564505` + `#FFD640` badge); Screen Time card with **`6.7dp` dual-color bar (`#83D65C` + `#FF8000`)**; `Upcoming schedule` (`Morning Study • Starts in 7h`); **floating white pill CTA (`"Start focus timer"`) with right-anchored green play circle**; **floating split bottom nav (`Focus | Schedule | Groups` + standalone `Blocks`)** | **Zero vertical scroll — everything above the fold!** Split bottom pill nav + primary CTA with embedded action circle is a standout layout pattern | `G2_REAL_HOME_010..011`, `016..017`, `VID06` |
| `PP-11` | **Focus Progress Detail** (`Day \| Week \| Month`) | Segmented 3-tab pill switcher, date stepper, `Goal \| Streak` chips; `Day`: mini weekly rings, `Edit Goal`, 24h `Todays summary` timeline, `Tags` bar; `Week`: `Week goal 28h`, `Daily avg`; `Month`: full calendar grid + `Add calendar to home`; `Streak` chip: `Best 1 day`, `Freeze used / Repaired / Missed` legend | **Direct blueprint** for Future You's **Progress & History** screen | `G2_REAL_HOME_012..015` |
| `PP-12` | **`Schedule` Tab** | Active card (`Morning Study`, `Starts in 7h`, `#83D65C` toggle), horizontal peeking `Suggested schedule` pager (`+` button, dots), centered `"Create Schedule"` pill; second schedule opens PRO amber preview sheet (`c68_schedule_promo`); tap active card -> summary sheet (`Active days`, `Tag`, `Break`, `Blocked Apps`, `Edit`) | Clean horizontal suggestion carousel + compact summary sheet | `G2_REAL_TAB_SCHEDULE_001..003` |
| `PP-13` | **`Groups` Tab** | `Your groups` dashed create card (`+ Create Group`), `Suggested groups` (`View all`, member counts, white pill `Join` buttons — unauthenticated, not tapped) | Clean social card layout (not needed for Future You MVP) | `G2_REAL_TAB_GROUPS_001` |
| `PP-14` | **`Blocks` Tab** | `App Limits` (`+ Add App` — **a11y bug: `desc='Create group'`**), `Block Shorts PRO`, `Other blocks PRO`, `Max blocking protections PRO` switches | **Readability issue:** content scrolls slightly visibly behind translucent bottom nav pill — use >=92% opaque surface in Future You | `G2_REAL_TAB_BLOCKS_001..002` |
| `PP-15` | **Profile** | Top bar (`<-` with **a11y bug: `desc='Menu'`**, `Settings`, `Help`); Login prompt card; `Regain PRO` card with pointing 3D Rega; `Overview` (`Total Time Focused: 2m`); `Your Achievements` (`1H FOCUS`, `2m / 1h focused`; `View all` triggered Google Sign-In); `Weekly Reports` empty state (`"Your first weekly report will be available on Dec 21"`) | Clean empty state message with concrete date; clear next-milestone badge progress bar | `G2_REAL_PROFILE_001`, `004..005` |
| `PP-16` | **Account Settings & Sub-Sheets** | 5 grouped dark cards (`Subscription`; `Add Widgets` (`NEW` badge auto-cleared after 1 view!), `Notification sound`, `Language`; `Our Mission`, `Privacy Corner`, `Wall of Love`; `Send Feedback`, `Share`, `Rate us`; `Legal`); footer `Version 78.4.2204`. Sub-sheets: `Add Widgets` (3-dot pager with reading Rega), `Manage notification sound` (4 green switches including `Rega Sound`), `Language` (native script + English subtitle radio cards), `Privacy Corner` (`Awesome, got it!` + red `Delete your data`) | **Best-in-class Settings IA**: grouped rounded cards, auto-clearing `NEW` badge, accessible privacy/data-deletion controls | `G2_REAL_SETTINGS_002..009` |
| `PP-17` | **Start Focus Timer Picker Sheet** | `Timer \| Stopwatch \| Pomodoro` segmented pill (`Pomodoro` yellow PRO dot -> amber preview card), `Focus time` (`25 mins`), `Break` (`1 break`), 2-up bento cards (`0 apps / Blocked apps` emerald `#1A2714` vs `PRO Ultra focus` `#FFD640`), `Continue` pill | High-clarity session configuration sheet before launching capture/focus | `G2_REAL_FOCUS_008..009` |

---

## 3. Calibrated Post-Permission Color & Geometry Tokens (`1.8 px/dp`)

| Token | Screen & Location | `[SAMPLED-RGB]` / `[DIRECT-PX]` | Notes |
|---|---|---|---|
| Home top ambient glow | `HOME_010` `(360,120)` | `#202D1A` | Subtle dark olive radial halo |
| Home ring diameter (`study_home_ring`) | `HOME_010` `[186,199][534,547]` | `348px` (**`193.3 dp`**) | Centered hero ring |
| Home profile button | `HOME_010` `[28,81][125,178]` | `97px` (**`53.9 dp`**) | Circular top-left avatar |
| PRO banner fill / shimmer / badge | `HOME_010` `(350,665)` / `(86,650)` | `#564505` / `#FFD640` | Amber fill with diagonal shimmer sweep |
| Screen Time segmented bar | `HOME_010` `y=[868..879]` | `#83D65C` + `#FF8000`, `12px` (**`6.7 dp`**) | Exact match to `Lh.b` green & orange |
| Home primary CTA pill (`Start focus timer`) | `HOME_010` `[28,1239][692,1354]` | **`368.9w x 63.9h dp`**, `#FCFFFA` + `#AFE398` halo ring | Right-embedded play circle |
| Split floating bottom nav | `HOME_010` `[28..515]` + `[529..692]` | **`270.6 dp`** (3-tab) + `7.8 dp` gap + **`90.6 dp`** (`Blocks`), `#030303`/`#121312` | Translucent pill bar; slight scroll bleed on `Blocks` |
| Post-focus bg / card / Delete text | `HOME_004` | `#0C0C0C` / `#171717` / `#FF3244` | Clean destructive text hierarchy |
| Picker `Blocked apps` / `Ultra focus` bento | `FOCUS_008` | `#1A2714` / `#FFD640` | Strong visual split between free vs PRO action |
| Schedule active toggle / `+` button | `SCHEDULE_001` | `#83D65C` / `#C0C9B9` (pale green-white) | Crisp active toggle contrast |

---

## 4. High-Impact UX Bugs & Lessons Found in ReGain Post-Permissions

1. **Copy-paste `contentDescription` bugs:** `Blocks` -> `Add App` reads `"Create group"`; `Profile` & `Settings` top-left back arrow reads `"Menu"`. Lesson: parameterize `contentDescription` explicitly in shared top-bar/header composables.
2. **Translucent bottom nav text bleed (`Blocks`):** Scrolled text shows through the pill bar (`001`). Lesson: give floating nav surfaces `>= 92%` opacity or solid `#121312` fill.
3. **Activity retention bloat (`6` live Activities, `448 MB` PSS):** Mixing `HomePageActivity` and `FTOverlayActivity` inflated memory nearly 3x. Lesson: keep **The Future You** strictly **single-Activity**.
4. **Spelling inconsistency:** `"focussing"` on `FTOverlayActivity` pill vs `"focusing"` on `"Stop focusing"` / `"4.3k+ focusing"`.
5. **Dual widget prompts:** Showing widget pin CTA on streak screen AND immediately re-prompting on Home bottom sheet (`007` -> `008` -> `009`) feels repetitive.
6. **Hardware `Back` on `FTOverlayActivity`:** Pressing `Back` immediately exited to Launcher instead of showing `"Stop focusing?"` confirmation (only tapping `"Stop focusing"` showed it) — ensure The Future You intercepts `Back` cleanly during active audio recording!

---

## 5. Additional Future You Adaptation Ideas (MVP vs Post-MVP)

- **ADAPT (P0):**
  - **Home Dashboard layout (`PP-10`):** Top bar (`Profile`, `Streak` pill), centered `190dp` daily/weekly practice goal ring, compact **last recording summary card** with dual-color metric bar, and the standout **full-pill bottom CTA (`"Start speaking practice"`) with right-anchored green mic circle**.
  - **Post-Recording Review (`PP-07`):** Hero score/duration, 2x2 metric pills, editable session title + notes, full-pill `Save`/done + `#FF3244` `Delete` with M3 confirm dialog.
  - **Mindful Discard Sheet (`PP-06`):** Low-contrast muted destructive pill when discarding an active recording (and intercept hardware `Back` during recording!).
  - **Grouped Settings Cards (`PP-16`):** Clean rounded sections, privacy summary, and accessible `Delete account / data` control.
- **ADAPT (P1):**
  - **Progress Screen (`PP-11`):** `Day | Week | Month` segmented pill switcher + mini weekly rings + `Goal | Streak` filter chips.
  - **Odometer Celebration (`PP-08`):** Short Compose Canvas ring + rolling score/streak counter after completing a practice recording.
  - **Skeleton Loading Grid (`PP-05`):** Match rounded card shapes during async history/analysis fetches.
  - **Floating Pill Confirmation Toast (`PP-02`):** Compact checkmark pill above bottom CTA after save/delete.
  - **Session Setup Sheet (`PP-17`):** Compact pre-record prompt sheet (e.g., `Free Speak | Guided Prompt | Interview` + target duration).
- **EXCLUDE:** `Groups` social tab, `Blocks` app-limit tab, `PRO` amber upsell banners/carousels/timers, `Add Widgets` double-prompts, `Focus Music` tracks, multi-Activity overlay design.
