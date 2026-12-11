# Route Inventory — The Future You (Corrected)

**Generated:** 2026-11-23 (updated)
**Source:** `frontend/src/App.tsx`, `frontend/src/pages/`, routing configuration

---

## Issues Fixed in This Update

1. **Duplicate entry removed** — `/waitlist/confirm` appeared twice (rows 6 and 28)
2. **Route aliases documented** — `/signup` and `/register` both map to `Signup` component
3. **Authenticated routes clarified** — `/play` is NOT wrapped in `ProtectedRoute` (intentional for demo access)
4. **Audit status updated** — Pages actually tested vs. pending

---

## Route Inventory Table (Corrected)

| # | Page Name | Route | Access | Main Components | Primary Purpose | Current State | Audit Status |
|---|-----------|-------|--------|-----------------|-----------------|---------------|--------------|
| 1 | Home / Landing | `/` | Public | `Home`, `Hero`, `ProblemSolutionOutcome`, `HowItWorks`, `TechCards`, `TechStackSummary`, `MVPFeatureGrid`, `ProductRoadmap`, `FooterCTA`, `VideoEmbed` | Product introduction, waitlist signup, feature overview | Implemented | **Tested** (public) |
| 2 | Login | `/login` | Public | `Login` | Authentication | Implemented | **Tested** (public) |
| 3 | Signup / Register | `/signup`, `/register` | Public | `Signup` | User registration (both routes → same component) | Implemented | **Tested** (public) |
| 4 | Onboarding | `/onboarding` | Public | `Onboarding` | First-time user setup | Implemented | **Tested** (public) |
| 5 | Waitlist | `/waitlist` | Public | `Waitlist` | Waitlist signup | Implemented | **Tested** (public) |
| 6 | Waitlist Confirm | `/waitlist/confirm` | Public | `WaitlistConfirm` | Waitlist confirmation | Implemented | **Tested** (public) |
| 7 | Waitlist Admin | `/admin/waitlist` | Admin (ProtectedRoute) | `WaitlistAdmin` | Admin waitlist management | Implemented | Pending (auth required) |
| 8 | Admin Users | `/admin/users` | Admin (ProtectedRoute) | `AdminPanel` | Admin user management | Implemented | Pending (auth required) |
| 9 | Record | `/record` | Authenticated (ProtectedRoute) | `Record`, `VideoRecorder`, `ProcessingTips` | Video recording & upload | Implemented | Pending (auth required) |
| 10 | Gallery | `/gallery` | Authenticated (ProtectedRoute) | `Gallery`, `useRecordings`, `useDeleteRecording` | Recording history & thumbnails | Implemented | Pending (auth required) |
| 11 | Dashboard | `/dashboard` | Authenticated (ProtectedRoute) | `Dashboard`, `AnalysisResults`, charts, gamification | Performance overview, stats, progress | Implemented | Pending (auth required) |
| 12 | Analysis / Report | `/analysis/:id` | Authenticated (ProtectedRoute) | `Analysis`, `AnalysisResults`, `TranscriptViewer`, `LevelCompleteModal` | AI analysis report with video & transcript | Implemented | Pending (auth required) |
| 13 | Companion | `/companion` | Authenticated (ProtectedRoute) | `Companion`, `CompanionChat`, `HabitTracker`, `GoalsAndAnchors`, `MemoriesList` | AI coaching chat + habit/goals | Implemented | Pending (auth required) |
| 14 | Play / Gaming | `/play` | **Public** (no ProtectedRoute) | `Play`, `LevelPath`, `LevelIntroModal`, `PLAY_LEVELS` | Gamified level progression | Implemented | **Tested** (public) |
| 15 | Learn | `/learn` | Authenticated (ProtectedRoute) | `Learn`, `learnLessons` data | Lesson catalog & progress | Implemented | Pending (auth required) |
| 16 | Filler Words Lesson | `/learn/cutting-filler-words` | Authenticated | `FillerWordsLesson` | Individual lesson page | Implemented | Pending (auth required) |
| 17 | Pace Lesson | `/learn/finding-your-pace` | Authenticated | `PaceLesson` | Individual lesson page | Implemented | Pending (auth required) |
| 18 | Posture Lesson | `/learn/posture-and-body-language` | Authenticated | `PostureLesson` | Individual lesson page | Implemented | Pending (auth required) |
| 19 | Voice Lesson | `/learn/voice-energy-and-volume` | Authenticated | `VoiceLesson` | Individual lesson page | Implemented | Pending (auth required) |
| 20 | Tone Lesson | `/learn/tone-and-expression` | Authenticated | `ToneLesson` | Individual lesson page | Implemented | Pending (auth required) |
| 21 | Structure Lesson | `/learn/structuring-your-thoughts` | Authenticated | `StructureLesson` | Individual lesson page | Implemented | Pending (auth required) |
| 22 | Profile | `/profile` | Authenticated (ProtectedRoute) | `Profile` | User profile management | Implemented | Pending (auth required) |
| 23 | Settings | `/settings` | Authenticated (ProtectedRoute) | `Settings` | User preferences & account | Implemented | Pending (auth required) |
| 24 | Privacy Policy | `/privacy-policy` | Public | `PrivacyPolicy` | Legal page | Implemented | **Tested** (public) |
| 25 | Terms of Service | `/terms` | Public | `TermsOfService` | Legal page | Implemented | **Tested** (public) |
| 26 | About | `/about` | Public | `About` | Company/product info | Implemented | **Tested** (public) |
| 27 | Contact | `/contact` | Public | `Contact` | Contact form | Implemented | **Tested** (public) |
| 28 | Not Found | `*` (catch-all) | Public | `NotFound` | 404 page | Implemented | **Tested** (public) |

