# ReGain Mascot and Animation Architecture (`ai.regainapp` v78.4.2204)

**Document ID:** `ANIMATION-MASCOT-001`  
**Analyzed:** 2026-12-14 (UTC)  
**Scope:** Gate 1 static evidence + rendered vector/sprite frame inspection. Runtime emulator capture and transition timings are pending **Gate 2**.

---

## 1. Executive Answer: Simple Animation Player or State-Driven Companion?

**DIRECT verdict:** ReGain's live **Rega** companion is a **hybrid, event-driven state machine built mostly from static mood sprites + pre-baked voice/text banks + selective dotLottie loaders** — **NOT** a Rive state machine and **NOT** driven by the three `mascot_*.lottie` files.

Specifically:
1. **`mascot_center.lottie`, `mascot_left.lottie`, `mascot_right.lottie`** are **unreferenced in DEX and XML** (appear only in `res/values/public.xml`). They are legacy/unused pure-vector dotLottie v1.0 eye-gaze loops (no body motion, no markers, no state machine).
2. **`clap_animation.lottie`, `salute_animation.lottie`, `wow_animation.lottie`** (plus `fire_animation.lottie`, `hundred_animation.lottie`) are **NOT mascot animations**. Visual sprite extraction and `Ct.b.m()` (`ev_e40dceb6...`) prove they are **Group Live Focus emoji reaction bubbles** (`GroupReactionEntity`).
3. **Rive is absent.** Zero `librive-android.so`, zero `.riv` files, zero Rive runtime classes. Only a legacy analytics enum string (`APP_INIT_RIVE_INITIALIZED` in `k0.a.<clinit>`) remains.
4. **Live Rega rendering (`Uc.j`, lines 10481–10502)** swaps between:
   - `R.raw.loading_rega` dotLottie (`U.k.e(...)` wrapper) when `isLoading` (`z16`) is true.
   - `U.c.s(...)` (animated drawable helper — exact body pending deeper inspection) when `z17` is true.
   - Static drawable (`AbstractC5676y.c(..., "mascot", ...)`) backed by `158` `drawable-nodpi/rega_*` / `mascot*` resources swapped by app state (focusing, widget mood, streak tier `s1..s5`, counter face `s1..s5`, milestones `3..1000`, paywall/exit/permission cues).
5. **Voice & copy are offline-first pre-baked banks:**
   - `res/raw/ft_rega_prompts.json`: `904` pre-authored prompt strings across `9` focus-timer event buckets (`start_session`: 100, `press_back_when_active`: 97, `pause_session`: 90, `continue_session`: 97, `completed_half_session`: 97, `motivational_quotes`: 235, `ten_minutes_left`: 41, `paused_for_more_than_5_minutes`: 97, `motivational_quotes_home_screen`: 50).
   - `assets/AICoach.db`: Room SQLite DB with `732` pre-generated `AICoachResponseData` rows keyed by `(gpt_model, app_id, app_type, usage_minutes_bucket, time_of_day_bucket)` — avoiding live LLM latency/cost on every intervention.
   - `res/raw/rega_*`: `483` bundled audio clips (+ `163` `study_*` and `48` `ob_*`).
   - `assets/onboarding/exam_story_voice.json`: `235` ElevenLabs (`model: "eleven_v4"`, `voice: "lulu"`) voice clips.

---

## 2. Lottie & dotLottie Inventory (Re-Verified vs. Preliminary Claims)

| Metric | Preliminary | Verified (DIRECT) | Notes |
|---|---:|---:|---|
| `.lottie` files in `res/raw/` | 58 | **54** | ALL 54 are ZIP-based dotLottie containers (`50 4B 03 04`) |
| `.json` Lottie files in `res/raw/` | — | **27** | 24 `study_streak_*` (with `markers` + `slots`), `c68_schedule_promo.json`, `ft_music_notes.json` (+10 non-Lottie data JSONs) |
| Total Lottie animations in `res/raw/` | 58 | **81** | 54 `.lottie` + 27 Lottie `.json` |
| dotLottie files with state machines (`s/`) | Unknown | **0** | None of the 54 `.lottie` archives contain state machine specs |

---

## 3. Deep Analysis of Key Animations (Verified Metadata + Frame Renders)

