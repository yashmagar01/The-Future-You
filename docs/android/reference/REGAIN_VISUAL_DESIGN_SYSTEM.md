# ReGain Visual Design System (Gate 1 Static Extraction)

**Document ID:** `DESIGN-SYS-001`  
**Status:** Gate 1 complete (exact static tokens from `Lh.b`, `res/values/colors.xml`, `res/font/`, `Pv.i`, `ak.V5`/`ak.U5`). Runtime screenshot calibration, spacing/dp geometry, corner radii, and elevation measurements are pending **Gate 2**.

---

## 1. Theme Polarity & System Bars (DIRECT)

- **Dark-first application:** `HomePageActivity` uses `@style/AppTheme.Dark.SplashScreen`, sets light system bar icons to `false` (i.e., **white icons on dark bars**), and calls `window.setNavigationBarColor(Color.parseColor("#0D0D0D"))`.
- `res/values-night/colors.xml` contains **zero** app-owned overrides because dark-theme colors live directly in Jetpack Compose (`Lh.b`, `classes3.dex`).
- **Important adaptation note for The Future You:** Future You's `DESIGN.md` specifies a **calm editorial light theme** (`#FAF8F5` warm paper, ink `#1E1E1E`, deep green accent `167 76% 28%`). Do **not** blindly copy ReGain's `#0D0D0D` dark surface unless Gate 2 review explicitly changes product theme direction; adapt the **hierarchy, contrast discipline, and surface ramp structure** instead.

---

## 2. Recovered Exact Color Tokens (`Lh.b` + `res/values/colors.xml`)

### 2.1 Brand & Accent

| Role | Field / Resource | Hex (ARGB) | Classification |
|---|---|---|---|
| Primary brand green | `Lh.b.f18476O` / `color/primary_green` | `#FF83D65C` | DIRECT (High) |
| Primary green 20% / 40% tint | `Lh.b.f18478R` / `f18480T` | `#3383D65C` / `#6683D65C` | DIRECT (High) |
| Secondary brand orange | `Lh.b.f18477P` / `color/secondary_orange` | `#FFFF8000` | DIRECT (High) |
| Secondary orange 20% tint | `Lh.b.f18479S` | `#33FF8000` | DIRECT (High) |
| Deep forest splash BG | `Lh.b.Q` / `color/splash_bg` | `#FF113601` | DIRECT (High) |
| Deep forest tint | `Lh.b.f18463A0` | `#FF0F2F00` | DIRECT (High) |

### 2.2 Neutral Dark Surface Ramp (`Lh.b`)

| Surface Tier | Field / Resource | Hex (ARGB) | Classification |
|---|---|---|---|
| Base background / Nav bar | `Lh.b.f18475N`, `f18520u`, `HomePageActivity` | `#FF0D0D0D` | DIRECT (High) |
| Surface 1 | `Lh.b.f18474M` | `#FF111211` | DIRECT (High) |
| Dark surface (tinted green) | `Lh.b.f18527y` / `color/dark_surface` | `#FF111412` | DIRECT (High) |
| Surface 2 | `Lh.b.f18473L` | `#FF171817` | DIRECT (High) |
| Surface 3 | `Lh.b.K` | `#FF20211F` | DIRECT (High) |
| Surface 4 / elevated border | `Lh.b.J` | `#FF323332` | DIRECT (High) |
| Muted text / secondary | `Lh.b.f18472I` | `#FF888A87` | DIRECT (High) |
| Neutral 90 / light border | `Lh.b.f18471H` / `color/neutral90` | `#FFCBCCCA` | DIRECT (High) |
| Primary text / neutral 100 | `Lh.b.f18468E` / `color/neutral100` | `#FFFCFFFA` | DIRECT (High) |
| Text 20% / 10% alpha | `Lh.b.f18469F` / `f18470G` | `#33FCFFFA` / `#1AFCFFFA` | DIRECT (High) |

