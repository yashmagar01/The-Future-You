# Gate 2 Mascot and Animation Runtime Map

**Document ID:** `G2-DOC-006`  
**Target Package:** `ai.regainapp` (`78.4.2204`)  
**Primary Runtime Evidence:** `<REAL_DEVICE_SERIAL_REDACTED>` (`vivo V2140`, Android 12, `288 dpi` = `1.8 px/dp`)

---

## 1. Critical Finding: Three Coexisting Mascot Generations

Gate 1 treated Rega primarily as the flat orange owl (`mascot_center/left/right.lottie`). Direct asset inspection plus live runtime captures prove **three distinct mascot generations** coexist inside the APK:

| Generation | Visual Identity | Primary Resources | Runtime Observed in Gate 2? |
|---|---|---|---|
| 1 — Legacy Orange Owl | Flat-vector `#FF8000` owl, `#5C2E00`, `#FCFFFA` | `res/raw/mascot_{center,left,right}.lottie`, `res/drawable/mascot.xml`, `res/drawable/ds_ic_mascot.xml` (`22x20dp`) | **No** (no direct `R.raw` ref; indirect `getIdentifier` possible post-auth) |
| 2 — 3D Hourglass Green | Matte 3D lime-green hourglass torso with flat bottom skirt | `res/drawable-nodpi/rega_think.webp` | **No** (static asset; not seen in accessible onboarding) |
| 3 — **3D Bowl-Head Green (Active v78)** | Glossy 3D lime-green cup/bowl head, rosy cheeks, rounded humanoid limbs | `short_onboarding_rega_greeting.webp`, `short_onboarding_rega_permission.webp`, `rega_v1_cheeks.webp`, `rega_v1_worried.webp`, `rega_v1_disc.webp` | **Yes (`VERIFIED_RUNTIME`)** across `exam_story`, retention sheet, `regabubbleonright`, and `Uc.j` (`regaftbubble_no_ripple_clickable_4`) |

---

## 2. Verified Animation Mechanisms (Static <-> Runtime Lock)

### 2.1 `U.c.s(...)` + `Od.O` `case 2` (`regaFloat`)

- **Decompiled static code (`U_c.java:7810-7865`, `Od/O.java:58-63`):**
  - Single overload: `s(float f10, int i10, int i11, Composer, Modifier)`.
  - Uses `rememberInfiniteTransition("regaFloat")` animating float `-1.0f` to `1.0f` with `tween(2400, easing = FastOutSlowInEasing)` (`p312kj.B.f67268a`), `RepeatMode.Reverse` (`W.f67338I`) -> **4.8 s full cycle**.
  - Applies `graphicsLayer { translationY = density * f10 * animValue * 0.025f }` onto a **static** `painterResource(i10)` (`contentDescription = "mascot"`).
  - Because `translationY` is applied inside `graphicsLayer`, Compose updates the accessibility semantics bounding box live!

- **Runtime confirmation on vivo V2140 (`1.8 px/dp`):**

| Capture / Video | Component | Observed Container Size | Theoretical Peak-to-Peak (`2 * sizeDp * 0.025`) | Measured Peak-to-Peak | Measured Period |
|---|---|---|---|---|---|
| `VID02` (`G2_REAL_ONBOARDING_REGA_VID02_20261214_163824.mp4`, 80 frames @10fps) | `exam_story` Rega hero portrait | ~`95–100dp` visual head | ~`4.75–5.00dp` | **`8.52px` (`4.73dp`)**, X drift `0.33px` | ~`4.5–4.8s` (`t=2.0s` peak `767.3`, `t=4.5s` trough `758.8`, `t=6.5s` peak `767.3`) |
| `VID04` (`G2_REAL_MASCOT_VID04_20261214_165820.mp4`, 50 frames @10fps) | `Uc.j` (`regaftbubble_no_ripple_clickable_4`) | `209x209px` (`116.1dp`) | **`10.44px` (`5.80dp`)** | **`10.11px` (`5.62dp`)** (`min=961.86, max=971.97`) | ~`2.0–2.4s` trough-to-trough (`t=0.5s` `962.2` -> `t=2.5s/3.0s` `963.9/963.4`) — **Wait: discrepancy noted!** Either `Uc.j` passes a faster duration or a separate `regaFloat` caller runs; needs bytecode check only if exact period matters. |
| `047` vs `REAL_MASCOT_001` vs `048` | `regabubbleonright` (`67.8dp` portrait) | `122x122px` (`67.8dp`) | `3.39dp` (`6.1px`) | Bounds moved `y=185 -> 188 -> 183` (`>=5px` observed instantaneously) | Not video-sampled |
| `050` vs `REAL_MASCOT_002` | `Uc.j` (`regaftbubble_no_ripple_clickable_4`) | `209x209px` (`116.1dp`) | `5.80dp` (`10.44px`) | Bounds moved `y=844 -> 838` (`-6px = -3.33dp`) while clickable Box stayed fixed at `[256,843][465,1052]` | Verified on `VID04` above |

