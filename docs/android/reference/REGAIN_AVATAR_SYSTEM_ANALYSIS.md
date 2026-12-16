# ReGain Avatar System Analysis (`assets/peeps/`)

**Document ID:** `RESOURCE-AVATAR-001`  
**Analyzed:** 2026-12-14 (UTC)  
**Primary Sources:** `assets/peeps/manifest.json`, `assets/peeps/**/*.svg`, `Nv.g` (`SvgAssetManager`), `Sv.i` (`PeepsConfig`), `Sv.e`, `Pv.i` (`jadx 1.5.6 --single-class`, `classes4.dex`).

---

## 1. Classification Verdict

The `assets/peeps/` subsystem is **NOT** a static illustration dump and is **independent of the Rega mascot**. It is a **runtime-composable, user-customizable Open Peeps SVG avatar generator** (`NavigateToAvatarGeneratorDestination(peepsConfig=...)`).

| Evidence | Classification | Confidence |
|---|---|---|
| `assets/peeps/manifest.json` declares `version: "1.0.0"`, `total_components: 174`, across 7 categories (`accessories`, `face`, `facialHair`, `hair`, `pose_bust`, `pose_sitting`, `pose_standing`) | DIRECT | High |
| Archive actually contains **314** entries under `assets/peeps/`: `312` `.svg`, `1` `manifest.json`, `1` `.backup` | DIRECT | High |
| Extra unmanifested SVGs (160 files) live under `body/` (24), `facial_hair/` (16 duplicate snake-case dir), and additional variants inside `accessories/`/`hair/`/`pose_*` | DIRECT | High |
| `Sv.i` (`classes4.dex`) models avatar state as `PeepsConfig(body, hair, face, facialHair, accessory, colorScheme, customColors, backgroundColor)` | DIRECT | High |
| `Nv.g` (`SvgAssetManager`, `classes4.dex`) loads SVGs from `assets/peeps/`, parses viewBox with **AndroidSVG** (`p694y3.c`), applies per-part `translate`/`scale` overrides, substitutes color tokens, and caches raw XML in an in-memory `LinkedHashMap` | DIRECT | High |
| `classes.dex` defines route `NavigateToAvatarGeneratorDestination(peepsConfig=` and `NavigateToAvatarNudgeBS` | DIRECT | High |

---

## 2. Asset Inventory & Category Breakdown

| Folder in `assets/peeps/` | Total Files on Disk | Declared in `manifest.json` | Loader Mapping in `Nv.g.g()` |
|---|---:|---:|---|
| `accessories/` | 9 | 9 | `"accessory"` -> `accessories/` |
| `face/` | 40 | 33 | `"face"` -> `face/` |
| `facialHair/` | 16 | 16 | `"facialhair"` -> `facialHair/` |
| `facial_hair/` | 16 | 0 | **Not referenced** by `Nv.g.g()` (duplicate/legacy folder) |
| `hair/` | 91 | 51 | `"hair"` -> `hair/` |
| `pose_bust/` | 40 | 28 | `"body"` (explicit whitelist of 40 names) |
| `pose_sitting/` | 27 | 11 | `"body"` (explicit whitelist of 27 names) |
| `pose_standing/` | 50 | 26 | `"body"` (fallback branch) |
| `body/` | 24 | 0 | **Not referenced** by `Nv.g.g()` |
| Root (`manifest.json`) | 1 | — | Metadata |
| **Total** | **314** (312 SVG + 1 JSON + 1 `.backup`) | **174** | — |

Note: `Nv.g.g()` (`src_targeted/Nv_g.java:388`) whitelists additional names beyond `manifest.json` (e.g., `Tee`, `GymShirt`, `ClosedLegsColorPants`, `RelaxedTee`), confirming the loader also resolves unmanifested variants.

---

## 3. Dynamic SVG Templating & Layering Pipeline (`Nv.g`)