| Resource | ID | Container | Size | Dim (px) | FPS | Frames / Dur | Layers / Precomps / Imgs | Visual / Code Semantics (DIRECT) |
|---|---|---|---:|---:|---:|---:|---|---|
| `mascot_center.lottie` | `0x7f120078` | dotLottie v1.0 | 4,198 B | 85×77 | 60 | 423 / **7.05 s** | 1 top / 42 precomps / 0 imgs | Orange hourglass/owl vector (`#ff8000`, `#5c2e00`, `#fcfffa`, `#3d3b3b`, `#0d0d0d`, `#000000`). **Eye-gaze only** (`ks.p`: 4 animated props; pupils pause at `[50007.25, 49976.23]` / `[49985.23, 49976.23]`, shift `(+3.5, +13)` at f=242–346, return f=424; specular shifts `+8` then `-9`). **Unreferenced in DEX/XML.** |
| `mascot_left.lottie` | `0x7f120079` | dotLottie v1.0 | 4,148 B | 85×77 | 60 | 299 / **4.983 s** | 1 top / 42 precomps / 0 imgs | Same body vector. Pupils sit at `x=50014.25 / 49992.23` (**+8px right** vs `mascot_right`!) and move vertically `-12px` at f=88–180; specular shifts `+12` down at f=0–90. **Unreferenced in DEX/XML.** |
| `mascot_right.lottie` | `0x7f12007a` | dotLottie v1.0 | 4,031 B | 85×77 | 60 | 300 / **5.00 s** | 1 top / 40 precomps / 0 imgs | Same body vector. Only 2 animated `ks.p` props (`x=50006.25 / 49984.23`, shift `+13` down at f=0–90, return f=90–180). **Unreferenced in DEX/XML.** |
| `loading_rega.lottie` | `0x7f120077` | dotLottie v1 | 15,035 B | 100×100 | 60 | 120 / **2.00 s** | 7 top / 1 precomp / 1 PNG (`206×206`) | Orange Rega mascot PNG inside `#2e9d06` green rotating/circular spinner ring. **Used live in `Uc.j:10483,11165`.** |
| `intro_screen.lottie` | `0x7f120073` | dotLottie v1 | 33,802 B | 380×360 | 60 | 1197 / **19.95 s** | 42 top / 16 precomps / 9 imgs | Onboarding intro hero animation. Colors: `#113601`, `#b0d9fb`, `#decafd`, `#ffe9ad`. **Used in `Fa.c0:111`.** |
| `existing_user_intro.lottie` | `0x7f120051` | dotLottie v1 | 30,875 B | 336×284 | 60 | 1197 / **19.95 s** | 51 top / 17 precomps / 10 imgs | Returning-user onboarding/group intro. **Used in `Bg.e`.** |
| `before_after_regain.lottie` | `0x7f120016` | dotLottie v2 | 294,296 B | 360×310 | 60 | 679.8 / **11.33 s** | 7 top / 17 precomps / 3 imgs | Comparison animation. **Unreferenced by resource ID in DEX** (static `before_after_regain.webp` exists in `drawable-nodpi`). |
| `with_without_regain_graph.lottie` | — | dotLottie v2 | 4,300 B | 280×175 | 60 | 84.6 / **1.41 s** | 20 top / 16 precomps / 0 imgs | Pure vector chart (`#82d65c` green vs `#fa911f`/`#ff8000` orange). **Used in `U5.h`.** |
| `clap_animation.lottie` | `0x7f12004a` | dotLottie v1 | 20,907 B | 82×192 | 60 | 213 / **3.55 s** | 4 top / 11 precomps / 8 WebP | Clapping-hands **emoji reaction burst** (NOT Rega). **Used in `Ct.b.m()`.** |
| `salute_animation.lottie` | `0x7f12029e` | dotLottie v1 | 16,561 B | 82×192 | 60 | 213 / **3.55 s** | 4 top / 11 precomps / 8 WebP | Saluting-face **emoji reaction burst** (slightly clipped right edge in source WebP). **Used in `Ct.b.m()`.** |
| `wow_animation.lottie` | — | dotLottie v1 | 20,727 B | 82×192 | 60 | 213 / **3.55 s** | 4 top / 11 precomps / 8 WebP | Surprised/wow-face **emoji reaction burst**. **Used in `Ct.b.m()`.** |

**Important Correction on Naming (`mascot_left` vs `mascot_right`):** Keyframe inspection proved `mascot_left`'s pupils sit **+8 px right** of `mascot_right` (and only `mascot_left` has a `-12 px` vertical upward shift, whereas `mascot_right` shifts `+13 px` down). Their filenames therefore do **not** reliably imply "looking left/right" without context, and they are unreferenced in DEX anyway.

**Additional Animation Mechanisms Discovered:**
- **3D WebView scene:** `assets/ob_hammer/scene.html` (913 KB, Three.js r128 MIT inlined, base64 Clash Display font) — loaded by `Dj.L0` for onboarding offer hammer scene.
- **24 `study_streak_*.json` Lotties:** Full-phone `412×892 @ 60 fps` (5.5–7.2 s) celebratory animations using Lottie **`markers`** and **`slots`**, synced to audio/haptic cue manifests in `assets/study_streak/sound_manifest.json` (`hit_ms`, `lead_ms`, `vib`).
- **Central Lottie wrapper (`U.k.e()`):** `lottieanimationwrapper_clickable_1`, wraps Compose Lottie (`rememberLottieComposition`/`animateLottieCompositionAsState` obfuscated as `Uf.c.m` + `Ug.g.p`), accepts `isPlaying`, `iterations` (`Integer.MAX_VALUE` vs `1`), `contentScale`, optional click callback, and completion callback (`C4629x`).

Contact sheets rendered locally (Skia `144.1` pure-vector renderer + Pillow sprite sheets) are stored under `.reverse-engineering/regain-78.4.2204/contact_sheets/` (ignored, not copied into app).

---

## 4. Mascot Analytics Events (`k0.a.<clinit>`)

`DIRECT` strings confirming interactive prompt & mascot tracking:
- `AI_MASCOT_PROMPT_SHOWN`
- `AI_MASCOT_PROMPT_ACTION_CLICKED`
- `AI_MASCOT_PROMPT_DAILY_UPDATE`
- `AI_MASCOT_PROMPT_LIKED` / `AI_MASCOT_PROMPT_DISLIKED`
- `FT_MASCOT_CLICKED` / `FT_MASCOT_HOME_CLICKED`
- `FOCUS_ONBOARDING_REGA_CLICKED`

---

## 5. Pending Gate 2 Runtime Questions

- Exact visual appearance and timing of `loading_rega` and `U.c.s(...)` on live screens.
- Whether `mascot_center/left/right` are truly dead or dynamically fetched via `Resources.getIdentifier()` at runtime (low likelihood; zero string hits for `"mascot_center"`, `"mascot_left"`, `"mascot_right"` anywhere in DEX or assets).
- Exact transition behavior when Rega prompts swap mood sprites or react to user taps.