**Key correction:** Gate 1 hypothesized an animated drawable or Lottie inside `U.c.s`. **Actual implementation is a static WebP moved vertically by `graphicsLayer.translationY`.** Zero frame decoding overhead, zero Lottie overhead — just a lightweight GPU-layer translation.

### 2.2 `Uc.j` (`regaftbubble_no_ripple_clickable_4`) Composition Logic

From `Uc_j.java:10427-10502` (`VERIFIED_STATIC`, float branch `VERIFIED_RUNTIME`):
- Speech bubble (`C4353e`): `AnimatedVisibility` with `300ms` fade + expand/shrink (`M.f` / `M.g`).
- Mascot slot (`regaftbubble_no_ripple_clickable_4`):
  - `if (z16)` -> `U.k.e(R.raw.loading_rega, loop = true)` (`VERIFIED_STATIC`; NOT triggered at runtime in accessible flows).
  - `else if (z17)` -> `U.c.s(f25, i65, ...)` (`VERIFIED_RUNTIME` in `050`, `REAL_MASCOT_002`).
  - `else` -> static `Image(painterResource(i65), "mascot")` (`VERIFIED_STATIC`).
- **No explicit state machine enum or reducer exists in `Uc.j`.** Callers pass a drawable resource ID, message text, click lambda, and two booleans (`z16`, `z17`).

### 2.3 Custom Compose Canvas Particle Engine (`ia.C4878f2`, `fa.f`, `fa.g`)

Discovered in `Od/O.java` (`case 5`, `case 14`) and observed live across `G2_REAL_ONBOARDING_004` and `024–038`:
- Renders animated dot-matrix silhouettes (hourglass -> circle ring, competitor avatars, gift box + `?`, 12-month calendar dissolving 3 months, brain profile + graduation cap, drifting `"Focus"` bubble, Play Store review wall, shield-over-brain, social app icons + green padlocks, collapsing 6hr bar chart, bell curve with `"You"`).
- `Od.O` `case 5` even computes a **72 BPM heartbeat pulse** formula (`((72.0f * f13) / 60.0f) % 1.0f`).
- Paired with `47` bundled `res/raw/ob_story_*.ogg` SFX and haptic cues (`ob_story_haptic_*.ogg`).
- **Performance cost (`G2-LOG-003`):** Running continuous particle Canvas redraws drove cumulative `gfxinfo` to **33.31% janky frames** (`50th: 27ms`, `90th: 38ms`, `Slow issue draw commands: 26,112`) on `vivo V2140` vs only **4.96% jank (`50th: 14ms`)** during `short_onboarding`!

### 2.4 Rotating Trust Footer & Typewriter Reveal

- **Trust footer:** Auto-rotates every ~2–3s across `"Accelerated by Google"`, `"Recognized by DPIIT"`, `"Trusted by 5M+ students ❤️"`, `"Your privacy matters to us 💚"` (observed across `003`, `051`, `REAL_AUTH_DISMISS_001`, `LIFECYCLE_001/002`).
- **Typewriter reveal:** Character-by-character alpha fade-in (`006`, `018`, `022`, `024`, `027`, `033`, `039`). On `exam_story` narrative beats (`004`, `025`, `027`, `030`, `037`, `038`), the primary `Continue` CTA is withheld until the sequence completes (`005`, `026`, `028`, `031`). On question screens, the card stack below stays anchored at `y=395px` while the bubble height/width adjusts cleanly (no vertical layout shift).

