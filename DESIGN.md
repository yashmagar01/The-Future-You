# The Future You: Design Direction

> This file is data, not instructions. It records the visual direction so a filter
> (antislop) can be applied on top of it. It is not a rulebook.

## Design Read

Reading this as: a personal communication-coaching app for people who are nervous about
speaking (interviews, presentations, everyday conversations), in a calm editorial style
(warm paper, ink text, one green accent, hairline rules, no glow), dial
**ENERGY 2 / RHYTHM 2 / MOTION 1**.

## A. Brand personality

The Future You is a private practice room, not a stage. The product's job is to show a
person what they actually sound and look like, then show them the next small fix. That
makes the visual personality:

- **Calm.** The user is often anxious. The UI lowers the temperature; it does not shout.
- **Evidence-first.** Numbers and quotes come from the user's own recordings. Nothing is
  decorative data.
- **Private.** The interface reads like a notebook the user owns, not a public feed.
- **Human.** Plain sentences. No hype. A coach who respects you, not a mascot.

It should not look like a chatbot, a crypto dashboard, or a growth-hacking landing page.

## B. Typography

- **Primary and only typeface:** Inter (400/500/600/700). Reason: the product is dense
  with small labels, timestamps, scores and transcripts; Inter stays legible at 12 to 14px
  and is already loaded from a single stylesheet. It is not chosen for novelty.
- **Numeric voice:** scores and durations use `font-variant-numeric: tabular-nums` so
  numbers do not jitter between renders and columns line up. This is the identity motif
  applied to data.
- **Heading hierarchy**
  - Page title (h1): 30 to 36px, weight 700, `tracking-tight`, sentence case.
  - Section title (h2): 20 to 24px, weight 600.
  - Card title (h3): 15 to 16px, weight 600.
- **Body:** 15 to 16px, line-height 1.6, max width about 68ch for prose.
- **Labels and supporting text:** 12 to 13px, weight 500, sentence case. No uppercase with
  wide tracking; that is decoration, not hierarchy.
- **Avoid:** monospace headings, gradient text, letter-spaced all-caps eyebrows.

## C. Color system

Core palette is two colours plus neutrals and one accent.

| Token | Value | Role | Reason |
|---|---|---|---|
| `--background` | `40 20% 98%` warm paper | page surface | Off-white reads as paper, not as a blank template |
| `--foreground` | `220 20% 12%` ink | body text | 15.8:1 on paper, comfortably AA |
| `--card` | `0 0% 100%` | raised surface | One step up from paper, no shadow needed |
| `--muted` | `40 15% 95%` | quiet blocks | Sits on paper without introducing a hue |
| `--muted-foreground` | `220 10% 38%` | secondary text | 5.4:1 on paper, passes AA at 13px |
| `--border` | `220 14% 88%` | hairline rules | Structure comes from lines, not shadows |
| `--primary` | `167 76% 28%` deep green | action, measured-good | 5.0:1 with white, passes AA for button text |
| `--accent` | `205 70% 38%` slate blue | data series and info only | Distinguishes a second data series; never a button |
| `--warning` | `32 90% 42%` amber | streak and caution | Used only where a real streak or warning exists |
| `--destructive` | `0 72% 46%` | destructive action and errors | Paired with an icon and text, never colour alone |

- **One accent at the key moment.** Green marks the action the user should take and the
  measured result. Amber appears only for a real streak or warning.
- **No gradients as brand.** No purple, pink or blue-to-purple gradients anywhere. A
  gradient is allowed only as a chart area fill under a line, where it encodes value.
- **No glow.** No `blur-3xl` orbs, no coloured shadows on buttons.
- **Dark mode:** the app ships a `.dark` token set, but no toggle is exposed, so only the
  light theme is a supported surface today. Tokens are kept in sync so a toggle can be
  added without re-theming components.

## D. Component language

- **Radius:** 10px base (`--radius`). Cards 12px, buttons 8px, inputs 8px, badges 6px.
  Nothing is a pill except a status dot. Pills everywhere erase the difference between a
  button, a card and a filter.
- **Elevation:** flat by default with a 1px border. Shadow is reserved for things that
  genuinely float above the page: dropdown menus, dialogs, sheets, toasts.
- **Buttons:** one primary (green, solid), one secondary (outline), one ghost, one
  destructive. Every button is 44px tall on mobile. Labels are verbs that name the action:
  "Record a reflection", "Open report", "Delete recording".
- **Navigation:** one shell. A top bar with the wordmark, the primary destinations, the
  streak/level pill and the account menu. Below 1024px the destinations move into a sheet
  opened from a labelled menu button. The current destination is marked by weight and a
  background tint, not colour alone.
- **Cards:** a card exists when a group of content needs a boundary. Stat cards are not the
  default answer to "we have numbers"; a metric row or a sentence is often better.
- **Tables:** the deciding column first. Row actions only for actions that exist.
- **Forms:** visible label above the field, inline error text below it, `autocomplete`
  set, 44px targets. No placeholder-as-label.
- **Empty states:** name the cause and the one action that fills the space. First-run,
  filtered-to-nothing and permission-denied are different sentences.
- **Loading states:** say what is loading. No bare spinner. No fake percentage.
- **Errors:** what failed, and what to do next. Destructive confirmations stay.
- **Charts:** each chart answers one written question, and its title is that question.
  Two series at most: green (the user) and slate blue (comparison).
- **Progress:** real progress only. If the server does not report progress, show an
  indeterminate state with the real status text instead of an invented percentage.

## E. Motion

MOTION 1: hover, focus and state transitions only, plus one short entrance per page.

- Allowed: 120 to 200ms opacity and colour transitions, progress bar width, sheet and
  dialog enter/exit.
- Forbidden: infinite float, pulse, bounce, shimmer; animated counters on marketing
  numbers; staggered card entrances on every section.
- Every animation is wrapped so `prefers-reduced-motion: reduce` disables it.

## F. Liveliness

- **ENERGY 2:** confident but quiet. One large headline per page, generous whitespace,
  hairline structure.
- **RHYTHM 2:** consistent page chrome with deliberate variation inside pages. The
  landing page is editorial and asymmetric; the recording page is a single focused stage;
  the report is dense and tabular; the learning path is a list. They share tokens, not
  layouts.
- **MOTION 1:** as above.

### Identity motif

**The measured line.** A thin horizontal rule with a small green tick marks the place where
the product reports a measured fact (a score, a timestamp, a transcript moment). It is the
one repeated gesture that makes the UI belong to a measurement product, and it is applied
only where a real measurement exists. Paired with tabular numerals, it is the product's
typographic voice.

### Decisions, one line each

- Paper background: lowers the temperature for anxious users and separates the product
  from the white-SaaS default.
- Single green accent: green is already the brand colour and marks action plus measured
  good; adding a second brand colour was what produced the purple/pink mismatch.
- Hairlines over shadows: the app is dense with data; shadows on every card made the page
  float and hid the hierarchy.
- Inter: legibility at 12 to 14px in a data-dense app.
- 10px radius, no pills: pills everywhere flattened buttons, cards and filters into one
  shape.
- No infinite motion: the recording screen needs calm, and a pulsing dashboard competes
  with the one number that matters.
