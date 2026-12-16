# Gate 2 Navigation Graph

**Document ID:** `G2-DOC-005`  
**Host Activity:** `ai.blox100.StreakIcon_default` (launcher activity alias targeting `ai.blox100.HomePageActivity`) — all 36 observed states rendered inside **one Activity** (`Activities: 1` in `meminfo_real.txt`, single task `t793`).  
**Legend:** Solid arrows = `VERIFIED_RUNTIME` transitions; dashed arrows = `BLOCKED` or static-only boundaries.

```mermaid
flowchart TD
    Launch["System Launcher"] --> SCR01["SCR-01: Cold Start Splash\n(10.2s am WaitTime, ~30s settle)"]
    SCR01 --> SCR02["SCR-02: short_onboarding Hero\n(ExoPlayer Radar + Rotating Trust Footer)"]
    SCR02 -->|"Tap Get Started\n(API 37: POST_NOTIFICATIONS first;\nAPI 31: direct)"| SCR03["SCR-03..04: exam_story Intro Beats\n(Particle Hourglass -> 3D Rega)"]
    SCR03 --> SCR05["SCR-05..12: 8 Diagnostic Questions\n(Attribution, Birth Year*, Exam=No,\nFreq, Distraction, Problems, Screen Time, Recall)"]
    SCR05 --> SCR13["SCR-13..18: Red Problem Arc\n(6 Canvas Particle Beats + SFX)"]
    SCR13 --> SCR19["SCR-19: Social Proof Flip\n(Red -> Green, 50 lakh reviews)"]
    SCR19 --> SCR20["SCR-20..25: Green Mission Mirror Arc\n(6 Canvas Particle Beats)"]
    SCR20 --> SCR26["SCR-26: Study Goal Selector\n(2/4/6/8 hr + Dot Ring Preview)"]
    SCR26 --> SCR27["SCR-27: 3 Gift Boxes\n(gift_box_v2_choice_0..2)"]
    SCR27 -->|"Tap Box 1"| SCR28["SCR-28: 80% OFF Reveal\n(auto-advances ~3-4s)"]
    SCR28 --> SCR29["SCR-29: Soft Paywall\n(Regain PRO, Countdown)"]
    SCR29 -->|"Pay / Ask Parent"| PAY_BLK["BLOCKED: Payment Boundary\n(Not tapped)"]
    SCR29 -->|"Tap X"| SCR30["SCR-30: Retention Bottom Sheet\n(Sad Rega)"]
    SCR30 -->|"Skip the offer\n(posts countdown notification)"| SCR31["SCR-31: First Study Schedule\n(regabubbleonright + 4 cards)"]
    SCR31 -->|"Select Morning + Continue"| SCR32["SCR-32: Morning Study Set Up"]
    SCR32 -->|"Continue"| SCR33["SCR-33: Pre-Permission Prompt\n(Uc.j / regaftbubble)"]
    SCR33 -->|"Complete the last step"| SCR34["SCR-34: Sign-In Bottom Sheet\n(over dimmed SCR-35)"]
    SCR34 -->|"Continue with Google"| AUTH_BLK["BLOCKED: Auth Boundary\n(Not tapped)"]
    SCR34 -->|"Dismiss Scrim"| SCR35["SCR-35: Usage Permission Screen\n(Back button BLOCKED)"]
    SCR35 <-->|"Why these permissions? / Back or Close"| SCR36["SCR-36: Permission Rationale Sheet\n(privacy_first_content)"]
    SCR35 -.->|"Allow (Usage Access)"| PERM_DONE["Permissions Granted (Post-Perm Update — G2-DOC-012)"]
    PERM_DONE --> PP01["PP-01: First-run 2 min Focus Prompt"]
    PP01 -->|"Start Focus -> Select Apps sheet"| PP03["PP-03: FTOverlayActivity (task t797)\n(Aurora, Live Peeps Pill, Music, Themes, Stop?)"]
    PP03 -->|"00:00 or Stop focusing"| PP07["PP-07: Session Summary (Save / Delete)"]
    PP07 -->|"Save"| PP08["PP-08..09: Odometer Ring -> 1 Day Streak -> Widget Pin"]
    PP08 --> HOME["PP-10: Home Dashboard (Focus Tab)\nSplit Floating Pill Bottom Nav"]
    HOME <-->|"Tab"| SCHED["PP-12: Schedule Tab\n(Active Card + Suggested Pager + Edit Sheet)"]
    HOME <-->|"Tab"| GROUPS["PP-13: Groups Tab\n(Create + Suggested Groups)"]
    HOME <-->|"Tab"| BLOCKS["PP-14: Blocks Tab\n(Limits, Shorts, Max Blocking)"]
    HOME <-->|"Ring / Progress"| PROG["PP-11: Focus Progress\n(Day | Week | Month, Goal | Streak)"]
    HOME -->|"Start focus timer"| PICKER["PP-17: Setup Sheet\n(Timer | Stopwatch | Pomodoro)"]
    PICKER -->|"Continue"| PP03
    HOME <-->|"Top-left Avatar"| PROF["PP-15: Profile\n(Overview, 1H Badge, Weekly Reports)"]
    PROF <-->|"Settings"| SETT["PP-16: Account Settings\n(Widgets, Sounds, Language, Privacy Corner)"]
    PROF -.->|"Login / View all Achievements"| AUTH_BLK
    GROUPS -.->|"Join / Create"| AUTH_BLK
```

## Key Navigation & Back-Stack Findings

1. **Single-Activity Compose navigation:** Every onboarding screen, paywall, bottom sheet, and permission prompt stayed inside `ai.blox100.StreakIcon_default` (`HomePageActivity`), task `t793`.
2. **Modal overlays instead of separate Activities:** Retention prompt (`SCR-30`), Google sign-in (`SCR-34`), and permission rationale (`SCR-36`) are Compose `ModalBottomSheet` layers (`Close sheet` scrim node).
3. **Dismissible auth wall:** Tapping outside `SCR-34` (`"Sign in to save your progress"`) dismissed Google sign-in and let the user view `SCR-35` directly — good low-friction pattern if cloud sync is optional, though ReGain still gates main app entry on OS permissions.
4. **Hardware Back handling (`VERIFIED_RUNTIME`):**
   - On `SCR-36` bottom sheet -> Back dismisses sheet cleanly to `SCR-35` (`G2_REAL_LIFECYCLE_001`).
   - On `SCR-35` Usage Permission -> Back is **intercepted / ignored** (`G2_REAL_LIFECYCLE_002`), preventing back-navigation into paywall/questionnaire screens.
5. **Sequential gating / forward-only flow:** Narrative beats (`SCR-03..04`, `SCR-13..25`) withhold the `Continue` button until animation finishes; diagnostic questions (`SCR-05..12`, `SCR-26`) disable `Continue` until an explicit selection event occurs (including the birth year wheel `SCR-06`, which requires a tap/scroll even though `2008` is centered visually).
6. **Deep branching personalization:** `SCR-11` (`3–6 hours`) dynamically injected `"6 hours"` into `SCR-12`, `"6 hours daily / 3 months a year"` into `SCR-15`, `"6 hr"` bar chart into `SCR-22`, and `"3 months back"` into `SCR-23`.
7. **Post-auth/permission graph:** `NOT_TESTABLE` without granting intrusive OS permissions or signing in.
