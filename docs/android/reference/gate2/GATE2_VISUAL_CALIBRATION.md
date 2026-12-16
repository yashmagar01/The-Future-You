# Gate 2 Visual Calibration

**Document ID:** `G2-DOC-007`  
**Calibration Device:** `vivo V2140` (`<REAL_DEVICE_SERIAL_REDACTED>`, Android 12 / API 31)  
**Display Metrics (`ev_7abf7310...`):** Physical `720x1600`, physical density `300 dpi`, **override density `288 dpi` (`1.800 px/dp`)** -> effective viewport **`400.0 dp x 888.9 dp`**.  
**Safe Area (`action_bar_root`):** `bounds=[0,0][720,1475]` (`y=1475..1600` = `125px` = **`69.4 dp`** 3-button system nav bar; status bar top `~56–68px` visually, `~31–38 dp` approximate).  
**Measurement Tagging:** `[DIRECT-PX]` = UIAutomator XML or unclipped PNG edge scan; `[SAMPLED-RGB]` = 5x5 median pixel sample from PNG; `[RESOURCE]` = static `Lh.b` / `dk.a0` / `dk.d0`; `[APPROX]` = visual estimate.

---

## 1. Calibrated Color Tokens (Runtime vs Static `Lh.b`)

| Token Role | Screen & Coord (`G2_REAL_*`) | `[SAMPLED-RGB]` | `[RESOURCE]` (`Lh.b`) | Match Status |
|---|---|---|---|---|
| Primary canvas background | `005` `(360,120)`, `(30,750)`, `(130,750)` | `#0D0D0D` | `#FF0D0D0D` | Exact match |
| Card unselected fill | `007` `(360,410)` | `#171817` | `#FF171817` | Exact match |
| Disabled CTA & progress track | `007` `(360,1420)`, `020` `(600,123)` | `#323332` | `#FF323332` | Exact match |
| Enabled CTA pill & progress fill | `005` `(360,1410)`, `008` `(360,1420)`, `020` `(200,123)` | `#FCFFFA` | `#FFFCFFFA` | Exact match |
| Speech bubble fill | `007` `(450,220)` | `#242423` | Not verbatim in `Lh.b` core (`#20211F` nearby) | Slight runtime tint / elevation |
| Selected option card fill | `008` `(360,505)` | `#161F12` | Translucent `#83D65C` over `#171817` `[INFERRED]` | Runtime blend |
| Selected option card stroke | `008` `(43,540)` | `#426A31` | Muted `#83D65C` alpha `[INFERRED]` | Runtime blend |
| Selected Seal Check badge | `008` `(608,541)` | `#40652F` (edge antialias; bright `#83D65C` core visually) | `#FF83D65C` | Antialiased edge sample |
| `short_onboarding` top / bottom gradient | `003` `(360,120)` / `(360,1450)` | `#121B12` / `#121812` | Custom radial/vertical gradient | Runtime-only sample |
| `short_onboarding` radar core | `003` `(360,795)` | `#80D456` | Close to `#FF83D65C` | H.264 video chroma |
| `exam_story` problem red vignette | `024` `(360,1420)` | `#28090A` (top `#090909`) | Custom Canvas ambient glow | Runtime-only sample |
| Rega 3D cheek/rim highlight | `005` `(330,770)` | `#D5EF38` | Embedded in WebP render | Asset pigment |
| Legacy owl orange (NOT seen live) | Static only | N/A | `#FFFF8000` | Static only |

*Note:* `003` CTA coordinates `(360,1340)` in `calibrate.py` sampled `#0D0D0D` / `#464746` only because the **text glyph strokes** (`"Get Started"`) sat directly on `(360,1340)` while the unclipped pill scan confirmed `#FCFFFA` fill across `[32..687] x [1281..1400]`.

---

## 2. Geometry & Component Spacing (`[DIRECT-PX]` -> `dp` at `1.8 px/dp`)