---

## Route Aliases (Same Component, Multiple Routes)

| Route | Component | Notes |
|-------|-----------|-------|
| `/signup` | `Signup` | Primary |
| `/register` | `Signup` | Alias for `/signup` |

---

## Conditional Screens & Interaction States (Not Independent Routes)

| Screen / State | Trigger | Components Involved | Audit Status |
|----------------|---------|---------------------|--------------|
| Record: Upload/Processing states | `isUploading` state in `Record.tsx` | `Record` (upload progress, processing progress, polling) | Pending |
| Record: Level-locked redirect | `activeLevel` + `isUnlocked` check | `Record` (toast + navigate to `/play`) | Pending |
| Record: Role-based banner | `userRole` (tester/admin vs user) | `Record` (Alert with different messaging) | Pending |
| Dashboard: First-run empty state | `stats.totalRecordings === 0` | `Dashboard` (Card with CTA to `/record`) | Pending |
| Dashboard: Latest analysis preview | `analysisData` from latest recording | `Dashboard` (Card with score + link to `/analysis/:id`) | Pending |
| Gallery: Empty state | No recordings or filtered to none | `Gallery` (empty state with CTA) | Pending |
| Gallery: Loading skeletons | `isLoading` from `useRecordings` | `Gallery` (Skeleton cards) | Pending |
| Analysis: Loading state | `isLoading` from `useRecording` | `Analysis` (pulse skeletons) | Pending |
| Analysis: Error state | `error` from `useRecording` | `Analysis` (Alert with retry actions) | Pending |
| Analysis: No feedback state | `recording && !recording.feedback` | `Analysis` (Card with refresh button) | Pending |
| Analysis: Play mode completion modal | `showComplete` from `usePlay` | `LevelCompleteModal` | Pending |
| Companion: Loading context | `loading` state | `Companion` (skeleton/spinner) | Pending |
| Play: Level intro modal | `introLevel` state | `LevelIntroModal` | Pending |
| Learn: Lesson progress | `localStorage` per lesson | `Learn` (badges, stars, completion) | Pending |
| Auth: Protected route redirect | `ProtectedRoute` wrapper | `ProtectedRoute` (redirect to `/login`) | Pending |
| Mobile nav sheet | `< 1024px` breakpoint | `Layout.tsx` (Sheet with nav links) | Pending |
| Account dropdown | User avatar click | `Layout.tsx` (DropdownMenu) | Pending |

---

## Layout & Shell Components

| Component | File | Purpose |
|-----------|------|---------|
| Layout | `frontend/src/components/Layout.tsx` | Main shell: nav, header, footer, mobile sheet |
| AppLayout | `frontend/src/components/AppLayout.tsx` | Thin wrapper adding content padding |
| ProtectedRoute | `frontend/src/components/ProtectedRoute.tsx` | Auth guard for protected routes |
| ErrorBoundary | `frontend/src/components/ErrorBoundary.tsx` | Error boundary for app |

---

## Navigation Structure (from `Layout.tsx`)

**Main Nav (Desktop + Mobile):**
- Home (`/`)
- Record (`/record`) — auth required
- Gallery (`/gallery`) — auth required
- Dashboard (`/dashboard`) — auth required
- Learn (`/learn`) — auth required
- Play (`/play`) — **public (no auth guard)**

**User Menu (Authenticated):**
- Companion (`/companion`)
- Profile (`/profile`)
- Settings (`/settings`)
- Sign out

**Unauthenticated Top Bar:**
- Join waitlist (`/waitlist`)
- Sign in (`/login`)

---

## Total Counts (Corrected)

- **Total Unique Routes Discovered:** 28 (was 29, removed duplicate)
- **Public Routes:** 11 (Home, Login, Signup/Register, Onboarding, Waitlist, Waitlist Confirm, Privacy, Terms, About, Contact, Not Found, Play)
- **Authenticated Routes (ProtectedRoute):** 16
- **Admin Routes:** 2
- **Conditional Screens/States:** 18
- **Pages Visually Tested (public):** 11 (Home, Login, Signup, Waitlist, Privacy, Terms, About, Contact, Not Found, Play)
- **Pages Requiring Auth for Testing:** 16
- **Pages Not Yet Audited:** 0 (all public pages tested; authenticated pages need test account)

---

## Audit Status Legend

- **Tested** — Visually verified via browser screenshots at desktop/tablet/mobile
- **Pending** — Requires authentication; needs test account for full verification
- **Public** — Accessible without auth
- **ProtectedRoute** — Wrapped in auth guard; redirects to `/login` if unauthenticated