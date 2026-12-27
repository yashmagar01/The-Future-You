"""Build v3: cinematic Regain-paced onboarding prototype + Figma-ready SVG frames (white & green only)."""
from __future__ import annotations
import html
from pathlib import Path

OUT = Path(__file__).parent
FRAMES = OUT / "frames"
FRAMES.mkdir(exist_ok=True)


def esc(s: str) -> str:
    return html.escape(s, quote=True)


MASCOT_SVG = """<svg class="mascot" viewBox="0 0 200 200" xmlns="http://www.w3.org/2000/svg" aria-hidden="true">
  <circle cx="100" cy="108" r="92" fill="#0F7A62" opacity="0.07"/>
  <circle cx="100" cy="108" r="82" fill="#6CE0C5" opacity="0.14"/>
  <circle cx="100" cy="108" r="88" fill="none" stroke="#0F7A62" stroke-opacity="0.24" stroke-width="2"/>
  <rect x="19" y="92" width="15" height="32" rx="7.5" fill="#0A5C4A"/>
  <rect x="166" y="92" width="15" height="32" rx="7.5" fill="#0A5C4A"/>
  <line x1="100" y1="50" x2="100" y2="34" stroke="#0A5C4A" stroke-width="6.4" stroke-linecap="round"/>
  <circle class="crest" cx="100" cy="28" r="9.6" fill="#149479"/>
  <circle cx="97.6" cy="25.6" r="3.4" fill="#FFFFFF" opacity="0.72"/>
  <path d="M42 138 Q22 150 28 164" fill="none" stroke="#0A5C4A" stroke-width="10" stroke-linecap="round"/>
  <circle cx="27" cy="166" r="9" fill="#149479"/>
  <path d="M158 138 Q178 150 172 164" fill="none" stroke="#0A5C4A" stroke-width="10" stroke-linecap="round"/>
  <circle cx="173" cy="166" r="9" fill="#149479"/>
  <rect x="30" y="44" width="140" height="124" rx="60" ry="56" fill="#149479"/>
  <rect x="30" y="104" width="140" height="64" rx="44" fill="#0A5C4A" opacity="0.48"/>
  <rect x="52" y="49" width="96" height="16" rx="40" ry="24" fill="#6CE0C5" opacity="0.34"/>
  <rect x="44" y="68" width="112" height="72" rx="44" ry="36" fill="#F7FCFA"/>
  <ellipse cx="63.5" cy="116" rx="9.5" ry="4.8" fill="#F28B9C" opacity="0.42"/>
  <ellipse cx="136.5" cy="116" rx="9.5" ry="4.8" fill="#F28B9C" opacity="0.42"/>
  <g class="eyes-open">
    <rect x="67.5" y="85" width="21" height="26" rx="10.5" fill="#15201E"/>
    <rect x="111.5" y="85" width="21" height="26" rx="10.5" fill="#15201E"/>
    <circle cx="74.4" cy="93.6" r="3.7" fill="#FFFFFF" opacity="0.95"/>
    <circle cx="118.4" cy="93.6" r="3.7" fill="#FFFFFF" opacity="0.95"/>
    <path d="M84 118 Q100 131 116 118" fill="none" stroke="#15201E" stroke-width="4.6" stroke-linecap="round"/>
  </g>
  <g class="eyes-thoughtful" style="display:none">
    <path d="M66 79 Q78 76 89 78" fill="none" stroke="#15201E" stroke-opacity="0.72" stroke-width="4.2" stroke-linecap="round"/>
    <path d="M111 78 Q122 76 134 79" fill="none" stroke="#15201E" stroke-opacity="0.72" stroke-width="4.2" stroke-linecap="round"/>
    <rect x="68" y="87" width="20" height="24" rx="10" fill="#15201E"/>
    <rect x="112" y="87" width="20" height="24" rx="10" fill="#15201E"/>
    <circle cx="74.6" cy="95" r="3.5" fill="#FFFFFF" opacity="0.95"/>
    <circle cx="118.6" cy="95" r="3.5" fill="#FFFFFF" opacity="0.95"/>
    <path d="M90 122 Q100 119 110 122" fill="none" stroke="#15201E" stroke-width="4" stroke-linecap="round"/>
  </g>
  <g class="eyes-empathic" style="display:none">
    <path d="M66 82 Q77 73 88 77" fill="none" stroke="#15201E" stroke-opacity="0.65" stroke-width="4" stroke-linecap="round"/>
    <path d="M112 77 Q123 73 134 82" fill="none" stroke="#15201E" stroke-opacity="0.65" stroke-width="4" stroke-linecap="round"/>
    <rect x="68" y="88" width="20" height="24" rx="10" fill="#15201E"/>
    <rect x="112" y="88" width="20" height="24" rx="10" fill="#15201E"/>
    <circle cx="74.6" cy="96" r="3.5" fill="#FFFFFF" opacity="0.95"/>
    <circle cx="118.6" cy="96" r="3.5" fill="#FFFFFF" opacity="0.95"/>
    <path d="M89 126 Q100 118 111 126" fill="none" stroke="#15201E" stroke-width="4" stroke-linecap="round"/>
  </g>
  <g class="eyes-celebrate" style="display:none">
    <path d="M68 100 Q78 86 88 100" fill="none" stroke="#15201E" stroke-width="5.2" stroke-linecap="round"/>
    <path d="M112 100 Q122 86 132 100" fill="none" stroke="#15201E" stroke-width="5.2" stroke-linecap="round"/>
    <path d="M85 116 Q100 134 115 116" fill="none" stroke="#15201E" stroke-width="4.8" stroke-linecap="round"/>
  </g>
</svg>"""

# Figma SVG frames generated from the same visual language
FRAME_DEFS = [
    ("01-splash.svg", "01 · Splash / Intro (App name)", "splash"),
    ("02-login.svg", "02 · Welcome Back / Login", "login"),
    ("03-create-account.svg", "03 · Create Account / Sign up", "signup"),
    ("04-forgot-password.svg", "04 · Forgot Password", "forgot"),
    ("05-reset-password.svg", "05 · Reset Password", "reset"),
    ("06-verify-email.svg", "06 · Email Verification", "verify"),
    ("07-role-goal.svg", "07 · Role + Goal (merged)", "role"),
    ("08-story1-reality-check.svg", "08 · Story 1 · Reality Check", "story1"),
    ("09-story2-cost-of-silence.svg", "09 · Story 2 · Cost of Silence", "story2"),
    ("10-story3-not-your-fault.svg", "10 · Story 3 · It's Not Your Fault", "story3"),
    ("11-story4-imagine.svg", "11 · Story 4 · Imagine", "story4"),
    ("12-story5-meet-future-you.svg", "12 · Story 5 · Meet Future You", "story5"),
    ("13-topics.svg", "13 · Topics", "topics"),
    ("14-make-it-yours.svg", "14 · Make it yours (style, comfort, languages, habit)", "voice"),
    ("15-your-plan.svg", "15 · Your Plan + Google", "plan"),
    ("16-dashboard.svg", "16 · Dashboard hand-off", "dash"),
]


def svg_shell(inner: str, theme: str = "calm", glow_y: int = 250) -> str:
    themes = {
        "calm": ("#F7FBF9", "#EEF4F1", "#E4EFE9", 0.28),
        "serious": ("#EDF2EF", "#E1EBE5", "#D7E4DD", 0.18),
        "hope": ("#F7FCFA", "#E9F6F1", "#DCF0E8", 0.36),
        "radiant": ("#F9FDFB", "#E6F5EE", "#D5EFE4", 0.42),
    }
    top, mid, bottom, ga = themes[theme]
    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="390" height="844" viewBox="0 0 390 844">
<defs>
 <linearGradient id="bg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{top}"/><stop offset="0.55" stop-color="{mid}"/><stop offset="1" stop-color="{bottom}"/></linearGradient>
 <radialGradient id="halo"><stop offset="0" stop-color="#6CE0C5" stop-opacity="{ga}"/><stop offset="0.55" stop-color="#0F7A62" stop-opacity="0.10"/><stop offset="1" stop-color="#0F7A62" stop-opacity="0"/></radialGradient>
 <linearGradient id="btn" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#0F7A62"/><stop offset="1" stop-color="#0A5C4A"/></linearGradient>
