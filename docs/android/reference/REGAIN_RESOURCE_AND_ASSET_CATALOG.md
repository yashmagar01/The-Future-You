# ReGain Resource and Asset Catalog (`ai.regainapp` v78.4.2204)

**Document ID:** `RESOURCE-CATALOG-001`  
**Sources:** `zip_inventory.json` (5,394 entries), `decoded/` (Apktool `2.12.1`), `jadx_res/` (`jadx 1.5.6 --no-src`), `font_metadata.json`, `lottie_inventory.json`, `raw_json_inventory.json`, `peeps_manifest.json`, `res_tokens.json`, REA `decode_android_resources` (`ev_937ae91f...`).

> All assets are cataloged strictly for reference research. Do **not** copy proprietary artwork, animations, audio, or non-OFL fonts into The Future You.

---

## 1. Summary Inventory by Category

| # | Category | Count / Location | Representative Examples | Notes |
|---:|---|---|---|---|
| 1 | Branding & Launcher Icons | 31 `mipmap-anydpi-v26` + density mipmaps | `ic_launcher_round`, 28 `ic_launcher_streak_*` | Paired with 28 `StreakIcon_*` activity aliases |
| 2 | Onboarding | 6 JSONs (`assets/onboarding/`), 3+ dotLottie, 2+ MP4, `48` `ob_*` audio, `assets/ob_hammer/scene.html` | `intro_screen.lottie`, `existing_user_intro.lottie`, `short_onboarding_radar.mp4`, `reel_counter_intro.mp4`, `exam_story_stats.json`, `exam_story_voice.json` (235 clips) | Heavy exam-prep & social-proof story onboarding; `ob_hammer/scene.html` is 913 KB Three.js r128 WebView |
| 3 | Home & Focus Timer | `res/raw/ft_rega_prompts.json` (904 lines), `ft_music_notes.json`, `focus_pomodoro.lottie`, `pm_homepage_intro.lottie`, `schedules.lottie` | `c68_schedule_promo.json`, `fg_focusing_lottie.lottie`, `ft_member_loading.lottie` | Glance home-screen widget layouts dominate `res/layout/` |
| 4 | Navigation & Permissions | Permission dotLotties + XML configs | `accessibility_permission*.lottie` (3), `background_permission.lottie`, `display_over_other_apps.lottie`, `xiaomi_display_over_other_apps.lottie`, `notification_blocking.lottie` | Vendor-specific permission guides (Redmi/Samsung/Xiaomi) |
| 5 | Profile & Avatars | 314 files under `assets/peeps/` | 312 SVGs + `manifest.json` (174 declared) + 1 `.backup` | Dynamic Open Peeps SVG avatar generator (see `REGAIN_AVATAR_SYSTEM_ANALYSIS.md`) |
| 6 | Settings & Blocks | `assets/c68/*.svg` (11), `res/xml/` (27) | `ultra_strict.svg`, `blocked_apps_shield.svg`, `bolcked_apps_preview_lottie.lottie`, `strict_mode_*.lottie` | Blocking/accessibility/device-admin domain (excluded from Future You) |
| 7 | AI Companion (Rega) | `119` `drawable-nodpi/*rega*/*mascot*` (`158` across all `drawable*`/`mipmap*`), `483` `res/raw/rega_*` audio clips, `assets/AICoach.db` (732 rows) | `rega_goal_widget_*` (11), `rega_wmood_*` (58+), `rega_milestone_*` (9), `rega_streak_s1..s5`, `rega_counter_face_s1..s5`, `loading_rega.lottie`, `mascot_{center,left,right}.lottie` | `mascot_*.lottie` unreferenced in DEX/XML |
| 8 | Loading States | 5 dotLotties | `loading_rega.lottie` (15 KB), `usage_loading.lottie` (48 KB), `weekly_report_loading.lottie` (1.3 KB), `focus_group_image_loader.lottie`, `three_user_loading.lottie` | Lightweight spinners/skeletons |
| 9 | Rewards, Streaks & Reactions | `24` `study_streak_*.json` Lotties, `5` `rewards_*_lottie.lottie`, `5` emoji reaction `.lottie`, `163` `study_*` audio, `assets/study_streak/sound_manifest.json` | `clap_animation.lottie`, `salute_animation.lottie`, `wow_animation.lottie`, `fire_animation.lottie`, `hundred_animation.lottie`, `streak_celebration.lottie`, `streak_confetti.lottie`, `gift.lottie` | Reactions are floating emoji bursts for group live focus |
| 10 | Illustrations / Comparison | `before_after_regain.{lottie,webp}`, `with_without_regain_graph.lottie`, `weekly_report_empty.lottie` | `c68/*.svg` (11), `drawable-nodpi/` (259 files) | `with_without_regain_graph` is 4.3 KB pure vector |
| 11 | Audio | `738` total audio files in `res/raw/` | `.mp3`: 653, `.ogg`: 56, `.m4a`: 18, `.wav`: 11 | Prefixes: `rega`: 483, `study`: 163, `ob`: 48, `after`: 14, `free`: 10, `focus`: 5, `gift`: 4, `regain`: 3, `streak`: 3, `wf`: 3, `badge`: 1, `click`: 1 |
| 12 | Video | `7` MP4 files in `res/raw/` | `c68_feature_notifications.mp4` (506 KB), `c68_feature_shorts.mp4` (513 KB), `c68_feature_strict.mp4` (199 KB), `c68_feature_uninstall.mp4` (180 KB), `c68_feature_youtube.mp4` (512 KB), `reel_counter_intro.mp4` (744 KB), `short_onboarding_radar.mp4` (1.35 MB) | Total ~4.0 MB bundled MP4s (duration/fps/resolution not ffprobed in Gate 1) |
| 13 | Fonts | `16` files in `res/font/` | Detailed in Section 2 | `instrument_sans_*` dominates DEX refs (210 hits) |
| 14 | Animations (XML/Lottie) | `54` `.lottie` + `27` `.json` Lotties + `80` `res/anim/` + `37` `res/animator/` + `24` `res/interpolator/` | See `REGAIN_MASCOT_AND_ANIMATION_ARCHITECTURE.md` | All 54 `.lottie` are ZIP dotLottie containers; 0 state machines |
| 15 | Third-Party Resources | `assets/io/michaelrocks/libphonenumber/` (543), `rzp_config_customui.json`, `otpelf.js`, `lets_encrypt_roots.pem`, billing binarypbs | AndroidX/M3/Glance/Facebook/Razorpay layouts & strings | `box_*` layouts (majority of `621` `res/layout/` files) belong to Jetpack Glance |
| 16 | Config / Data / Strings | `assets/ab_tests.json` (123 tests), `res/raw/` 10 data JSONs, `5,057` strings (`4,788` app-prefixed) | `app_category_offline.json` (177 KB), `notification_channel_meta.json` (1.74 MB), `avg_usage_data_before_our_app.json` (94 KB), `focus_guilt_trip_notifications.json`, `jokes.json`, `user_reviews.json` | 86 selectable string locales (`values-*`) |

