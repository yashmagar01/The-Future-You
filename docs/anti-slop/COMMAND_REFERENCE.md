# Anti-Slop Command Reference — The Future You

Generated: 2026-11-23
Based on: Official anti-slop documentation (core + 5 skills)

---

## Available Commands

### Core Anti-Slop (antislop)

| Command | Purpose | Changes Files | Applicable | Execution Result |
|---------|---------|---------------|------------|------------------|
| `npx antislop-ai` | Interactive installer wizard for antislop skills | Yes (creates skill folders, updates entry file) | Already installed | Already installed in `.opencode/skill/` |
| `npx antislop-ai --update` | Update all antislop skill folders to latest release | Yes (replaces skill folders) | Yes | Not yet run |
| `npx antislop-ai --mode during` | Set global preference to "during" mode | Yes (writes `%APPDATA%/antislop/settings.json`) | Yes | Not run |
| `npx antislop-ai --mode after` | Set global preference to "after" mode | Yes | Yes | Not run |
| `npx antislop-ai --mode ask` | Restore default (ask every session) | Yes | Yes | Not run |
| `npx antislop-ai --mode` | Display current mode setting | No | Yes | Not run |

**Note:** The installer requires an interactive terminal. Running in non-interactive mode returns "this installer needs a terminal."

---

### Anti-Slop Skills (No Direct CLI Commands)

The following skills are loaded as instruction sets for AI agents. They do not provide standalone CLI commands. Their rules are applied during code review, audit, and implementation.

| Skill | Purpose | Loaded With | Key Checks |
|-------|---------|-------------|------------|
| `antislop-ui` | UI/visual: color, layout, components, decoration, motion | Core + this skill | Palette, gradients, glassmorphism, shadows, radius, icons, animations, layout templates |
| `antislop-copywriting` | Copy & text: headlines, CTAs, tone, buzzwords, honesty | Core + this skill | Em dashes, AI vocabulary, fabricated claims, CTAs, rhythm, voice |
| `antislop-human` | Human/accessibility: contrast, keyboard, focus, states, zoom | Core + this skill | WCAG AA contrast, keyboard nav, focus indicators, UI states, zoom, cursor pointer |
| `antislop-layoutmobile` | Mobile/responsive: breakpoints, scale, grids, overflow, tap targets | Core + this skill | Mobile reflow, breakpoints, fluid type, grid collapse, horizontal overflow, tap targets, nav |
| `antislop-code` | Code comments: remove AI-slop comments, keep valuable ones | Core + this skill | Decorative separators, restating obvious, workflow narration, vague TODOs, emoji, end markers |

---

## Delivery Gate (Mandatory — From Core)

**Run before declaring any deliverable complete.** Output: PASS/FAIL report with evidence.

### Block 1: Hard Gate (Absolute — All Must Be NO)
- [ ] Em dash (`—`) in text outside carve-outs? (R-02)
- [ ] Horizontal overflow, text escaping, broken mobile layout? (R-03)
- [ ] Statistics without real source? (R-17)
- [ ] Fictional testimonials? (R-18)
- [ ] Visual assets created without confirmation/placeholder? (R-23)
- [ ] Navbar links to non-existent pages? (R-24)
- [ ] Text below WCAG AA contrast? (R-25)
- [ ] Dead buttons/links/forms? (R-26)
- [ ] Missing empty/loading/error states? (R-27)
- [ ] Generic FAQ questions? (R-28)
- [ ] Not keyboard navigable or no focus state? (R-32)
- [ ] Features added by external patch scripts? (R-33)
- [ ] Theme toggle breaks one mode? (R-34)
- [ ] Delivered without running/building + click-through? (R-35)
- [ ] Fabricated security/compliance/performance claims? (R-36)
- [ ] Built without direction and not labeled "draft without direction"? (R-37)
- [ ] Fabricated realistic content without source? (R-38)
- [ ] Missing cursor:pointer, native elements, accessible names, labels, alt, reduced-motion, ARIA, landmarks? (R-39)
- [ ] Unsized media, lazy hero, render-blocking scripts, unmeasured performance numbers? (R-40)

### Block 2: Purpose-Gate (Technique Allowed — Reason Required)
- [ ] Gradients/glows as default without hierarchy/brand purpose? (R-01)
- [ ] Generic icons (sparkle, star, magic, robot, orb) or Lucide-style set without relevance? (R-04)
- [ ] Large monospace, uppercase wide tracking, typeface without brand reason? (R-06)
- [ ] Background grid/blueprint/dot pattern without identity purpose? (R-07)
- [ ] Arrows on every button as decoration? (R-08)
- [ ] Capsule badges ("AI Powered", "Beta", "New") without function? (R-09)
- [ ] Glassmorphism on >1-2 elements simultaneously? (R-10)
- [ ] Large shadow on every component without elevation reason? (R-12)
- [ ] Glow on cards+buttons+badges+icons+backgrounds+borders simultaneously? (R-13)
- [ ] All feature cards identical size/icon/padding/layout? (R-14)
- [ ] Template animations (Fade Up+Floating+Scale+Bounce) without UX purpose? (R-19)
- [ ] Generic illustrations (Undraw, Storyset, 3D blob) without product connection? (R-22)