1. **Template placeholders:** Sample SVGs (`face/Smile.svg`, `hair/Short.svg`) contain literal placeholder tokens instead of hard-coded hex colors:
   - `fill="#outline_color"`
   - `fill="#fill_color"`
   - `fill="#stroke_color"` (checked in `Nv.g.b()`)
   - Fallback placeholders in `Nv.g.g()` (`:458-473`) also use `#clothing_color`, `#hair_color`, `#skin_color`.
2. **Group extraction (`Nv.g.b()`, `:33-60`):** Extracts `<g>...</g>` inner XML (handling `transform='translate(0 459)'` special cases) or inner `<svg>...</svg>` markup.
3. **Bounds calculation (`Nv.g.c()`, `:62-86`):** Uses AndroidSVG `viewBox` (`RectF`), falling back to document width/height or `830x780`.
4. **Hard-coded alignment offsets (`Nv.g.d/e/f()`, `:88-227`):** Applies manual SVG `translate(x y)` / `scale(sx sy)` adjustments per component name (2 accessories, 5 facial hair items, ~45 hairstyles — e.g., `LongAfro` -> `translate(-100 -130)`, `MustacheEight` -> `translate(-240 -75)`, `Eyepatch` -> `translate(0 -60)`).
5. **Fallback behavior (`Nv.g.g()`, `:431-479`):** If exact case path fails, retries `componentName.lowercase(Locale.ROOT) + ".svg"`; if that fails, returns minimal hardcoded SVG `<g id="*-placeholder">` geometry.
6. **Composition method (`Nv.g.a()`, `:350-356`):** JADX failed to decompile the full body (`instruction units count: 3648` switch statement). Exact Z-order layering inside `Nv.g.a()` is therefore marked **UNKNOWN** from Java source (can be inspected in smali or runtime if needed).

---

## 4. Color Palettes (`Sv.e` & `Pv.i`)

- **Skin tones (11 hex swatches, `Pv.i.b` & `Sv.e`):**  
  `#371D12`, `#AE5D29`, `#6B422D`, `#774D34`, `#8F603D`, `#A87248`, `#CF8F63`, `#E1A475`, `#FFC9A6`, `#FFD2B8`, `#FFD9CA`.
- **Avatar background swatches (13 colors, `Pv.i.f24556a`):**  
  `#FCFFFA`, `#B0D9FB`, `#DECAFD`, `#F4C3FB`, `#FFEBA4`, `#BBF6FF`, `#C8FFA4`, `#E86BBB`, `#3583F0`, `#914EF9`, `#C72D78`, `#FFD640`, `#E3636E` (selection ring `#83D65C`).
- **Default `PeepsConfig()` (`Sv.i:113-115`):** `face = SMILE`, `facialHair = NONE`, `accessory = NONE`, `backgroundColor = swatches[11]` (`#FFD640`).
- **Preset color schemes (`Sv.e`):** 5 preset tuples specifying skin (`listO[7]` = `#E1A475`), hair, facialHair/secondary, outline (`#000000`), and clothing/accessory accents.

---

## 5. UI Controls Observed in Code (`Pv.i`)
- Color pickers use Compose `LazyVerticalGrid` with adaptive cell size `48dp + 12dp` (`60dp`), `16dp` horizontal padding, `20dp` top padding, `10dp` horizontal spacing (`4dp` for skin tones).

---

## 6. Intellectual Property & Adaptation Verdict for The Future You

- **DO NOT COPY** ReGain's `assets/peeps/` SVG files or `Nv.g` offsets directly.
- Note: The component names (`Swashbuckler`, `BantuKnots`, `DocStethoscope`, `OneLegUpBW`, `RoboDanceBW`) strongly indicate derivation from **Pablo Stanley's Open Peeps** kit (INFERRED, High; verify upstream license — CC0 — directly if Future You ever wants Open Peeps).
- **Two-month deadline verdict: `EXCLUDE` (P2).** A customizable avatar generator adds significant UI/asset/storage effort unrelated to speaking practice core value (`Record -> Upload -> AI Analysis -> Feedback`). Use simple initials avatars or a single Future You mascot/companion badge in P0.