### 2.3 Material 3 Legacy/Tonal Tokens (`Lh.b`)
- Forest/teal M3 core: `#FF00382A`, `#FF0761A4`, `#FF8A5100`, `#FFBA1A1A`, `#FF191C1B`, `#FF1D201F`, `#FF272B29`, `#FF323633`, `#FF404944`, `#FF5C5F5D`, `#FF89938E`, `#FFC4C7C4`, `#FFFFB86E`, `#FF9FCAFF`, `#FFFFB4AB`, `#FFFF8D80`, `#80FF7D6D`.

### 2.4 Semantic, Category & Pastel Tokens (`Lh.b` + `colors.xml`)
- Accents (+ 20% tinted pills `#33...`): Blue `#FF3583F0`, Purple `#FF914EF9`, Magenta `#FFC72D78`, Gold `#FFFFD640`, Red `#FFFF3244`, Teal `#FF1BB0B5`, Coral `#FFFF4756`.
- Pastel onboarding cards (matching `intro_screen.lottie`): Sky `#FFB0D9FB`, Lavender `#FFDECAFD`, Pink `#FFF4C3FB`, Peach `#FFFFD9B2`.
- Dark-tinted status cards: Green `#FF162410`, Amber `#FF2A2513`, Red `#FF402728`, Brown `#FF402F22`.
- Pro offer metallic gold (`colors.xml`): `#F8DE9A` -> `#EDC877` -> `#D9AB58` -> `#EAC273`, button `#4E3818` -> `#2E1F0B`, ink `#33240D`.
- Streak milestone progression (`colors.xml`): emerald `#108E64` (d3), `#0E815A` (d7), `#0D7351` (d14) -> blue `#1E70B8` (d30), `#1C68AB` (d50), `#1A609E` (d100) -> amber/rust `#C15A15` (d200), `#B35414` (d365), `#A54D12` (d500), `#974711` (d1000).
- Overlay dimmers (`colors.xml`): `#99000000` (60%), `#CC000000` (80%).

---

## 3. Typography System (`ak.V5`, `ak.U5`, `res/font/`)

- **Primary UI font:** **Instrument Sans** (`regular`, `medium`, `semibold`, `bold` — 210 DEX resource ID refs; **SIL OFL 1.1**).
- **Secondary display/headline font:** **Clash Display** (`variable` + `medium` + `regular` — 15 DEX refs; Fontshare ITF FFL — verify license separately or substitute an OFL display font).
- **Additional minor fonts:** Manrope (3 refs, OFL), Inter (2 refs, OFL), Cabinet Grotesk Bold (1 ref, ITF FFL v2.0), Anton Regular (1 ref, OFL), Roboto Medium Numbers (1 ref).
- **Do not use:** `optimistic_vf.ttf` (Meta proprietary, 0 DEX refs).
- **Compose Typography Scale (`ak.V5` / `ak.U5` -> `dk.d0` -> `dk.a0`):** Uses a **30-slot** Material-3-extended typography scale (`ordinal 0..29` mapped by `ak.V5.a(c0, Composer)` from 15 base tokens in `dk.d0` referencing font families/sizes/line-heights/weights/tracking in `dk.a0`). Exact `sp`, line-height, and letter-spacing literals from `dk.a0` remain to be decoded in Gate 2 alongside runtime screenshots.

---

## 4. Partial Geometry Observed Statically (`Fa.c0`, `Pv.i`, `Ct.b`)

- Intro hero backdrop circles (`Fa.c0:111-121`): concentric translucent circles at `299dp` and `170dp` (scaled by `f10`), `10%` white opacity (`#1AFCFFFA`).
- Avatar swatch grid (`Pv.i`): `48dp` swatch + `2dp` stroke × 6 spacing = `60dp` cell size, `16dp` horizontal screen margin, `20dp` top padding, `10dp` / `4dp` gaps.
- Live focus reaction row (`Ct.b.m`): `24dp` icon / `18dp` companion size, `8dp` horizontal spacing.

*(Full screen margins, card radii, button heights, bottom navigation bar height, and spacing cadence will be calibrated from Gate 2 runtime screenshots.)*
