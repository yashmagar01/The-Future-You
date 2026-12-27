# The Future You — Combined Onboarding & Auth · v4 (final)

## URL to test
`http://localhost:8123/v4/index.html` (served from `D:\future_you\onboarding-figma` on port 8123).

## Screens (16)
1. Splash / Intro (app name "Future You", hook, Echo, compact spacing)
2. Login (email, password + show/hide, Forgot, Google, Create account)
3. Create Account → Email Verification
4. Forgot Password → Reset Password
5. Role + Goal (merged onto one screen)
6–10. Story 1–5 (exact Regain copy, synced narration, moments cards)
11. TOPICS
12. Make it yours (style + comfort + languages + daily habit merged onto one screen)
13. Your Plan / COMPLETION
14. Dashboard hand-off

STYLE, COMFORT, LANGUAGES and LENGTH are on the single "Make it yours" screen (16–19 merged).

## Spacing fixes applied
- `.splash-cta` no longer has `margin-top:auto` — the CTA now sits right after the hero (splash: top → mascot → hero → CTA), so there is no big gap before the button.
- Mascot on the splash reduced 208px → 170px; hero font 27 → 24; removed the extra "Your best chapter begins here" pill.
- Card/chip/moment/summary/caption/foot/btn/mascot heights were tightened earlier (no excessive white space).

## Notes
- Design review only; no app/Web code changed; PR #53 untouched.
- Still pending: Figma file access to place the frames for the leader.