| Element | Screen(s) | Pixel Bounds (`720x1600`) | Measured `dp` | Notes / QA Finding |
|---|---|---|---|---|
| `short_onboarding` hero CTA (`"Get Started"`) | `003` | `x=[32..687], y=[1281..1400]` (PNG unclipped scan) | **`364.4w x 66.7h dp`**, side margin **`17.8 dp`** | Pill radius (`height/2` = `33.3 dp`) `[APPROX]` |
| `short_onboarding` ExoPlayer radar frame | `003` | `[24,464][696,1136]` | **`373.3w x 373.3h dp`**, side margin `13.3 dp` | Perfect 1:1 square |
| `exam_story` primary CTA (`"Continue"`) | `005`, `008` | `x=[42..677], y=[1382..1485]` (PNG unclipped scan) | **`353.3w x 57.8–58.3h dp`**, side margin **`23.3 dp`** | **Edge-to-edge inset bug:** extends `10–14px` (`5.6–7.8 dp`) past `action_bar_root` (`y=1475`) beneath the 3-button nav bar on API 31 |
| `exam_story` compact option row (`"How did you hear..."`, 9 items) | `007` | `[42,381][678,478]`, next starts `y=492` | **`353.3w x 53.9h dp`**, vertical gap **`7.8 dp`** | Tighter than 5-item rows to fit 9 options |
| `exam_story` standard option row (2–5 items) | `012`, `014`, `016`, `018`, `020`, `039` | `[42,395][678,534]`, next starts `y=548` | **`353.3w x 77.2h dp`**, vertical gap **`7.8 dp`** | Generous thumb target (`77dp`), single line text vertically centered |
| `exam_story` speech-bubble prompt (`regabubbleonright` / header) | `007`, `047` | Portrait `[42,186][181,325]` (139px on `047`), `[28,496][150,618]` (122px on perm) | **`77.2 dp`** (`047`), **`67.8 dp`** (perm) | Tail icon `chat_ellipse_right_fill` is `21x21px` (`11.7 dp`) |
| `Uc.j` central mascot slot | `050` | `[256,843][465,1052]` | **`116.1w x 116.1h dp`** | Centered horizontally (`(720-209)/2 = 255.5px`) |
| `regain_icon_button` paywall close `X` | `045` | `[18,88][102,172]` | **`46.7w x 46.7h dp`** | Below M3 `48dp` by `1.3dp` (still comfortable) |
| Paywall plan card (`Yearly` / `Monthly`) | `045` | `[28,942][353,1157]` / `[367,942][692,1157]` | **`180.6w x 119.4h dp`**, gutter **`7.8 dp`**, margin **`15.6 dp`** | `14px` horizontal gap (`7.8dp`) repeats consistently across screens |
| `selectable_outlined_button` schedule card | `047` | `[42,395][678,556]`, next `y=577` | **`353.3w x 89.4h dp`**, gap **`11.7 dp`** | Emoji + Title + Subtitle (`6 AM - 8 AM`) |
| `Seal Check` checkmark icon | `008`, `013`, `015`, `019`, `021`, `023`, `048` | `[587,520][629,562]` | **`23.3 x 23.3 dp`** | Inside right margin `49px` (`27.2dp` from screen edge) |
| Top horizontal margin (standard) | `005`–`051` | `x=42` (`exam_story`) or `x=28` (paywall / perm) | **`23.3 dp`** (`24dp` token) or **`15.6 dp`** (`16dp` token) | Consistent 8dp-grid multiples (`16dp` / `24dp`) |
| `Why these permissions?` button | `AUTH_DISMISS_001` | `[28,1303][692,1407]` | **`368.9w x 57.8h dp`** | Margin `15.6 dp` |
| `Continue with Google` CTA | `051` | `[42,1273][678,1377]` | **`353.3w x 57.8h dp`** | Bottom margin `98px` (`54.4dp` above nav bar edge) |
| `"Allow"` pill on Usage Permission | `AUTH_DISMISS_001` | `[537,694][650,788]` | **`62.8w x 52.2h dp`** | Right-aligned inside permission row |

---

## 3. Typography Calibration & Font Licensing

Static hierarchy recovered from `dk_a0.java` + `dk_d0.java` (`VERIFIED_STATIC`) correlated with rendered glyphs (`G2-IMG-003`, `005`, `007`, `045`):

- **Base theme fallback (`dk.a0` / `dk.d0`):** Material 3 **15 base + 15 emphasized = 30 slots** (`57/64 -0.2`, `45/52`, `36/44`, `32/40`, `28/36`, `24/32`, `22/28`, `16/24`, `14/20`, `12/16`, `11/16`), defaulting to `FontFamily.SansSerif`.
- **Actual brand fonts applied inline/via custom helpers:**
  - `Instrument Sans` (`210` DEX refs, **SIL Open Font License 1.1** — cleared for reuse if license notice bundled): body, option labels, speech bubbles, CTAs (`003`, `007`, `047`, `051`).
  - `Clash Display` (`15` DEX refs, **ITF Free Font License** — verify exact commercial/redistribution terms before reuse; do NOT bundle blindly): wide geometric bold display headlines, visibly matching **`80% OFF`** on `045`.
  - `optimistic_vf.ttf`: proprietary Meta font (`0` DEX refs) — **strictly excluded**.
- **Measured glyph-box heights (NOT exact `sp` font sizes; includes line padding/ascent/descent):**
  - Option label (`"YouTube"`, `"Morning"`): `35px` (`19.4 dp` line box -> ~`15–16 sp` `[APPROX]`).
  - Button CTA (`"Continue"`, `"Get Started"`): `35px` (`19.4 dp` line box -> ~`15–16 sp` medium/semibold `[APPROX]`).
  - `exam_story` 1-line headline (`"But what do you get in return?"`): `43px` (`23.9 dp` line box -> ~`20–22 sp` `[APPROX]`).
  - Paywall hero `"80% OFF"`: `95px` (`52.8 dp` line box -> ~`40–44 sp` bold `[APPROX]`).
  - *Limitation:* Exact rendered `sp` values and letter-spacing cannot be read from UIAutomator or PNG pixels alone without inspecting every inline `TextStyle` call site.

---

## 4. Motion & Density Consistency Summary

- **8dp grid discipline:** Nearly every element maps cleanly to `8dp` gap, `16dp`/`24dp` margin, `56–58dp` primary CTA height, and full-pill corners (`RoundedCornerShape(50)`).
- **Inset lesson for The Future You:** Always apply `navigationBarsPadding()` or `Scaffold` `innerPadding` to bottom CTAs so buttons never clip or sink into 3-button Android 12 system navigation bars (seen on `005`/`008`).
- **Dark-mode contrast note:** `007` disabled CTA `#323332` with muted gray label reads clearly as unavailable; active `#FCFFFA` pill with near-black text gives maximum contrast and clear affordance once selection is valid.