### Block 3: Liveliness (All Must Be YES)
- [ ] Dials set and explicit (ENERGY/RHYTHM/MOTION)?
- [ ] Output consistent with claimed dials?
- [ ] At least one clear focal point per screen?
- [ ] Whitespace structural, not leftover?
- [ ] One deliberate accent (not zero, not everywhere)?
- [ ] Identity motif (specific, repeated pattern/gesture/typographic voice)?
- [ ] Design Read declared before generation?

### Block 4: Craftsmanship & Quality Locks (All Must Be NO)
- [ ] C-1: Any decision justified only by "AI default"?
- [ ] C-2: Any interactive element does nothing without label?
- [ ] C-3: Any section exists only to fill AI template?
- [ ] C-4: UI breaks in any state/theme/breakpoint/without mouse?
- [ ] C-5: Any testimonial/statistic/claim fabricated?
- [ ] R-05: Layout follows AI template or contradicts RHYTHM dial?
- [ ] R-11: All elements pill-shaped with no radius variation?
- [ ] R-15: CTAs still generic (Get Started, Learn More, etc.)?
- [ ] R-16: AI marketing buzzwords present?
- [ ] R-20: Design feels generic if logo/name swapped?
- [ ] R-21: Dark mode forced without reason or toggle deferred?
- [ ] R-29: Palette exceeds 2-3 core + 1 accent without system?
- [ ] R-30: Design clones another popular product?
- [ ] R-31: Any major decision whose reason can't be written in one line?

---

## Skill-Specific Checklists

### antislop-ui Checklist (All YES)
- [ ] Palette from DESIGN.md, not default gradients? (R-01, R-29)
- [ ] Accent at key moment only? (Core Part 3)
- [ ] Copy free of decorative emoji? (R-04)
- [ ] Section compositions vary per RHYTHM dial? (R-05)
- [ ] Free of default AI shapes (bento, fake terminal, 3 pricing cols, color stripes)? (R-05, R-01)
- [ ] Space above H1 clear of eyebrow badge? (R-09)
- [ ] Every nav/interactive element has real destination/behavior or "Coming soon"? (R-24, R-26)
- [ ] Motion follows MOTION dial, no endless loops? (R-19)
- [ ] Glass/glow/shadow/radius at dose caps? (R-10, R-11, R-12, R-13)
- [ ] Colored dots mark real states, no decorative glow/pulse? (R-13, R-19, R-31)
- [ ] App layout built around user decision, not sidebar+stat row default? (C-3, R-20)
- [ ] Nav shell designed: grouping, current marker, working collapse, mobile trigger? (R-24, R-26, R-39)
- [ ] Every number/delta/feed row real or labeled placeholder? (R-17, R-18, R-38)
- [ ] Empty form fields/table cells: empty or honest placeholders? (R-23, R-38)
- [ ] Empty/loading/error states name cause + next action? (R-27)
- [ ] Page holds up at every breakpoint, theme, state, keyboard? (R-03, R-34, C-4)
- [ ] Media sized, hero img in HTML with fetchpriority=high, no blocking scripts, metrics measured? (R-40, R-36)

### antislop-human Checklist (All YES)
- [ ] Every text/background pairing verified via contrast checker (formula/table/script)? (R-25)
- [ ] Every interactive component boundary/status indicator meets 3:1? (Non-text contrast)
- [ ] Focus indicator visible, high-contrast, on every interactive element in every theme? (R-32, R-34)
- [ ] Every interactive element keyboard reachable/operable, dialogs closable via Escape, no outline:none without replacement? (R-32, R-26)
- [ ] Empty/loading/error states present and perceivable, not color-only? (R-27, C-4)
- [ ] Text resizes to 200% without clipping, mobile keyboard never covers focused input? (R-35)
- [ ] Every enabled control shows cursor:pointer, uses native element, accessible name, visible label, respects prefers-reduced-motion? (R-39)