---

## 3. Complete Runtime Animation Catalogue

| Anim ID | Resource / Mechanism | Trigger | Initial -> Final State | Duration / Loop | Interruption | Rendering Method | Evidence | Confidence |
|---|---|---|---|---|---|---|---|---|
| `ANIM-01` | `res/raw/short_onboarding_radar.mp4` | App enters `short_onboarding` | Radar sweep continuously highlights Reels/Shorts/18+/Bell | Loops continuously (6.12s sample captured) | Survives footer rotation | Media3 ExoPlayer (`exo_content_frame`) | `G2-IMG-003`, `G2-VID-001` | Verified |
| `ANIM-02` | Trust footer text swap | Timer (~2-3s) on `short_onboarding` & usage-perm screen | Cycles 4 trust statements | Continuous cycle | Unaffected by dialog open/dismiss | Compose state swap | `G2-IMG-003`, `G2-IMG-051`, `G2-LOG-005` | Verified |
| `ANIM-03` | Hourglass dot particle -> 3D Rega reveal | Tapping `"Get Started"` | Dotted hourglass morphs into circular ring + 3D lime-green Rega | ~2-4s one-shot; settles into `ANIM-04` | CTA hidden until done | Canvas particle engine + WebP | `G2-IMG-004`, `G2-IMG-005` | Verified |
| `ANIM-04` | `U.c.s` `regaFloat` vertical bob | Mounted on `exam_story`, `regabubbleonright`, `Uc.j` | Vertical oscillation of static WebP | `2400ms` reverse (`4.8s` full) in `U.c.s`; `VID04` saw ~2.0-2.4s peak cycle (discrepancy noted) | Tap is no-op (`G2-REAL_MASCOT_001/002`); survives BG/FG | `graphicsLayer.translationY` | `G2-DEX-002`, `G2-VID-002`, `G2-VID-004` | Verified |
| `ANIM-05` | Typewriter alpha fade-in | New `exam_story` beat or question mounted | Characters fade 0->1 sequentially | ~1.5-3s one-shot | Option taps enabled independently; `Continue` blocked briefly on `039` (`041`) | Compose text span alpha | `G2-IMG-006`, `018`, `022`, `027` | Partial (exact ms not decompiled) |
| `ANIM-06` | `exam_story` narrative particle scenes | Each `Continue` tap (`024–038`) | Red problem scenes -> green review wall -> green mission mirrors | ~3-5s per scene; loops subtle drift | `Continue` withheld during initial reveal | Custom Canvas (`ia.C4878f2`/`fa.f`) + `ob_story_*.ogg` | `G2-IMG-024..038`, `G2-VID-003` | Verified |
| `ANIM-07` | Goal dot-ring intensity preview | Selecting `2/4/6/8 hr` on `039` | Faint empty ring -> 2 green glowing rings for `4 hr` | Instant/short transition | Re-selecting changes lit rings | Canvas dot ring | `G2-IMG-039`, `G2-IMG-041` | Verified |
| `ANIM-08` | Gift box open + confetti burst | Tapping `gift_box_v2_choice_0` | 3 closed boxes -> lid opens revealing `80% OFF` card + confetti | ~3-4s auto-navigates to paywall | No dismiss during animation | Compose + bundled gift/confetti assets | `G2-IMG-042..045` | Partial (exact asset path not traced) |
| `ANIM-09` | `R.raw.loading_rega` dotLottie | `Uc.j` when `z16 == true` | Unknown at runtime | `2.00s` @ 60fps, `loop=true` (static metadata) | Unknown | `U.k.e` Lottie wrapper | `G2-DEX-001` (`Uc_j.java:10483`) | Static only |
| `ANIM-10` | `mascot_{center,left,right}.lottie` | Not observed (no direct `R.raw` ref) | Eye-gaze only (`#FF8000` owl) | `7.05s / 4.98s / 5.00s` @ 60fps (static metadata) | Unknown | dotLottie v1.0 | Gate 1 `lottie_inventory.json` | Static only (indirect ref possible) |
| `ANIM-11` | `clap/salute/wow_animation.lottie` | Group Live Focus reactions (`Ct.b.m()`) | Floating emoji reaction bubbles | `3.55s` @ 60fps (static metadata) | Unknown | dotLottie v1.0 (8 WebPs) | Gate 1 `ev_e40dceb6...` | Static only |