</defs>
<rect width="390" height="844" fill="url(#bg)"/>
<circle cx="195" cy="{glow_y}" r="245" fill="url(#halo)"/>
<circle cx="36" cy="140" r="8" fill="#6CE0C5" opacity="0.28"/>
<circle cx="352" cy="330" r="12" fill="#6CE0C5" opacity="0.22"/>
<circle cx="60" cy="640" r="6" fill="#0F7A62" opacity="0.14"/>
{inner}
</svg>"""


def svg_text(x, y, s, size=16, weight=600, fill="#15201D", anchor="start", font="Inter, 'Segoe UI', Arial, sans-serif"):
    return f'<text x="{x}" y="{y}" font-family="{font}" font-size="{size}" font-weight="{weight}" fill="{fill}" text-anchor="{anchor}">{esc(s)}</text>'


def svg_rich(x, y, parts, size=30, weight=800, anchor="middle"):
    runs = "".join(f'<tspan fill="{c}" font-weight="{w}">{esc(s)}</tspan>' for s, c, w in parts)
    return f'<text x="{x}" y="{y}" font-family="Inter, Segoe UI, Arial, sans-serif" font-size="{size}" font-weight="{weight}" text-anchor="{anchor}">{runs}</text>'


def svg_rect(x, y, w, h, r, fill, stroke="none", sw=1, extra=""):
    return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="{fill}" stroke="{stroke}" stroke-width="{sw}" {extra}/>'


def svg_line(x1, y1, x2, y2, col="#15201D", sw=2):
    return f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="{col}" stroke-width="{sw}" stroke-linecap="round"/>'


def svg_wrap(s, n):
    out, cur = [], ""
    for w in s.split():
        if len(cur) + len(w) + (1 if cur else 0) <= n:
            cur = (cur + " " + w).strip()
        else:
            if cur:
                out.append(cur)
            cur = w
    if cur:
        out.append(cur)
    return out


def svg_lines(x, y, s, size=15, weight=400, fill="#4C5B56", anchor="start", n=44, lh=23):
    return "".join(svg_text(x, y + i * lh, ln, size, weight, fill, anchor) for i, ln in enumerate(svg_wrap(s, n)))


def svg_mascot(cx, cy, size, mood="WELCOMING"):
    eyes = {
        "WELCOMING": '<rect x="67.5" y="85" width="21" height="26" rx="10.5" fill="#15201E"/><rect x="111.5" y="85" width="21" height="26" rx="10.5" fill="#15201E"/><circle cx="74.4" cy="93.6" r="3.7" fill="#FFFFFF" opacity="0.95"/><circle cx="118.4" cy="93.6" r="3.7" fill="#FFFFFF" opacity="0.95"/><path d="M84 118 Q100 131 116 118" fill="none" stroke="#15201E" stroke-width="4.6" stroke-linecap="round"/>',
        "THOUGHTFUL": '<path d="M66 79 Q78 76 89 78" fill="none" stroke="#15201E" stroke-opacity="0.72" stroke-width="4.2" stroke-linecap="round"/><path d="M111 78 Q122 76 134 79" fill="none" stroke="#15201E" stroke-opacity="0.72" stroke-width="4.2" stroke-linecap="round"/><rect x="68" y="87" width="20" height="24" rx="10" fill="#15201E"/><rect x="112" y="87" width="20" height="24" rx="10" fill="#15201E"/><circle cx="74.6" cy="95" r="3.5" fill="#FFFFFF" opacity="0.95"/><circle cx="118.6" cy="95" r="3.5" fill="#FFFFFF" opacity="0.95"/><path d="M90 122 Q100 119 110 122" fill="none" stroke="#15201E" stroke-width="4" stroke-linecap="round"/>',
        "EMPATHETIC": '<path d="M66 82 Q77 73 88 77" fill="none" stroke="#15201E" stroke-opacity="0.65" stroke-width="4" stroke-linecap="round"/><path d="M112 77 Q123 73 134 82" fill="none" stroke="#15201E" stroke-opacity="0.65" stroke-width="4" stroke-linecap="round"/><rect x="68" y="88" width="20" height="24" rx="10" fill="#15201E"/><rect x="112" y="88" width="20" height="24" rx="10" fill="#15201E"/><circle cx="74.6" cy="96" r="3.5" fill="#FFFFFF" opacity="0.95"/><circle cx="118.6" cy="96" r="3.5" fill="#FFFFFF" opacity="0.95"/><path d="M89 126 Q100 118 111 126" fill="none" stroke="#15201E" stroke-width="4" stroke-linecap="round"/>',
        "CELEBRATING": '<path d="M68 100 Q78 86 88 100" fill="none" stroke="#15201E" stroke-width="5.2" stroke-linecap="round"/><path d="M112 100 Q122 86 132 100" fill="none" stroke="#15201E" stroke-width="5.2" stroke-linecap="round"/><path d="M85 116 Q100 134 115 116" fill="none" stroke="#15201E" stroke-width="4.8" stroke-linecap="round"/>',
    }[mood]
    crest = "#B8670A" if mood == "CELEBRATING" else ("#4C5B56" if mood == "THOUGHTFUL" else "#149479")
    s = size / 200.0
    return f"""<g transform="translate({cx-size/2:.1f},{cy-size/2:.1f}) scale({s:.4f})">