---

## 2. Font Inventory, SFNT Metadata & License Audit (`res/font/`, 16 Files)

| File (`res/font/`) | Size (B) | Weight | Variable (Axes) | Family / Subfamily | License / Copyright Evidence | DEX ID Refs | Safe Alternative / Status |
|---|---:|---:|---|---|---|---:|---|
| `instrument_sans_regular.ttf` | 68,032 | 400 | No | Instrument Sans / Regular | **SIL OFL 1.1** (2022 Instrument Sans Authors) | **67** (c1:53, c3:14) | Primary UI font; source cleanly from Google Fonts if adopted |
| `instrument_sans_semibold.ttf` | 68,252 | 600 | No | Instrument Sans / SemiBold | **SIL OFL 1.1** | **64** (c1:45, c3:19) | Same |
| `instrument_sans_medium.ttf` | 68,276 | 500 | No | Instrument Sans / Medium | **SIL OFL 1.1** | **44** (c1:39, c3:5) | Same |
| `instrument_sans_bold.ttf` | 68,088 | 700 | No | Instrument Sans / Bold | **SIL OFL 1.1** | **35** (c1:25, c3:10) | Same |
| `clash_display.ttf` | 88,064 | 700 | Yes (`wght`: 200..700) | Clash Display Variable / Bold | ITF Proprietary/FFL (2021 Indian Type Foundry; no license file inside APK for Clash Display) | **12** (c1:4, c3:7, c4:1) | Do **not** copy; verify Fontshare FFL terms or use Google Fonts display OFL alternative |
| `clash_display_medium.ttf` | 45,784 | 500 | No | Clash Display / Medium | ITF FFL (same) | **2** (c3:2) | Same |
| `clash_display_regular.ttf` | 45,640 | 400 | No | Clash Display / Regular | ITF FFL (same) | **1** (c3:1) | Same |
| `cabinet_grotesk_bold.otf` | 38,148 | 700 | No | Cabinet Grotesk / Bold | ITF Free Font License v2.0 (`assets/font_licenses/cabinet_grotesk.txt`, 17 Aug 2026) | **1** (c3:1) | Do **not** copy from APK |
| `anton_regular.ttf` | 161,588 | 400 | No | Anton / Regular | **SIL OFL 1.1** | **1** (c4:1) | Optional display OFL |
| `inter_extrabold.ttf` | 327,324 | 800 | No | Inter / ExtraBold | Inter Project Authors (SIL OFL upstream; embedded `lic` field blank) | **1** (c1:1) | **Already Future You's target font** (source from Google Fonts) |
| `inter_regular.ttf` | 324,820 | 400 | No | Inter / Regular | Inter Project Authors (same) | **1** (c1:1) | Same |
| `manrope_bold.ttf` | 96,800 | 700 | No | Manrope / Bold | **SIL OFL 1.1** | **1** (c3:1) | OFL alternative |
| `manrope_extrabold.ttf` | 97,524 | 800 | No | Manrope / ExtraBold | **SIL OFL 1.1** | **1** (c3:1) | Same |
| `manrope_regular.ttf` | 96,832 | 400 | No | Manrope / Regular | **SIL OFL 1.1** | **1** (c3:1) | Same |
| `roboto_medium_numbers.ttf` | 3,316 | 500 | No | Roboto Medium / Regular | Google Inc. (2011) | **1** (c3:1) | Subset numerals font |
| `optimistic_vf.ttf` | 50,852 | 400 | Yes (`wdth`, `wght`, `ital`, `DRKM`) | Optimistic VF App / Regular | **Meta Platforms, Inc. proprietary** (Facebook) | **0** | **Do NOT use** (proprietary + unused) |

XML `@font/` refs appear only in 6 layouts: `regain_chronometer.xml`, `regain_toast.xml`, `widget_pro_offer_2x2.xml`, `widget_pro_offer_4x2.xml`, and `com_facebook_sso_noapp_dialog.xml` (default + land).

---

## 3. Gate 1 Completeness & Limitations

- Image pixel dimensions/alpha, audio durations/sample-rates, and MP4 stream metadata (`ffprobe`) were **not** enumerated for all 738 audio files, 7 MP4s, and ~1,700 drawables in Gate 1 to preserve disk/context budgets. Targeted inspection covered key mascot Lotties, sprite WebPs, and Open Peeps SVG samples. Full machine-readable file inventories reside in `.reverse-engineering/regain-78.4.2204/meta/`.