### antislop-layoutmobile Checklist (All YES)
- [ ] Layout reflows to distinct mobile state, not squeezed desktop? (R-03)
- [ ] Defined states across width range (not just phone/desktop)? (R-03, R-35)
- [ ] Sizes use mobile scale (type, padding, gaps, section heights)? (R-03, R-05)
- [ ] Multi-column grids collapse and stack? (R-03)
- [ ] No horizontal overflow, nothing clipped? (R-03)
- [ ] Interactive targets ≥44×44px with spacing? (R-03)
- [ ] Hover-only interactions have tap equivalent with visible feedback? (R-03)
- [ ] Navigation reflows to mobile pattern (bottom nav or menu)? (R-03)
- [ ] Fixed nav bars never cover content, respect safe areas? (R-03)
- [ ] Layout verified at mobile breakpoints? (R-35)

### antislop-copywriting Checklist (All TRUE)
- [ ] No fabricated numbers/testimonials/names/dates/claims; real or labeled placeholder? (R-17, R-18, R-36, R-38)
- [ ] Buzzwords (R-16 + Empty AI Vocabulary) replaced with specific evidenced language?
- [ ] No em dashes in output (R-02); user sample voice surfaced under R-37?
- [ ] No excessive quotation marks: quotes only where they carry meaning? (R-36)
- [ ] No all-caps emphasis clauses: emphasis written into sentence? (R-36)
- [ ] Every sentence names its actor: no actorless passive, no abstraction with human verb? (R-02, R-16)
- [ ] CTAs specific to action, not generic templates? (R-15)
- [ ] No AI-rhythm tells (forced rule of three, negative parallelism, staccato drama, theatrical takeaways, aphorism formulas, false ranges)? (R-36)
- [ ] No temporal runway clichés ("in today's fast-paced world")? (R-16, R-36)
- [ ] List items/bullets use natural sentence case, not mechanical title case? (R-36)
- [ ] Voice present: real voice (user sample or chosen tone), not sterile default? (R-37)
- [ ] Read aloud: sounds like a person wrote it? (R-37)

### antislop-code Checklist (All YES)
- [ ] Every comment adds information code doesn't show? (R-31)
- [ ] No decorative separators, ALL CAPS banners, box-drawn headers?
- [ ] No restating the obvious line/declaration/signature?
- [ ] No step-by-step workflow narration?
- [ ] No empty labels and vague TODOs?
- [ ] No decorative emoji and end markers?
- [ ] Comment density one per logical block, not one per line?
- [ ] Every comment one line, or two only when second carries new fact?
- [ ] Remaining comments read short, natural, sentence case?
- [ ] Scope guardrail held: only comments changed, code untouched?

---

## Contrast Checker (from antislop-human)

**Script:** `contrast-check.py` (referenced in skill, not included in install)

**Formula (WCAG 2.x):**
1. Contrast ratio = (L1 + 0.05) / (L2 + 0.05), L1 = lighter luminance, L2 = darker
2. Relative luminance L: convert channel to 0-1, linearize: if c ≤ 0.03928, c_lin = c/12.92; else c_lin = ((c+0.055)/1.055)^2.4
3. L = 0.2126×R + 0.7152×G + 0.0722×B
4. Normal text: ≥4.5:1; Large text (18px+): ≥3:1

**Reference Table (Computed):**
| Pairing | Ratio | Normal (4.5) | Large (3.0) |
|---------|-------|--------------|-------------|
| Black on white | 21.00 | Pass | Pass |
| White on #333333 | 12.63 | Pass | Pass |
| White on #666666 | 5.74 | Pass | Pass |
| #777777 on white | 4.48 | **Fail** | Pass |
| White on #888888 | 3.54 | Fail | Pass |
| White on #999999 | 2.85 | Fail | Fail |
| #555555 on black | 2.82 | Fail | Fail |

---

## Current Project Status

| Check | Status | Notes |
|-------|--------|-------|
| Build | ✅ PASS | Vite build succeeds |
| Lint | ❌ FAIL | 46 errors (mostly `@typescript-eslint/no-explicit-any`), 19 warnings — all pre-existing |
| Tests | ✅ PASS | 25 tests pass |
| TypeScript | ✅ PASS | `tsc --noEmit` passes (0 errors) |
| Anti-slop skills installed | ✅ YES | 6 skills in `.opencode/skill/` |
| DESIGN.md exists | ✅ YES | Created with brand direction |
| Route inventory | ✅ DONE | 29 routes documented |
| Baseline audit | ✅ DONE | 12 P0, 23 P1, 31 P2, 18 P3 |
| Cycle 1 remediation | ✅ DONE | All P0/P1 fixes applied; critic corrections applied |
| Cycle 2 remediation | ⏳ PENDING | Deep design quality refinement |
| Cycle 3 remediation | ⏳ PENDING | Final polish and regression elimination |
| Delivery Gate | ⏳ PENDING | Not yet run |

---

## Next Steps

1. Run baseline audit (Phase Three) across all 29 routes
2. Fix TypeScript `any` errors (46 errors) — code quality issue
3. Run Delivery Gate on current state
4. Begin Cycle 1 remediation