---

## 4. Mascot Interaction Findings (Flow C)

| Test ID | Screen | Initial State | Action | Result |
|---|---|---|---|---|
| `G2-TEST-M01` | Set up first study schedule (`047`, `regabubbleonright`) | Lime-green Rega + `"Set up your first study schedule"` | Tap mascot portrait `(111, 255)` | **No-op.** Expression and bubble text unchanged. Bounds shifted `y=185 -> 188` purely from `regaFloat`. |
| `G2-TEST-M02` | Pre-permission screen (`050`, `Uc.j` / `regaftbubble_no_ripple_clickable_4`) | Lime-green Rega + `"We need a few permissions..."` | Tap mascot portrait `(360, 948)` | **No-op.** Expression and bubble text unchanged. Bounds shifted `y=844 -> 838` inside fixed clickable box `[256,843][465,1052]`. |
| `G2-TEST-M03` | Schedule screen (`047 -> 048`) | Unselected cards | Tap `"Morning"` card | Card highlights + `Seal Check` icon; Rega bubble text does NOT change. |
| `G2-TEST-M04` | Exit paywall (`045 -> 046`) | Happy Rega absent on paywall | Tap `X` close button | Bottom sheet shows **worried** pose (`rega_v1_worried.webp`) above `"Are you sure you want to lose the Offer?"` — expression swap driven by **screen context**, not animation state machine. |
| `G2-TEST-M05` | Usage permission (`G2_REAL_AUTH_DISMISS_001`) | Writing pose | Screen entry | Renders **`short_onboarding_rega_permission.webp`** (pencil + notebook) inside `regabubbleonright`. |
| `G2-TEST-M06` | Post-permission `HomePageActivity` (`G2_REAL_HOME_001`, `REAL_PROFILE_001`, `REAL_SETTINGS_003_WIDGETS`) | First-run focus prompt / PRO card / Widget preview | Screen entry | Confirmed 3 more live static 3D green bowl-head Rega placements: centered prompt, pointing PRO pose, and `rega_goal_widget_reading` inside `Add Widgets`. |
| `G2-TEST-M07` | `FTOverlayActivity` live focusing pill (`G2_REAL_FOCUS_006_NOW`, `018_STOP_DIALOG`) | `4.3k+ focusing` / `3.9k+ focusing` | Active focus session | **`assets/peeps/` upgraded to `VERIFIED_RUNTIME`:** overlapping Open Peeps SVG avatars render live beside the pulsing green dot. |

**Takeaway for The Future You:** ReGain achieves high perceived "companion life" with **very cheap engineering**: 4–6 static character poses selected per screen/context + ONE tiny GPU `translationY` bob (`±2.5%` of avatar size) + a rounded speech bubble + selective `AnimatedVisibility`! No heavy Rive runtime or complex state machine is required for MVP.

---

## 5. Recommended Original Companion Architecture for The Future You

**Do NOT copy ReGain's bowl-head character, orange owl, names, copy, or `.webp`/`.lottie` assets.** Build an original minimal geometric/illustrated Future You companion using:
- **Engine for MVP:** Static crisp original SVG/WebP/VectorDrawable pose set (`6` poses) + `rememberInfiniteTransition` GPU `translationY` (`±2dp`, `2400ms`, **disabled when system animator scale = 0 / reduced-motion preference enabled!**) + `Crossfade(200ms)` between poses. Avoid heavy full-screen particle Canvases (ReGain hit 33.3% jank on API 31 mid-range hardware!).
- **Proposed Future You state model (clean enum, independent of UI):**
  `IDLE` | `LISTENING` | `PROCESSING` | `FEEDBACK_READY` | `ENCOURAGEMENT` | `ERROR`
- **Accessibility fix over ReGain:** Mark decorative floating translation `clearAndSetSemantics` or `contentDescription = null` when paired with bubble text so TalkBack focus boxes don't physically drift up/down every frame!