<circle cx="100" cy="108" r="92" fill="#0F7A62" opacity="0.07"/><circle cx="100" cy="108" r="82" fill="#6CE0C5" opacity="0.14"/>
<circle cx="100" cy="108" r="88" fill="none" stroke="#0F7A62" stroke-opacity="0.24" stroke-width="2"/>
<rect x="19" y="92" width="15" height="32" rx="7.5" fill="#0A5C4A"/><rect x="166" y="92" width="15" height="32" rx="7.5" fill="#0A5C4A"/>
<line x1="100" y1="50" x2="100" y2="34" stroke="#0A5C4A" stroke-width="6.4" stroke-linecap="round"/>
<circle cx="100" cy="28" r="9.6" fill="{crest}"/><circle cx="97.6" cy="25.6" r="3.4" fill="#FFFFFF" opacity="0.72"/>
<path d="M42 138 Q22 150 28 164" fill="none" stroke="#0A5C4A" stroke-width="10" stroke-linecap="round"/><circle cx="27" cy="166" r="9" fill="#149479"/>
<path d="M158 138 Q178 150 172 164" fill="none" stroke="#0A5C4A" stroke-width="10" stroke-linecap="round"/><circle cx="173" cy="166" r="9" fill="#149479"/>
<rect x="30" y="44" width="140" height="124" rx="60" ry="56" fill="#149479"/><rect x="30" y="104" width="140" height="64" rx="44" fill="#0A5C4A" opacity="0.48"/>
<rect x="52" y="49" width="96" height="16" rx="40" ry="24" fill="#6CE0C5" opacity="0.34"/>
<rect x="44" y="68" width="112" height="72" rx="44" ry="36" fill="#F7FCFA"/>
<ellipse cx="63.5" cy="116" rx="9.5" ry="4.8" fill="#F28B9C" opacity="0.42"/><ellipse cx="136.5" cy="116" rx="9.5" ry="4.8" fill="#F28B9C" opacity="0.42"/>
{eyes}
</g>"""


def svg_voice_pill(y, label):
    return (svg_rect(99, y, 192, 36, 18, "#DFF2EC", "#0F7A62", 1.1) +
            "".join(svg_rect(115 + i * 5.5, y + 18 - h / 2, 3, h, 1.5, "#0F7A62") for i, h in enumerate([7, 14, 10, 13])) +
            svg_text(141, y + 23, label + " · auto-narrating", 11, 700, "#0F7A62"))


def svg_btn(y, label, secondary=False):
    if secondary:
        return svg_rect(34, y, 322, 58, 29, "#FFFFFF", "#C6D8D0", 1.4) + svg_text(195, y + 36, label, 15.5, 800, "#15201D", "middle")
    return svg_rect(34, y, 322, 58, 29, "url(#btn)") + svg_text(195, y + 36, label, 16, 800, "#FFFFFF", "middle")


def svg_progress(step, total, story=None, skip=True):
    o = svg_rect(34, 76, 322, 6, 3, "#CADCD3") + svg_rect(34, 76, 322 * step / total, 6, 3, "#0F7A62")
    o += svg_text(356, 104, (f"Story {story} / 5" if story else f"Step {step} / {total}"), 11.5, 700, "#4C5B56", "end")
    if skip:
        o += svg_text(356, 130, "Skip story", 11.5, 700, "#0F7A62", "end")
    return o


def svg_field(y, label, val="", placeholder=""):
    return (svg_text(38, y, label, 12.5, 700, "#4C5B56") +
            svg_rect(34, y + 10, 322, 52, 16, "#FDFEFE", "#C6D8D0", 1.2) +
            svg_text(52, y + 42, val or placeholder, 14, 500, "#15201D" if val else "#8FA29B"))


def make_frames():
    frames = {}

    # 01 Splash
    o = svg_text(195, 140, "Future You", 22, 800, "#15201D", "middle")
    o += svg_mascot(195, 320, 200, "WELCOMING")
    o += svg_text(195, 468, "Your ideas deserve a voice", 29, 800, "#15201D", "middle")
    o += svg_rich(195, 504, [("that people ", "#15201D", 800), ("actually remember.", "#0F7A62", 800)], 29)
    o += svg_text(195, 540, "A private space to practice speaking with Echo.", 13, 500, "#4C5B56", "middle")
    o += svg_btn(590, "Get started")
    o += svg_text(195, 678, "Auto-continues in 11s  ·  tap anywhere to skip", 11, 500, "#4C5B56", "middle")
    frames["splash"] = svg_shell(o, "radiant", 300)

    # 02 Login
    o = svg_text(38, 82, "the future you", 18, 800, "#15201D")
    o += svg_mascot(320, 90, 88, "WELCOMING")
    o += svg_text(38, 150, "Welcome Back", 34, 800, "#15201D")
    o += svg_lines(38, 180, "Continue your journey towards becoming the best version of yourself.", 14, 500, "#4C5B56", n=46, lh=21)
    o += svg_field(236, "Email address", placeholder="you@example.com")
    o += svg_field(318, "Password", val="••••••••••")
    o += svg_text(350, 308, "Hide", 11, 700, "#0F7A62", "end")
    o += svg_text(350, 398, "Forgot password?", 12, 700, "#0F7A62", "end")
    o += svg_btn(418, "Log in")
    o += svg_line(70, 512, 162, 512, "#C6D8D0", 1) + svg_text(195, 517, "or", 12, 600, "#4C5B56", "middle") + svg_line(228, 512, 320, 512, "#C6D8D0", 1)
    o += svg_btn(538, "Continue with Google", True)
    o += svg_rich(195, 646, [("New to The Future You? ", "#4C5B56", 500), ("Create account", "#0F7A62", 800)], 13)
    o += svg_text(195, 780, "Private by design · your practice stays yours", 11, 500, "#4C5B56", "middle")
    frames["login"] = svg_shell(o, "calm", 140)

    # 03 Create account
    o = svg_text(36, 66, "←   Back", 13, 700, "#0F7A62")
    o += svg_text(36, 128, "Begin your journey", 32, 800, "#15201D")
    o += svg_lines(36, 158, "Create your account to keep your progress safe.", 14, 500, "#4C5B56")
    o += svg_field(208, "Full name", placeholder="Your name")
    o += svg_field(290, "Email address", placeholder="you@example.com")
    o += svg_field(372, "Password", placeholder="At least 8 characters")
    o += svg_rect(34, 452, 20, 20, 6, "#0F7A62")
    o += svg_text(64, 467, "I agree to the Terms & Privacy Policy", 12, 600, "#4C5B56")
    o += svg_btn(500, "Create Account")
    o += svg_rich(195, 598, [("Already have an account? ", "#4C5B56", 500), ("Log in", "#0F7A62", 800)], 13)
    frames["signup"] = svg_shell(o, "calm", 160)

    # 04 Forgot / Reset
    o = svg_text(36, 66, "←   Back to login", 13, 700, "#0F7A62")
    o += svg_mascot(320, 96, 82, "EMPATHETIC")
    o += svg_text(36, 168, "Don't worry.", 33, 800, "#15201D")
    o += svg_lines(36, 202, "Enter your email and we'll help you reset your password.", 14, 500, "#4C5B56", n=44, lh=22)
    o += svg_field(260, "Email address", placeholder="you@example.com")
    o += svg_btn(354, "Send reset link")
    o += svg_rect(34, 454, 322, 152, 22, "#FDFEFE", "#C6D8D0", 1.2)
    o += svg_text(52, 486, "Next: Reset Password", 13, 800, "#0F7A62")
    o += svg_lines(52, 512, "After sending the link, set a new password and confirm it, then return to Log in.", 12.5, 500, "#4C5B56", n=42, lh=20)
    frames["forgot"] = svg_shell(o, "calm", 150)

    # 05 Story 1 Reality Check
    o = svg_progress(1, 10, story=1)
    o += svg_voice_pill(158, "Calm, honest voice")
    o += svg_mascot(195, 325, 222, "THOUGHTFUL")
    o += svg_rich(195, 484, [("Can I ask you something ", "#15201D", 800)], 24)
    o += svg_rich(195, 514, [("honest?", "#0F7A62", 800)], 24)
    o += svg_rect(34, 542, 322, 148, 24, "#FDFEFE", "#D6EFE7", 1.3, 'opacity="0.94"')
    o += svg_rich(52, 578, [("As a ", "#15201D", 700), ("student", "#0F7A62", 800), (" trying to ", "#15201D", 700)], 15, anchor="start")
    o += svg_rich(52, 604, [("build unshakable confidence", "#0F7A62", 800), (",", "#15201D", 700)], 15, anchor="start")
    o += svg_lines(52, 632, "Have you ever wondered how far ahead you'd be? Knowing the answer isn't enough when hesitation takes the mic.", 12.5, 500, "#4C5B56", n=43, lh=19)
    o += svg_btn(726, "Let's be honest")
    frames["story1"] = svg_shell(o, "serious", 310)

    # 06 Story 2 Cost of Silence
    o = svg_progress(2, 10, story=2)
    o += svg_voice_pill(158, "Empathetic voice")
    o += svg_rich(195, 248, [("How many ", "#15201D", 800)], 25)
    o += svg_rich(195, 280, [("opportunities slipped past?", "#0F7A62", 800)], 25)
    o += svg_text(195, 310, "Tap the ones that feel familiar — this stays private to you.", 12, 500, "#4C5B56", "middle")
    moments = [("Stayed silent", "Wanted to speak up, but held back", True),
               ("Feared judgment", "Doubt whispered you weren't ready", False),
               ("Doubted yourself", "Felt not ready enough to step up", True),
               ("Postponed starting", "Said \"next week\" more than once", False)]
    for i, (t, sub, sel) in enumerate(moments):
        y = 332 + i * 90
        o += svg_rect(34, y, 322, 78, 22, "#DFF2EC" if sel else "#FDFEFE", "#0F7A62" if sel else "#C6D8D0", 1.5 if sel else 1)
        o += svg_text(58, y + 35, t, 14.5, 800, "#0F7A62" if sel else "#15201D")
        o += svg_text(58, y + 58, sub, 11.5, 500, "#4C5B56")
        o += f'<circle cx="328" cy="{y+39}" r="10" fill="{"#0F7A62" if sel else "none"}" stroke="{"#0F7A62" if sel else "#C6D8D0"}" stroke-width="1.5"/>'
        if sel:
            o += f'<path d="M324 {y+39} l3 3 l5 -6" fill="none" stroke="#FFFFFF" stroke-width="1.8" stroke-linecap="round"/>'
    o += svg_btn(726, "That ends today")
    frames["story2"] = svg_shell(o, "serious", 220)

    # 07 Story 3 Comforting Hope
    o = svg_progress(3, 10, story=3)
    o += svg_voice_pill(158, "Warm, comforting voice")
    o += svg_mascot(195, 325, 224, "WELCOMING")
    o += svg_rich(195, 484, [("It's ", "#15201D", 800), ("not your fault.", "#0F7A62", 800)], 29)
    o += svg_text(195, 518, "Nobody taught us how to practice speaking.", 17, 700, "#15201D", "middle")
    o += svg_rect(34, 546, 322, 144, 24, "#FDFEFE", "#D6EFE7", 1.3, 'opacity="0.95"')
    o += svg_text(52, 582, "You don't need to be perfect or compete", 15, 800, "#0F7A62")
    o += svg_lines(52, 610, "Schools test what you write, rarely how you sound when your heart is racing. You just need a safe mirror to hear yourself.", 12.5, 500, "#4C5B56", n=43, lh=19)
    o += svg_btn(726, "I see it now")
    frames["story3"] = svg_shell(o, "hope", 310)

    # 08 Story 4 Excited Pathway
    o = svg_progress(4, 10, story=4)
    o += svg_voice_pill(158, "Excited & motivational")
    o += '<path d="M34 338 C118 338 136 260 195 260 C254 260 272 338 356 338" fill="none" stroke="#0F7A62" stroke-opacity="0.16" stroke-width="18" stroke-linecap="round"/>'
    o += '<path d="M34 338 C118 338 136 260 195 260 C254 260 272 338 356 338" fill="none" stroke="#0F7A62" stroke-width="6" stroke-linecap="round"/>'
    o += svg_mascot(195, 272, 132, "CELEBRATING")
    o += svg_rich(195, 410, [("Now imagine a ", "#15201D", 800)], 23)
    o += svg_rich(195, 440, [("different moment.", "#0F7A62", 800)], 23)
    o += svg_text(195, 470, "Calm voice, clear thoughts, steady pace.", 12.5, 500, "#4C5B56", "middle")
    cards = [("Calm voice", "Steady, unhurried"), ("Clear thoughts", "No second-guessing"),
             ("No rambling", "Words that land"), ("Honest minutes", "Not hours a day")]
    for i, (t, sub) in enumerate(cards):
        x, y = 34 + (i % 2) * 166, 500 + (i // 2) * 98
        o += svg_rect(x, y, 156, 84, 20, "#FDFEFE", "#C6D8D0", 1)
        o += f'<circle cx="{x+30}" cy="{y+30}" r="14" fill="#DFF2EC"/><circle cx="{x+30}" cy="{y+30}" r="5" fill="#0F7A62"/>'
        o += svg_text(x + 14, y + 60, t, 12, 800, "#15201D") + svg_text(x + 14, y + 75, sub, 10, 500, "#4C5B56")
    o += svg_btn(726, "I'm ready")
    frames["story4"] = svg_shell(o, "radiant", 280)

    # 09 Story 5 Meet Future You
    o = svg_progress(5, 10, story=5)
    o += svg_text(195, 182, "Welcome to The Future You", 27, 800, "#15201D", "middle")
    for i, m in enumerate(["Dash", "Play", "Learn", "Score"]):
        sel = m == "Play"
        o += svg_rect(34 + i * 83, 206, 75, 40, 16, "#0F7A62" if sel else "#FDFEFE", "#0F7A62" if sel else "#C6D8D0", 1)
        o += svg_text(71 + i * 83, 232, m, 12.5, 800, "#FFFFFF" if sel else "#15201D", "middle")
    o += svg_rect(34, 258, 322, 46, 16, "#DFF2EC", "#D6EFE7", 1)
    o += svg_text(195, 286, "Play: 18 speaking missions that build real habit.", 12.5, 700, "#0A5C4A", "middle")
    o += svg_mascot(195, 420, 210, "WELCOMING")
    o += svg_voice_pill(540, "Warm welcome voice")
    o += svg_rect(34, 592, 322, 106, 22, "#FDFEFE", "#D6EFE7", 1.2, 'opacity="0.95"')
    o += svg_lines(52, 616, "This isn't about becoming someone else — it's about unlocking the confident voice already inside you. Short lessons show you what works. Speaking missions make it a habit.", 11.5, 500, "#4C5B56", n=44, lh=17)
    o += svg_btn(726, "Build my plan")
    frames["story5"] = svg_shell(o, "radiant", 400)

    # 10 Plan
    o = svg_progress(10, 10)
    o += svg_mascot(195, 224, 200, "CELEBRATING")
    o += svg_text(195, 366, "Your plan is ready.", 30, 800, "#15201D", "middle")
    o += svg_text(195, 396, "Built for a student ready to build unshakable confidence.", 13, 500, "#4C5B56", "middle")
    o += svg_rect(34, 424, 322, 192, 24, "#FDFEFE", "#D6EFE7", 1.3)
    rows = [("Primary goal", "Build confidence"), ("Voice style", "Warm & friendly"), ("Languages", "English"),
            ("Daily habit", "2 min/day · 60 min/month"), ("Topics", "Daily story, Class / course")]
    for i, (k, v) in enumerate(rows):
        yy = 460 + i * 34
        o += svg_text(52, yy, k, 12.5, 500, "#4C5B56") + svg_text(338, yy, v, 12.5, 800, "#15201D", "end")
        if i < len(rows) - 1:
            o += svg_line(52, yy + 11, 338, yy + 11, "#E3ECE8", 1)
    o += svg_btn(644, "Save my plan with Google", True)
    o += svg_text(195, 742, "Required to keep your progress safe across devices.", 11.5, 500, "#4C5B56", "middle")
    frames["plan"] = svg_shell(o, "radiant", 220)


    # 05 Reset Password
    o = svg_text(36, 66, "←   Back to login", 13, 700, "#0F7A62")
    o += svg_mascot(320, 96, 82, "WELCOMING")
    o += svg_text(36, 168, "Set a new password", 30, 800, "#15201D")
    o += svg_lines(36, 202, "Choose a strong password you can remember. You'll use it to log back in.", 14, 500, "#4C5B56", n=44, lh=22)
    o += svg_field(260, "New password", placeholder="At least 8 characters")
    o += svg_field(342, "Confirm password", placeholder="Re-enter password")
    o += svg_btn(436, "Reset Password")
    o += svg_text(195, 534, "Back to login", 13, 700, "#0F7A62", "middle")
    frames["reset"] = svg_shell(o, "calm", 150)

    # 06 Email Verification
    o = svg_mascot(195, 250, 170, "WELCOMING")
    o += svg_text(195, 388, "Check your email", 30, 800, "#15201D", "middle")
    o += svg_lines(195, 424, "We sent a verification link to your inbox. Open it to confirm your account, then come back here.", 13.5, 500, "#4C5B56", n=44, lh=21)
    o += svg_rect(52, 486, 286, 56, 18, "#DFF2EC", "#D6EFE7", 1)
    o += svg_text(195, 520, "you@example.com", 14, 700, "#0A5C4A", "middle")
    o += svg_btn(586, "I've verified my email")
    o += svg_text(195, 684, "Resend email  ·  Change email", 12.5, 700, "#0F7A62", "middle")
    frames["verify"] = svg_shell(o, "hope", 260)

    # 07 Role + Goal
    o = svg_progress(1, 6)
    o += svg_text(36, 178, "Who are we building this for?", 28, 800, "#15201D")
    o += svg_lines(36, 214, "Two taps so the story and practice feel personal.", 13.5, 500, "#4C5B56", n=44, lh=20)
    o += svg_text(36, 264, "I am a...", 13, 800, "#15201D")
    chips = ["Student", "Job seeker", "Exam aspirant", "Public speaker", "Creator", "Professional"]
    for i, c in enumerate(chips):
        x = 36 + (i % 2) * 164
        y = 278 + (i // 2) * 46
        sel = c == "Student"
        o += svg_rect(x, y, 154, 38, 19, "#DFF2EC" if sel else "#FDFEFE", "#0F7A62" if sel else "#C6D8D0", 1.4 if sel else 1)
        o += svg_text(x + 77, y + 24, c, 12.5, 700, "#0A5C4A" if sel else "#15201D", "middle")
    o += svg_text(36, 440, "My main goal is...", 13, 800, "#15201D")
    goals = ["Build confidence", "Ace interviews", "Presentations", "Daily journaling"]
    for i, c in enumerate(goals):
        x = 36 + (i % 2) * 164
        y = 454 + (i // 2) * 46
        sel = c == "Build confidence"
        o += svg_rect(x, y, 154, 38, 19, "#DFF2EC" if sel else "#FDFEFE", "#0F7A62" if sel else "#C6D8D0", 1.4 if sel else 1)
        o += svg_text(x + 77, y + 24, c, 12.5, 700, "#0A5C4A" if sel else "#15201D", "middle")
    o += svg_btn(700, "Continue")
    frames["role"] = svg_shell(o, "calm", 120)

    # 13 Topics
    o = svg_progress(3, 6)
    o += svg_text(36, 178, "What will you practice?", 28, 800, "#15201D")
    o += svg_lines(36, 214, "Pick 2–4 topics. We'll build your daily practice around them.", 13.5, 500, "#4C5B56", n=46, lh=20)
    topics = ["Daily story", "Class / course", "Work project", "HR interview", "Tech interview", "Current affairs", "Public speaking", "Friends & family"]
    for i, c in enumerate(topics):
        x = 36 + (i % 2) * 164
        y = 250 + (i // 2) * 52
        sel = c in ("Daily story", "Class / course", "Public speaking")
        o += svg_rect(x, y, 154, 42, 21, "#DFF2EC" if sel else "#FDFEFE", "#0F7A62" if sel else "#C6D8D0", 1.4 if sel else 1)
        o += svg_text(x + 77, y + 26, c, 12.5, 700, "#0A5C4A" if sel else "#15201D", "middle")
    o += svg_text(195, 500, "3 selected · pick 2–4", 12, 500, "#4C5B56", "middle")
    o += svg_btn(700, "Continue")
    frames["topics"] = svg_shell(o, "calm", 140)

    # 14 Make it yours
    o = svg_progress(4, 6)
    o += svg_text(36, 170, "Make it yours", 28, 800, "#15201D")
    o += svg_lines(36, 202, "Style, comfort, languages, and your daily habit — all in one place.", 13, 500, "#4C5B56", n=48, lh=20)
    def chip_row(y, label, items, sel_idx=0):
        out = svg_text(36, y, label, 12.5, 800, "#15201D")
        for i, c in enumerate(items):
            x = 36 + (i % 2) * 164
            yy = y + 14 + (i // 2) * 42
            sel = i == sel_idx
            out += svg_rect(x, yy, 154, 34, 17, "#DFF2EC" if sel else "#FDFEFE", "#0F7A62" if sel else "#C6D8D0", 1.3 if sel else 1)
            out += svg_text(x + 77, yy + 22, c, 11.5, 700, "#0A5C4A" if sel else "#15201D", "middle")
        rows = (len(items) + 1) // 2
        return out, y + 14 + rows * 42 + 14
    y = 244
    block, y = chip_row(y, "How do you want to sound?", ["Warm & friendly", "Clear & formal", "Casual chat", "Assertive"], 0); o += block
    block, y = chip_row(y, "Where are you starting from?", ["Very comfortable", "Somewhat", "Shy / anxious"], 2); o += block
    block, y = chip_row(y, "Which languages?", ["English", "Hindi", "Marathi", "Other"], 0); o += block
    block, y = chip_row(y, "Daily habit", ["1 min", "2 min", "3 min", "5+ min"], 1); o += block
    o += svg_btn(700, "Continue")
    frames["voice"] = svg_shell(o, "calm", 120)

    # 16 Dashboard hand-off
    o = svg_mascot(195, 290, 190, "CELEBRATING")
    o += svg_text(195, 430, "You're all set.", 32, 800, "#15201D", "middle")
    o += svg_lines(195, 464, "Your space is ready. Echo will meet you on the dashboard for your first 2-minute practice.", 13.5, 500, "#4C5B56", n=44, lh=21)
    o += svg_rect(52, 520, 286, 120, 22, "#FDFEFE", "#D6EFE7", 1.2)
    o += svg_text(74, 554, "Today's first step", 12, 800, "#0F7A62")
    o += svg_text(74, 582, "A 2-minute warm-up on Daily story", 14, 700, "#15201D")
    o += svg_text(74, 606, "Voice: Warm & friendly · English", 12, 500, "#4C5B56")
    o += svg_btn(676, "Go to dashboard")
    frames["dash"] = svg_shell(o, "radiant", 260)
    for fname, label, key in FRAME_DEFS:
        svg = frames.get(key)
        if svg is None:
            raise SystemExit("Missing frame for key: " + key)
        (FRAMES / fname).write_text(svg, encoding="utf-8")
    return frames


frames = make_frames()

FLOW_MAP = [
    ("Splash / Arrival", "Auto-advance after 2s", "→ Welcome Back / Login"),
    ("", "Tap anywhere / 'Get started'", "→ Welcome Back / Login immediately"),
    ("Welcome Back / Login", "'Log in'", "Validate email + password → Role & Goal (first time) or Dashboard (returning)"),
    ("", "'Show / hide password'", "Toggle masking + state-based eye icon (fixes Issue #56)"),
    ("", "'Forgot password?'", "→ Forgot Password"),
    ("", "'Continue with Google'", "Google Credential sign-in → Role & Goal or Dashboard"),
    ("", "'Create account'", "→ Create Account"),
    ("Create Account", "'Create Account'", "Validate name, email, password, Terms → Email Verification"),
    ("", "'Already have an account? Log in'", "→ Login"),
    ("Forgot Password", "'Send reset link'", "Show 'Link sent to <email>' → Reset Password"),
    ("", "'Back to login'", "→ Login"),
    ("Reset Password", "'Reset Password'", "Validate new + confirm match → 'Password updated' → Login"),
    ("Email Verification", "'I've verified my email'", "→ Role & Goal"),
    ("", "'Resend link'", "Toast 'Verification email sent'"),
    ("Role & Goal", "Tap role / goal chips", "Enable 'Continue'; personalizes every story line"),
    ("", "'Continue'", "→ Story 1 · Reality Check (auto-narration starts)"),
    ("Story 1 · Reality Check", "Voice pill / 'Pause' / 'Replay'", "Pause, resume or replay narration; animated waveform + captions"),
    ("", "'Let's be honest'", "→ Story 2 · Cost of Silence"),
    ("", "'Skip story'", "→ Story 5 · Meet Future You"),
    ("Story 2 · Cost of Silence", "Tap familiar moments", "Toggle selected moments (private, persisted locally)"),
    ("", "'That ends today'", "→ Story 3 · It's Not Your Fault"),
    ("Story 3 · It's Not Your Fault", "'I see it now'", "→ Story 4 · Imagine"),
    ("Story 4 · Imagine", "'I'm ready'", "→ Story 5 · Meet Future You"),
    ("Story 5 · Meet Future You", "Dash / Play / Learn / Score tabs", "Swap mode description inline"),
    ("", "'Build my plan'", "→ Practice Topics"),
    ("Practice Topics", "Tap topics (2–4)", "Live counter pill; enable 'Continue' at ≥ 2"),
    ("", "'Continue'", "→ Voice & Rhythm"),
    ("Voice & Rhythm", "Style / Comfort / Languages / Time", "Save selections into OnboardingViewModel"),
    ("", "'See my plan'", "→ Your Plan"),
    ("Your Plan", "'Save my plan with Google'", "Mandatory Google sign-in → 'Enter The Future You' → Dashboard"),
    ("", "'Edit my plan'", "← Role & Goal"),
]

rows_html = "".join(
    f"<tr><td><strong>{esc(a)}</strong></td><td>{esc(b)}</td><td>{esc(c)}</td></tr>"
    for a, b, c in FLOW_MAP
)

cards_html = "".join(
    f'<div class="frame-card"><div class="frame-label">{esc(label)}</div>'
    f'<div class="frame-svg">{frames[key]}</div>'
    f'<a class="dl" href="frames/{fname}" download="{fname}">Download SVG for Figma</a></div>'
    for fname, label, key in FRAME_DEFS
)

HTML = r"""<!doctype html>
<html lang="en"><head><meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1"/>
<title>The Future You — Combined Onboarding & Auth · v4</title>
<style>
  :root{--bg:#EEF4F1;--card:#FDFEFE;--ink:#15201D;--muted:#4C5B56;--p:#0F7A62;--deep:#0A5C4A;--soft:#D6EFE7;--sel:#DFF2EC;--line:#C6D8D0;--amber:#B8670A}
  *{box-sizing:border-box}
  body{margin:0;font-family:Inter,'Segoe UI',Arial,sans-serif;background:#E5EDE9;color:var(--ink)}
  header{padding:24px 34px 18px;background:#F7FBF9;border-bottom:1px solid #D4E2DC}
  h1{margin:0 0 6px;font-size:24px;letter-spacing:-.02em}
  .sub{color:var(--muted);font-size:13.5px;max-width:1000px;line-height:1.5}
  .tabs{display:flex;gap:8px;margin-top:16px;flex-wrap:wrap}
  .tab{border:1px solid var(--line);background:var(--card);padding:9px 18px;border-radius:999px;font-weight:800;font-size:12.5px;cursor:pointer;color:var(--muted)}
  .tab.active{background:var(--p);border-color:var(--p);color:#fff}
  section{display:none} section.active{display:block}
  /* Playable prototype */
  .stage{display:flex;gap:30px;padding:26px 34px 50px;align-items:flex-start;flex-wrap:wrap}
  .phone{width:390px;height:844px;border-radius:44px;border:1px solid #BFD4CA;box-shadow:0 26px 70px rgba(10,60,45,.22);overflow:hidden;position:relative;flex:none;background:var(--bg)}
  .screen{position:absolute;inset:0;display:none;flex-direction:column;overflow:hidden;background:linear-gradient(180deg,#F7FBF9 0%,#EEF4F1 55%,#E4EFE9 100%)}
  .screen.on{display:flex;animation:scr .5s cubic-bezier(.2,.8,.2,1)}
  .screen.serious{background:linear-gradient(180deg,#EDF2EF,#E1EBE5 60%,#D7E4DD)}
  .screen.hope{background:linear-gradient(180deg,#F7FCFA,#E9F6F1 55%,#DCF0E8)}
  .screen.radiant{background:linear-gradient(180deg,#F9FDFB,#E6F5EE 55%,#D5EFE4)}
  @keyframes scr{from{opacity:0;transform:translateX(24px) scale(.985);filter:blur(4px)}to{opacity:1;transform:none;filter:none}}
  .halo{position:absolute;border-radius:50%;pointer-events:none;filter:blur(6px);animation:breathe 6s ease-in-out infinite}
  @keyframes breathe{0%,100%{transform:scale(1);opacity:.85}50%{transform:scale(1.07);opacity:1}}
  .orb{position:absolute;border-radius:50%;pointer-events:none;background:#6CE0C5;opacity:.22;animation:float 9s ease-in-out infinite}
  @keyframes float{0%,100%{transform:translateY(0)}50%{transform:translateY(-18px)}}
  .content{position:relative;z-index:2;flex:1;min-height:0;padding:26px 34px 20px;display:flex;flex-direction:column;overflow-y:auto}
  .content::-webkit-scrollbar{width:0}
  .top{display:flex;align-items:center;justify-content:space-between;margin-bottom:12px;min-height:34px}
  .word{font-size:18px;font-weight:900;letter-spacing:-.03em}
  .word em{font-style:normal;color:var(--p)}
  .muted{color:var(--muted)}
  .link{border:0;background:none;color:var(--p);font-weight:800;font-size:12.5px;cursor:pointer;padding:4px}
  .back{border:0;background:none;font-size:14px;font-weight:800;color:var(--p);cursor:pointer;padding:0}
  .hero{font-size:34px;font-weight:900;line-height:1.12;letter-spacing:-.035em;margin:8px 0 10px}
  .hero .accent{color:var(--p)}
  .story-h{font-size:26px;font-weight:900;line-height:1.2;letter-spacing:-.03em;text-align:center;margin:6px 0}
  .story-h .accent{color:var(--p)}
  .copy{font-size:14px;line-height:1.55;color:var(--muted);margin:0 0 16px}
  .mascot-wrap{display:flex;justify-content:center;align-items:center;position:relative;margin:6px 0}
  .mascot{width:210px;height:210px;animation:bob 5s ease-in-out infinite;filter:drop-shadow(0 14px 24px rgba(15,122,98,.16))}
  .mascot.sm{width:92px;height:92px}
  .mascot.big{width:248px;height:248px}
  @keyframes bob{0%,100%{transform:translateY(0)}50%{transform:translateY(-7px)}}
  .mood-WELCOMING .eyes-thoughtful,.mood-WELCOMING .eyes-empathic,.mood-WELCOMING .eyes-celebrate{display:none!important}
  .mood-THOUGHTFUL .eyes-open,.mood-THOUGHTFUL .eyes-empathic,.mood-THOUGHTFUL .eyes-celebrate{display:none!important}
  .mood-THOUGHTFUL .eyes-thoughtful{display:block!important}
  .mood-EMPATHETIC .eyes-open,.mood-EMPATHETIC .eyes-thoughtful,.mood-EMPATHETIC .eyes-celebrate{display:none!important}
  .mood-EMPATHETIC .eyes-empathic{display:block!important}
  .mood-CELEBRATING .eyes-open,.mood-CELEBRATING .eyes-thoughtful,.mood-CELEBRATING .eyes-empathic{display:none!important}
  .mood-CELEBRATING .eyes-celebrate{display:block!important}
  .mood-CELEBRATING .crest{fill:var(--amber)}
  .mood-THOUGHTFUL .crest{fill:var(--muted)}
  .voice{margin:0 auto 14px;display:inline-flex;align-items:center;gap:9px;background:var(--sel);border:1px solid rgba(15,122,98,.28);border-radius:999px;padding:8px 14px;cursor:pointer;font-size:11.5px;font-weight:800;color:var(--p);box-shadow:0 6px 18px rgba(15,122,98,.08)}
  .eq{display:flex;align-items:flex-end;gap:2.5px;height:15px}
  .eq i{width:3px;border-radius:2px;background:var(--p);display:block;animation:eq .8s ease-in-out infinite alternate}
  .eq i:nth-child(1){height:7px;animation-delay:0s}.eq i:nth-child(2){height:14px;animation-delay:.15s}
  .eq i:nth-child(3){height:9px;animation-delay:.3s}.eq i:nth-child(4){height:12px;animation-delay:.45s}
  .eq.paused i{animation-play-state:paused;height:5px}
  @keyframes eq{to{height:4px}}
  .caption{background:rgba(253,254,254,.86);backdrop-filter:blur(12px);border:1px solid var(--soft);border-radius:20px;padding:14px 16px;font-size:13.5px;line-height:1.55;color:var(--ink);box-shadow:0 12px 30px rgba(10,60,45,.07);margin:0 0 12px}
  .caption .seg{color:#93A79F;transition:color .35s}
  .caption .seg.active{color:var(--ink);font-weight:700}
  .caption .seg.accent.active{color:var(--p)}
  .glass{background:rgba(253,254,254,.86);backdrop-filter:blur(14px);border:1px solid var(--soft);border-radius:24px;padding:16px 18px;box-shadow:0 14px 34px rgba(10,60,45,.07)}
  .glass .lead{font-size:15px;font-weight:800;line-height:1.45;margin-bottom:6px}
  .glass .lead .accent{color:var(--p)}
  .glass p{font-size:12.5px;line-height:1.55;color:var(--muted);margin:0}
  .field{margin-bottom:12px}
  .field label{display:block;font-size:12px;font-weight:800;color:var(--muted);margin-bottom:6px}
  .field .inp{display:flex;align-items:center;background:var(--card);border:1.3px solid var(--line);border-radius:16px;padding:0 14px;height:50px}
  .field .inp input{flex:1;border:0;outline:0;background:none;font-size:14px;color:var(--ink);font-family:inherit}
  .field .inp input::placeholder{color:#93A79F}
  .field .inp button{border:0;background:none;color:var(--p);font-weight:800;font-size:11.5px;cursor:pointer}
  .btn{width:100%;height:56px;border:0;border-radius:28px;background:linear-gradient(90deg,var(--p),var(--deep));color:#fff;font-size:15.5px;font-weight:900;cursor:pointer;box-shadow:0 12px 26px rgba(15,122,98,.25);transition:transform .15s,box-shadow .15s;position:relative;overflow:hidden}
  .btn:hover{transform:translateY(-1px);box-shadow:0 16px 32px rgba(15,122,98,.30)}
  .btn:active{transform:scale(.985)}
  .btn:disabled{background:#D8E2DD;color:#6B7B75;box-shadow:none;cursor:not-allowed}
  .btn.ghost{background:var(--card);color:var(--ink);border:1.4px solid var(--line);box-shadow:0 6px 16px rgba(10,60,45,.05)}
  .foot{padding:10px 34px 28px;position:relative;z-index:2;flex:none;background:linear-gradient(180deg,rgba(247,251,249,0),rgba(238,244,241,.92) 28%,#E4EFE9)}
  .foot .note{text-align:center;font-size:11.5px;color:var(--muted);margin-top:9px}
  .divider{display:flex;align-items:center;gap:12px;color:var(--muted);font-size:12px;margin:16px 0;font-weight:700}
  .divider:before,.divider:after{content:"";height:1px;background:var(--line);flex:1}
  .center{text-align:center}
  .chips{display:grid;grid-template-columns:1fr 1fr;gap:9px;margin:8px 0 12px}
  .chips.four{grid-template-columns:repeat(4,1fr)}
  .chips.three{grid-template-columns:repeat(3,1fr)}
  .chip{background:var(--card);border:1.2px solid var(--line);border-radius:18px;padding:11px 12px;font-size:12.5px;font-weight:700;text-align:left;cursor:pointer;color:var(--ink);transition:all .18s}
  .chip.sel{background:var(--sel);border-color:var(--p);color:var(--p);box-shadow:0 6px 16px rgba(15,122,98,.10)}
  .pill{display:inline-block;background:var(--sel);border:1px solid var(--soft);color:var(--p);border-radius:999px;padding:6px 12px;font-size:11.5px;font-weight:800}
  .moments{display:flex;flex-direction:column;gap:9px}
  .moment{display:flex;align-items:center;gap:12px;background:var(--card);border:1.2px solid var(--line);border-radius:20px;padding:12px 14px;cursor:pointer;transition:all .18s}
  .moment.sel{background:var(--sel);border-color:var(--p);transform:scale(1.01)}
  .moment .dot{width:22px;height:22px;border-radius:50%;border:1.5px solid var(--line);flex:none;display:grid;place-items:center;font-size:12px;color:#fff}
  .moment.sel .dot{background:var(--p);border-color:var(--p)}
  .moment b{display:block;font-size:13.5px;color:var(--ink)}
  .moment small{display:block;font-size:11.5px;color:var(--muted);margin-top:2px}
  .path{position:relative;height:150px;display:flex;justify-content:center;align-items:center}
  .path svg.p{position:absolute;inset:0;width:100%;height:100%}
  .mini{display:grid;grid-template-columns:1fr 1fr;gap:9px}
  .minicard{background:var(--card);border:1px solid var(--line);border-radius:18px;padding:12px}
  .minicard .ic{width:28px;height:28px;border-radius:50%;background:var(--sel);display:grid;place-items:center;color:var(--p);font-weight:900;margin-bottom:7px}
  .minicard b{font-size:12px;display:block}.minicard small{font-size:10.5px;color:var(--muted)}
  .summary{background:var(--card);border:1px solid var(--soft);border-radius:22px;padding:6px 16px}
  .summary .row{display:flex;justify-content:space-between;gap:10px;padding:10px 0;border-bottom:1px solid #E3ECE8;font-size:12.5px}
  .summary .row:last-child{border:0}.summary .row span:first-child{color:var(--muted)}.summary .row span:last-child{font-weight:800;text-align:right}
  .prog{height:6px;background:#CADCD3;border-radius:3px;overflow:hidden}
  .prog i{display:block;height:100%;background:var(--p);border-radius:3px;transition:width .45s ease}
  .meta{display:flex;justify-content:space-between;font-size:11.5px;font-weight:800;color:var(--muted);margin:8px 0 4px}
  .splash-cta{text-align:center}
  .toast{position:absolute;left:34px;right:34px;bottom:96px;background:var(--ink);color:#fff;padding:12px 16px;border-radius:16px;font-size:12.5px;font-weight:700;opacity:0;transform:translateY(10px);transition:.25s;z-index:5;text-align:center}
  .toast.show{opacity:1;transform:none}
  /* side log */
  .side{flex:1;min-width:300px;max-width:520px}
  .panel{background:#F7FBF9;border:1px solid #D4E2DC;border-radius:22px;padding:20px 22px;margin-bottom:18px}
  .panel h2{margin:0 0 10px;font-size:16px}
  .panel p,.panel li{font-size:13px;color:var(--muted);line-height:1.65}
  .panel ul{margin:0;padding-left:18px}
  .log{height:270px;overflow-y:auto;display:flex;flex-direction:column;gap:8px}
  .entry{background:#fff;border:1px solid #DCE8E2;border-left:3px solid var(--p);border-radius:12px;padding:9px 12px;font-size:12.5px;animation:scr .25s}
  .entry b{color:var(--deep)}
  table{width:100%;border-collapse:collapse;background:#F7FBF9;border:1px solid #D4E2DC;border-radius:18px;overflow:hidden;font-size:13px}
  th,td{padding:10px 14px;text-align:left;border-bottom:1px solid #E2ECE7;vertical-align:top}
  th{background:#EBF3EF;font-size:12px;color:var(--deep)}
  .board{display:flex;flex-wrap:wrap;gap:24px;padding:28px 34px 56px}
  .frame-card{background:#F7FBF9;border:1px solid #D4E2DC;border-radius:20px;padding:14px}
  .frame-label{font-size:12.5px;font-weight:800;margin:0 0 10px 4px;color:var(--deep)}
  .frame-svg svg{width:280px;height:606px;display:block;border-radius:20px;box-shadow:0 12px 30px rgba(15,50,40,.12)}
  .dl{display:inline-block;margin-top:9px;font-size:11.5px;font-weight:800;color:var(--p);text-decoration:none}
  .wrap{padding:28px 34px 60px;max-width:1200px}
  @media(prefers-reduced-motion:reduce){*{animation:none!important;transition:none!important}}
</style></head><body>
<header>
  <h1>The Future You — Combined Onboarding & Auth · v4</h1>
  <div class="sub">Full <strong>login → signup → forgot/reset → verification → emotional story → setup → plan</strong> journey in our white &amp; green palette. Every button is wired in the playable prototype, with a live interaction log and click→action map. Built to feel like an immersive, voice-led story rather than a form.</div>
  <div class="tabs">
    <button class="tab active" onclick="tab('proto',this)">Playable prototype</button>
    <button class="tab" onclick="tab('flow',this)">Click → Action map</button>
    <button class="tab" onclick="tab('board',this)">Figma frames (16 SVGs)</button>
    <button class="tab" onclick="tab('why',this)">Why this keeps users</button>
  </div>
</header>

<section id="proto" class="active"><div class="stage">
  <div class="phone" id="phone"><div class="toast" id="toast"></div></div>
  <div class="side">
    <div class="panel"><h2>Live interaction log</h2><p>Tap anything in the phone — each action appears here with exactly what happens next.</p><div class="log" id="log"></div></div>
    <div class="panel"><h2>What makes it sticky (not a form)</h2><ul>
      <li><strong>Voice-led cinematic beats:</strong> each story auto-narrates with animated EQ bars and word-by-word caption highlighting — feels like watching a short film, not reading a survey.</li>
      <li><strong>Atmospheric progression:</strong> muted sage fog on Reality Check → warmer mint on "It's not your fault" → luminous emerald glow + drawn S-path on Imagine → radiant white-emerald on Meet Future You. The color literally lifts with the story.</li>
      <li><strong>Expressive Saarthi:</strong> thoughtful, empathetic, smiling, celebrating — large, breathing, glowing, with visible attached hands.</li>
      <li><strong>Tactile emotional participation:</strong> tapping familiar moments changes the card's depth and glow with haptics.</li>
      <li><strong>No dead ends:</strong> Skip story, Back, Replay narration, Edit plan — every control has a defined destination.</li>
    </ul></div>
  </div>
</div></section>

<section id="flow"><div class="wrap"><table>
  <thead><tr><th>Screen</th><th>Button / gesture</th><th>What happens</th></tr></thead>
  <tbody>__FLOW_ROWS__</tbody>
</table></div></section>

<section id="board"><div class="board">__CARDS__</div></section>

<section id="why"><div class="wrap"><div class="panel">
  <h2>Design rationale — competing with the reel scroll</h2>
  <ul>
    <li><strong>Hook in 2 seconds:</strong> full-bleed luminous green aura + breathing Saarthi + bold editorial headline, not a blank white form.</li>
    <li><strong>Autoplay narration:</strong> the user doesn't have to do anything for the first 6 seconds — the story plays to them with synced captions, lowering the effort to stay.</li>
    <li><strong>Emotional payoff every screen:</strong> each beat resolves one feeling (wonder → recognition → relief → possibility → welcome) before asking for a tap.</li>
    <li><strong>Progressive depth:</strong> frosted glass cards, soft bokeh, layered radial glows, and an animated S-path create visual richness while staying strictly in shades of white and green.</li>
    <li><strong>Respects the script:</strong> all copy comes from the 4 reference images / <code>EmotionalScripts</code>; profile fields, Google sign-in, and existing auth contracts remain unchanged.</li>
  </ul>
</div></div></section>

<script>
const MASCOT = `__MASCOT__`;
const S = { step:0, role:'Student', goal:'Build confidence', moments:new Set(['Stayed silent','Doubted yourself']),
  topics:new Set(['Daily story','Class / course']), style:'Warm & friendly', comfort:'Somewhat',
  langs:new Set(['English']), length:'2 min', mode:'Play', signedIn:false, narration:true, timer:null };
const SCREENS = ['splash','login','signup','forgot','reset','verify','role','story1','story2','story3','story4','story5','topics','voice','plan','dash'];
let toastTimer = null;

function log(action, result){ const el=document.createElement('div'); el.className='entry';
  el.innerHTML='<b>'+action+'</b> → '+result; document.getElementById('log').prepend(el); }
function toast(msg){ const t=document.getElementById('toast'); t.textContent=msg; t.classList.add('show');
  clearTimeout(toastTimer); toastTimer=setTimeout(()=>t.classList.remove('show'),2400); }
function tab(id,btn){ document.querySelectorAll('section').forEach(s=>s.classList.remove('active'));
  document.getElementById(id).classList.add('active'); document.querySelectorAll('.tab').forEach(t=>t.classList.remove('active')); btn.classList.add('active'); }
function go(id, action){ clearInterval(S.timer);
  document.querySelectorAll('.screen').forEach(s=>s.classList.remove('on'));
  const el=document.getElementById('scr-'+id); if(el) el.classList.add('on');
  S.step=SCREENS.indexOf(id); S.narration=true;
  if(action) log(action, 'opened '+id.toUpperCase());
  if(['story1','story2','story3','story4','story5'].includes(id)) startNarration(id);
  if(id==='splash'){ clearTimeout(window.splashTimer); window.splashTimer=setTimeout(()=>{ if(S.step===0) go('login','Splash auto-advance (11s)'); },11000); }
  render(); }
function startNarration(id){ clearInterval(S.timer); let i=0;
  S.timer=setInterval(()=>{ i++; document.querySelectorAll('#scr-'+id+' .seg').forEach((s,idx)=>s.classList.toggle('active',idx<=i));
    if(i>=4) clearInterval(S.timer); },900); }
function toggleNarration(id){ S.narration=!S.narration;
  if(S.narration) startNarration(id); else clearInterval(S.timer);
  const eq=document.querySelector('#scr-'+id+' .eq'); if(eq) eq.classList.toggle('paused',!S.narration);
  log('Voice pill ('+(S.narration?'resume':'pause')+')', S.narration?'narration playing with synced captions':'narration paused'); }
function replay(id){ startNarration(id); S.narration=true;
  document.querySelectorAll('#scr-'+id+' .seg').forEach((s,idx)=>s.classList.toggle('active',idx===0));
  log('Replay narration', 'restarted voice script for '+id); }
function val(id){ const e=document.getElementById(id); return e?e.value.trim():''; }
function chk(id){ const e=document.getElementById(id); return e?e.checked:false; }
function toggleSet(set,key){ set.has(key)?set.delete(key):set.add(key); render(); }
function submitLogin(){ const e=val('login-email'), p=val('login-pass');
  if(!e || !p){ toast('Enter your email and password to continue.'); log('Log in', 'blocked — missing email or password'); return; }
  S.signedIn=true; log('Log in ('+e+')', 'authenticated → first-time user → ROLE & GOAL');
  go('role','Log in success'); }
function google(){ S.signedIn=true; log('Continue with Google', 'Google Credential sign-in → ROLE & GOAL'); go('role','Google sign-in success'); }
function submitSignup(){ if(!val('su-name')||!val('su-email')||!val('su-pass')||!chk('su-terms')){
  toast('Complete all fields and accept Terms & Privacy Policy.'); log('Create Account','blocked — validation'); return; }
  log('Create Account ('+val('su-email')+')','account created → EMAIL VERIFICATION'); go('verify','Create Account success'); }
function submitForgot(){ if(!val('fg-email')){ toast('Enter your email address.'); return; }
  log('Send reset link ('+val('fg-email')+')','reset link sent → RESET PASSWORD'); go('reset','Send reset link'); }
function submitReset(){ if(val('rs-new').length<8 || val('rs-new')!==val('rs-conf')){
  toast('Use 8+ characters and make both passwords match.'); log('Reset Password','blocked — validation'); return; }
  log('Reset Password','password updated → LOGIN'); go('login','Reset Password success'); }
function finishPlan(){ if(!S.signedIn){ log('Save my plan with Google','mandatory Google sign-in required to save plan');
  google(); return; } log('Enter The Future You','profile saved → DASHBOARD'); go('dash','Enter The Future You'); }
function mask(id,btn){ const e=document.getElementById(id); if(!e) return;
  const show = e.type==='password'; e.type = show?'text':'password';
  btn.textContent = show?'Hide':'Show'; log('Password visibility toggle','password '+(show?'visible':'masked')+' ('+btn.textContent+' icon)'); }

function progress(n){ return '<div class="meta"><span>'+(n<=5?'Story '+n+' / 5':'Step '+n+' / 10')+'</span>'+(n<=5?'<button class="link" onclick="go(\'story5\',\'Skip story\')">Skip story</button>':'')+'</div><div class="prog"><i style="width:'+(n*10)+'%"></i></div>'; }
function voice(id,label){ return '<div style="text-align:center"><div class="voice" onclick="toggleNarration(\''+id+'\')"><span class="eq '+(S.narration?'':'paused')+'"><i></i><i></i><i></i><i></i></span><span>'+label+' · '+(S.narration?'playing · tap to pause':'paused · tap to play')+'</span></div></div>'; }
function caption(segs){ return '<div class="caption">'+segs.map((s,i)=>'<span class="seg '+(s[1]?'accent':'')+' '+(i===0?'active':'')+'">'+s[0]+' </span>').join('')+'</div>'; }
function chip(list,set,multi,cols){ return '<div class="chips '+(cols===4?'four':cols===3?'three':'')+'">'+list.map(v=>
  '<button class="chip '+(set.has(v)?'sel':'')+'" onclick="toggleSet(S.'+(multi?'moments':set===S.topics?'topics':'langs')+',\''+v.replace(/'/g,"\\'")+'\');log(\'Select '+v+'\',\'updated\')">'+v+'</button>').join('')+'</div>'; }
function foot(btn,label,onClick,disabled,note,secondary){ return '<div class="foot"><button class="btn '+(secondary?'ghost':'')+'" '+(disabled?'disabled':'')+' onclick="'+onClick+'">'+label+'</button>'+(note?'<div class="note">'+note+'</div>':'')+'</div>'; }

function render(){
 const phone=document.getElementById('phone');
 // remove old screens
 phone.querySelectorAll('.screen').forEach(s=>s.remove());
 const add=(id,cls,inner,extra='')=>{ const d=document.createElement('div'); d.className='screen '+cls+(S.step===SCREENS.indexOf(id)?' on':'');
   d.id='scr-'+id; d.innerHTML='<div class="halo" '+extra+'>'+'</div>'+inner; phone.insertBefore(d,document.getElementById('toast')); };

 add('splash','radiant','<div class="content" style="justify-content:center;padding-top:40px;padding-bottom:28px"><div class="top" style="margin-bottom:18px"><span class="word">Future <b>You</b></span></div>'+
  '<div class="mascot-wrap mood-WELCOMING" style="margin-top:8px">'+MASCOT.replace('class="mascot"','class="mascot" style="width:176px;height:176px"')+'</div>'+
  '<div class="hero center" style="font-size:24px;margin-top:18px">Your ideas deserve a voice <span class="accent">that people actually remember.</span></div>'+
  '<p class="copy center" style="margin-top:8px">A private space to practice speaking with Echo.</p>'+
  '<div class="splash-cta" style="margin-top:28px"><button class="btn" onclick="go(\'login\',\'Get started\')">Get started</button>'+
  '<div class="note">Auto-continues in 11s · tap anywhere to skip</div></div></div>',
  'style="width:420px;height:420px;left:-15px;top:95px;background:radial-gradient(circle,#6CE0C5,transparent 70%);opacity:.38"');

 add('login','', '<div class="content"><div class="top"><span class="word">the future <em>you</em></span>'+
  '<div class="mascot-wrap mood-WELCOMING" style="margin:0">'+MASCOT.replace('class="mascot"','class="mascot sm"')+'</div></div>'+
  '<h2 class="hero">Welcome Back</h2><p class="copy">Continue your journey towards becoming the best version of yourself.</p>'+
  '<div class="field"><label>Email address</label><div class="inp"><input id="login-email" type="email" placeholder="you@example.com"/></div></div>'+
  '<div class="field"><label>Password</label><div class="inp"><input id="login-pass" type="password" placeholder="Your password"/><button onclick="mask(\'login-pass\',this)">Show</button></div></div>'+
  '<div style="text-align:right;margin:-4px 0 14px"><button class="link" onclick="go(\'forgot\',\'Forgot password?\')">Forgot password?</button></div>'+
  '<button class="btn" onclick="submitLogin()">Log in</button>'+
  '<div class="divider">or</div><button class="btn ghost" onclick="google()">Continue with Google</button>'+
  '<div class="center muted" style="margin-top:18px;font-size:13px">New to The Future You? <button class="link" onclick="go(\'signup\',\'Create account\')">Create account</button></div>'+
  '<div style="margin-top:auto;text-align:center;font-size:11.5px;color:var(--muted)">Private by design · your practice stays yours</div></div>');

 add('signup','','<div class="content"><div class="top"><button class="back" onclick="go(\'login\',\'Back to login\')">← Back</button><span class="pill">01 / 02</span></div>'+
  '<h2 class="hero">Begin your journey</h2><p class="copy">Create your account to keep your progress safe.</p>'+
  '<div class="field"><label>Full name</label><div class="inp"><input id="su-name" placeholder="Your name"/></div></div>'+
  '<div class="field"><label>Email address</label><div class="inp"><input id="su-email" type="email" placeholder="you@example.com"/></div></div>'+
  '<div class="field"><label>Password</label><div class="inp"><input id="su-pass" type="password" placeholder="At least 8 characters"/><button onclick="mask(\'su-pass\',this)">Show</button></div></div>'+
  '<label style="display:flex;gap:10px;align-items:center;font-size:12px;color:var(--muted);font-weight:700;margin:6px 0 16px"><input id="su-terms" type="checkbox"/> I agree to the Terms & Privacy Policy</label>'+
  '<button class="btn" onclick="submitSignup()">Create Account</button>'+
  '<div class="center" style="margin-top:16px;font-size:13px;color:var(--muted)">Already have an account? <button class="link" onclick="go(\'login\',\'Log in link\')">Log in</button></div></div>');

 add('forgot','','<div class="content"><div class="top"><button class="back" onclick="go(\'login\',\'Back to login\')">← Back to login</button>'+
  '<div class="mascot-wrap mood-EMPATHETIC" style="margin:0">'+MASCOT.replace('class="mascot"','class="mascot sm"')+'</div></div>'+
  '<h2 class="hero">Don\'t worry.</h2><p class="copy">Enter your email and we\'ll help you reset your password.</p>'+
  '<div class="field"><label>Email address</label><div class="inp"><input id="fg-email" type="email" placeholder="you@example.com"/></div></div>'+
  '<button class="btn" onclick="submitForgot()">Send reset link</button>'+
  '<div class="glass" style="margin-top:26px"><div class="lead">After sending the link</div><p>Set a new password, confirm it, and return to Log in with your updated credentials.</p></div></div>');

 add('reset','','<div class="content"><div class="top"><button class="back" onclick="go(\'login\',\'Back to login\')">← Back to login</button></div>'+
  '<h2 class="hero">Reset Password</h2><p class="copy">Choose a strong new password for your account.</p>'+
  '<div class="field"><label>New password</label><div class="inp"><input id="rs-new" type="password" placeholder="At least 8 characters"/><button onclick="mask(\'rs-new\',this)">Show</button></div></div>'+
  '<div class="field"><label>Confirm new password</label><div class="inp"><input id="rs-conf" type="password" placeholder="Repeat new password"/><button onclick="mask(\'rs-conf\',this)">Show</button></div></div>'+
  '<button class="btn" onclick="submitReset()">Reset Password</button></div>');

 add('verify','','<div class="content"><div class="top"><span class="word">the future <em>you</em></span></div>'+
  '<div class="mascot-wrap mood-WELCOMING" style="margin-top:40px">'+MASCOT+'</div>'+
  '<h2 class="hero center" style="font-size:29px">Check your inbox</h2>'+
  '<p class="copy center">We sent a verification link to <strong>'+(val('su-email')||'your email')+'</strong>. Verify it to unlock your personal story.</p>'+
  '<button class="btn" onclick="log(\'I\'ve verified my email\',\'verified → ROLE & GOAL\');go(\'role\',\'Email verified\')">I\'ve verified my email</button>'+
  '<button class="btn ghost" style="margin-top:10px" onclick="toast(\'Verification email sent again.\');log(\'Resend link\',\'verification email resent\')">Resend link</button></div>');

 const ROLES=['Student','Job seeker','Exam aspirant','Public speaker','Creator','Professional','Personal growth','Other'];
 const GOALS=['Build confidence','Clarity / pronunciation','Ace interviews','Presentations','Storytelling','Daily journaling','Reduce nervousness','Other'];
 add('role','','<div class="content">'+progress(1)+'<h2 class="hero" style="font-size:27px;margin-top:14px">Who are we building this for?</h2>'+
  '<p class="copy">Two taps so the story sounds like it was written for you.</p>'+
  '<div style="font-size:13px;font-weight:900;color:var(--deep);margin-top:6px">I am a...</div>'+
  '<div class="chips">'+ROLES.map(r=>'<button class="chip '+(S.role===r?'sel':'')+'" onclick="S.role=\''+r+'\';log(\'Role: '+r+'\',\'personalization updated\');render()">'+r+'</button>').join('')+'</div>'+
  '<div style="font-size:13px;font-weight:900;color:var(--deep);margin-top:12px">My main goal is...</div>'+
  '<div class="chips">'+GOALS.map(g=>'<button class="chip '+(S.goal===g?'sel':'')+'" onclick="S.goal=\''+g+'\';log(\'Goal: '+g+'\',\'personalization updated\');render()">'+g+'</button>').join('')+'</div></div>'+
  foot('x','Continue','go(\'story1\',\'Role + Goal → Story 1\')',false,'Your answers personalize the next 5 story beats.'));

 add('story1','serious','<div class="content">'+progress(1)+voice('story1','Calm, honest voice')+
  '<div class="mascot-wrap mood-THOUGHTFUL" style="margin:4px 0 2px">'+MASCOT+'</div>'+
  '<div class="story-h">Can I ask you something <span class="accent">honest?</span></div>'+
  caption([['Can I ask you something honest?',0],['As a '+S.role.toLowerCase()+' trying to '+S.goal.toLowerCase(),1],['have you ever wondered how far ahead you\'d be',0],['if your voice matched your real potential?',1]])+
  '<div class="glass"><div class="lead">You have <span class="accent">dreams and ideas.</span></div>'+
  '<p>Knowing the answer isn\'t enough when hesitation takes the mic.</p></div></div>'+
  foot('x','Let\'s be honest','go(\'story2\',\'Story 1 → Story 2\')'),
  'style="width:400px;height:400px;left:-5px;top:120px;background:radial-gradient(circle,#6CE0C5,transparent 70%);opacity:.20"');

 add('story2','serious','<div class="content">'+progress(2)+voice('story2','Empathetic voice')+
  '<div class="story-h">How many <span class="accent">opportunities slipped past?</span></div>'+
  '<p class="copy center" style="margin:0 0 12px">Tap the ones that feel familiar — this stays private to you.</p>'+
  '<div class="moments">'+[['Stayed silent','Wanted to speak up, but held back'],['Feared judgment','Doubt whispered you weren\'t ready'],
    ['Doubted yourself','Felt not ready enough to step up'],['Postponed starting','Said "next week" more than once']].map(m=>
    '<div class="moment '+(S.moments.has(m[0])?'sel':'')+'" onclick="toggleSet(S.moments,\''+m[0]+'\');log(\'Moment: '+m[0]+'\',S.moments.has(\''+m[0]+'\')?\'selected\':\'deselected\')">'+
    '<span class="dot">'+(S.moments.has(m[0])?'✓':'')+'</span><div><b>'+m[0]+'</b><small>'+m[1]+'</small></div></div>').join('')+'</div>'+
  '<div class="glass" style="margin-top:14px"><p>"Sometimes the biggest wall isn\'t the world — it\'s the hesitation we carry inside."</p></div></div>'+
  foot('x','That ends today','go(\'story3\',\'Story 2 → Story 3\')'),
  'style="width:360px;height:360px;left:15px;top:130px;background:radial-gradient(circle,#6CE0C5,transparent 70%);opacity:.18"');

 add('story3','hope','<div class="content">'+progress(3)+voice('story3','Warm, comforting voice')+
  '<div class="mascot-wrap mood-WELCOMING" style="margin:4px 0">'+MASCOT+'</div>'+
  '<div class="story-h" style="font-size:30px">It\'s <span class="accent">not your fault.</span><br/><span style="font-size:19px;font-weight:800">Nobody taught us how to practice speaking.</span></div>'+
  caption([['Hey — it\'s not your fault',0],['Nobody taught us how to practice speaking',0],['Schools test what you write, rarely how you sound',0],['You just need a safe mirror, and a chance to begin',1]])+
  '<div class="glass"><div class="lead">You don\'t need to be <span class="accent">perfect</span> or compete with anyone.</div>'+
  '<p>Just a safe mirror to hear yourself, and a chance to begin.</p></div></div>'+
  foot('x','I see it now','go(\'story4\',\'Story 3 → Story 4\')'),
  'style="width:420px;height:420px;left:-15px;top:110px;background:radial-gradient(circle,#6CE0C5,transparent 70%);opacity:.36"');

 add('story4','radiant','<div class="content">'+progress(4)+voice('story4','Excited & motivational')+
  '<div class="path"><svg class="p" viewBox="0 0 322 150"><path d="M8 128 C95 128 112 40 161 40 C210 40 227 128 314 128" fill="none" stroke="#0F7A62" stroke-opacity=".14" stroke-width="18" stroke-linecap="round"/>'+
  '<path d="M8 128 C95 128 112 40 161 40 C210 40 227 128 314 128" fill="none" stroke="#0F7A62" stroke-width="6" stroke-linecap="round"/>'+
  '<circle cx="8" cy="128" r="7" fill="#0F7A62"/><circle cx="314" cy="128" r="8" fill="#B8670A"/></svg>'+
  '<div class="mascot-wrap mood-CELEBRATING" style="margin:0;position:relative;z-index:2">'+MASCOT.replace('class="mascot"','class="mascot" style="width:124px;height:124px"')+'</div></div>'+
  '<div class="story-h" style="font-size:24px">Now imagine stepping in to <span class="accent">'+S.goal.toLowerCase()+'</span>.</div>'+
  caption([['You step in to '+S.goal.toLowerCase(),1],['calm voice, clear thoughts, steady pace',0],['No rambling, no second-guessing every word',0],['Just a few honest minutes can change how people hear you',1]])+
  '<div class="mini">'+[['Calm voice','Steady, unhurried'],['Clear thoughts','No second-guessing'],
    ['No rambling','Words that land'],['Few honest minutes','Not hours a day']].map(c=>
    '<div class="minicard"><div class="ic">•</div><b>'+c[0]+'</b><small>'+c[1]+'</small></div>').join('')+'</div></div>'+
  foot('x','I\'m ready','go(\'story5\',\'Story 4 → Story 5\')'),
  'style="width:420px;height:420px;left:-15px;top:90px;background:radial-gradient(circle,#6CE0C5,transparent 70%);opacity:.42"');

 const MODES={Dash:'Daily goal ring, streak, and recent growth.',Play:'18 speaking missions that build real habit.',
   Learn:'18 short lessons matched to every skill.',Score:'Honest feedback on clarity, pace, fillers & tone.'};
 add('story5','radiant','<div class="content">'+progress(5)+
  '<h2 class="story-h" style="font-size:28px;margin-top:8px">Welcome to <span class="accent">The Future You</span></h2>'+
  '<div class="chips four">'+Object.keys(MODES).map(m=>'<button class="chip '+(S.mode===m?'sel':'')+'" style="text-align:center;padding:10px 4px" onclick="S.mode=\''+m+'\';log(\'Tab: '+m+'\',\'mode description swapped\');render()">'+m+'</button>').join('')+'</div>'+
  '<div class="glass" style="padding:12px;margin-bottom:6px"><p style="text-align:center;color:var(--deep);font-weight:800">'+S.mode+': '+MODES[S.mode]+'</p></div>'+
  '<div class="mascot-wrap mood-WELCOMING" style="margin:0">'+MASCOT+'</div>'+
  voice('story5','Warm welcome voice')+
  '<div class="glass"><p>"This isn\'t about becoming someone else — it\'s about unlocking the confident voice already inside you. Short lessons show you what works. Speaking missions make it a habit. Private feedback acts as your honest mirror."</p></div></div>'+
  foot('x','Build my plan','go(\'topics\',\'Story 5 → Topics\')'),
  'style="width:420px;height:420px;left:-15px;top:170px;background:radial-gradient(circle,#6CE0C5,transparent 70%);opacity:.40"');

 const TOPICS=['Daily story','Class / course','Work project','HR interview','Tech interview','Current affairs','Elevator pitch','Impromptu','Motivational','Custom topic'];
 add('topics','','<div class="content">'+progress(6)+'<h2 class="hero" style="font-size:27px;margin-top:14px">What will you practice?</h2>'+
  '<p class="copy">Pick 2–4 real-life topics. You can change them anytime.</p>'+
  '<span class="pill">'+S.topics.size+' of 4 picked</span>'+
  '<div class="chips">'+TOPICS.map(t=>'<button class="chip '+(S.topics.has(t)?'sel':'')+'" onclick="toggleSet(S.topics,\''+t+'\');log(\'Topic: '+t+'\',\'updated\')">'+t+'</button>').join('')+'</div></div>'+
  foot('x','Continue','go(\'voice\',\'Topics → Voice & Rhythm\')',S.topics.size<2,'Choose at least 2 topics.'));

 add('voice','','<div class="content">'+progress(7)+'<h2 class="hero" style="font-size:27px;margin-top:14px">Make it yours</h2>'+
  '<p class="copy">Zero judgment here — this sets your starting pace.</p>'+
  '<div style="font-size:13px;font-weight:900;color:var(--deep)">How do you want to sound?</div>'+
  '<div class="chips">'+['Warm & friendly','Clear & formal','Casual chat','Assertive & concise'].map(s=>
    '<button class="chip '+(S.style===s?'sel':'')+'" onclick="S.style=\''+s+'\';log(\'Style: '+s+'\',\'updated\');render()">'+s+'</button>').join('')+'</div>'+
  '<div style="font-size:13px;font-weight:900;color:var(--deep);margin-top:10px">Where are you starting from?</div>'+
  '<div class="chips three">'+['Very comfortable','Somewhat','Shy / anxious'].map(c=>
    '<button class="chip '+(S.comfort===c?'sel':'')+'" style="text-align:center;font-size:11.5px" onclick="S.comfort=\''+c+'\';log(\'Comfort: '+c+'\',\'updated\');render()">'+c+'</button>').join('')+'</div>'+
  '<div style="font-size:13px;font-weight:900;color:var(--deep);margin-top:10px">Languages</div>'+
  '<div class="chips four">'+['English','Hindi','Marathi','Other'].map(l=>
    '<button class="chip '+(S.langs.has(l)?'sel':'')+'" style="text-align:center;font-size:11.5px" onclick="toggleSet(S.langs,\''+l+'\');log(\'Language: '+l+'\',\'updated\')">'+l+'</button>').join('')+'</div>'+
  '<div style="font-size:13px;font-weight:900;color:var(--deep);margin-top:10px">Daily habit</div>'+
  '<div class="chips four">'+['1 min','2 min','3 min','5+ min'].map(l=>
    '<button class="chip '+(S.length===l?'sel':'')+'" style="text-align:center;font-size:11.5px" onclick="S.length=\''+l+'\';log(\'Daily habit: '+l+'\',\'updated\');render()">'+l+'</button>').join('')+'</div></div>'+
  foot('x','See my plan','go(\'plan\',\'Voice & Rhythm → Your Plan\')',S.langs.size<1,'Choose at least 1 language.'));

 add('plan','radiant','<div class="content">'+progress(8)+
  '<div class="mascot-wrap mood-CELEBRATING" style="margin:14px 0 0">'+MASCOT+'</div>'+
  '<h2 class="hero center" style="font-size:30px;margin:4px 0">Your plan is ready.</h2>'+
  '<p class="copy center">Built for a '+S.role.toLowerCase()+' ready to '+S.goal.toLowerCase()+'.</p>'+
  '<div class="summary"><div class="row"><span>Primary goal</span><span>'+S.goal+'</span></div>'+
  '<div class="row"><span>Voice style</span><span>'+S.style+'</span></div>'+
  '<div class="row"><span>Languages</span><span>'+Array.from(S.langs).join(', ')+'</span></div>'+
  '<div class="row"><span>Daily habit</span><span>'+S.length+'/day · '+(S.length==='2 min'?60:30)+' min/month</span></div>'+
  '<div class="row"><span>Topics</span><span>'+Array.from(S.topics).join(', ')+'</span></div></div>'+
  '<button class="link" style="align-self:center;margin-top:12px" onclick="go(\'role\',\'Edit my plan\')">Edit my plan</button></div>'+
  foot('x',S.signedIn?'Enter The Future You':'Save my plan with Google','finishPlan()',false,
    S.signedIn?'Your plan is saved to your account.':'Required to keep your progress safe across devices.'),
  'style="width:400px;height:400px;left:-5px;top:60px;background:radial-gradient(circle,#6CE0C5,transparent 70%);opacity:.38"');

 add('dash','','<div class="content"><div class="top"><span class="word">the future <em>you</em></span></div>'+
  '<div class="mascot-wrap mood-CELEBRATING" style="margin-top:70px">'+MASCOT+'</div>'+
  '<h2 class="hero center">You\'re in.</h2><p class="copy center">Your personal story, 18 guided levels and daily plan are ready.</p>'+
  '<button class="btn" onclick="toast(\'Dashboard is the next existing app screen.\');log(\'Continue to Dashboard\',\'hand-off to MainActivity / Dash\')">Continue to Dashboard</button>'+
  '<button class="btn ghost" style="margin-top:10px" onclick="go(\'splash\',\'Replay onboarding\')">Replay onboarding</button></div>');
}

go('splash');
</script></body></html>"""

HTML = (HTML.replace("__FLOW_ROWS__", rows_html)
            .replace("__CARDS__", cards_html)
            .replace("__MASCOT__", MASCOT_SVG))
(OUT / "index.html").write_text(HTML, encoding="utf-8")
print("Built v4 prototype +", len(FRAME_DEFS), "Figma SVG frames in", OUT)
