<p align="center">
  <img src="docs/assets/readme-header.svg" alt="The Future You — communication, reflection and growth" width="100%">
</p>

<h1 align="center">The Future You</h1>

<p align="center">
  <strong>You are not your final version. You are always becoming.</strong><br>
  Private speaking practice designed around real recordings, measurable clarity, and calm AI coaching.
</p>

<p align="center">
  <a href="https://the-future-you.vercel.app/">Live web app</a> ·
  <a href="https://github.com/yashmagar01/The-Future-You/tree/android/future-you-android">Native Android app</a> ·
  <a href="https://github.com/yashmagar01/The-Future-You/tree/android/docs/architecture">Architecture notes</a>
</p>

---

## What it is

The Future You helps people understand not only *what* they say, but *how* they communicate. Users practise through recorded reflections and guided exercises, then review evidence about their delivery and decide what to improve next.

The repository contains a web application, a shared Node.js/Python processing backend, Supabase infrastructure, and a native Android application under active development.

**Product principle:** the app is a private practice room, not a public feed. Feedback should be grounded in the user's own session data, explain its limits, and point to one useful next step.

## Repository status

The repository's `main` and `android` branches are currently separate lines of work. This README deliberately describes their state separately rather than implying that the Android work has already shipped on `main`.

| Branch | Review baseline | What it currently represents |
|---|---|---|
| `main` | `8f540f0f` | Default web/release line. Contains the React web app, shared backend and an earlier Android project baseline. |
| `android` | `b0ed0f51` | Newer native Android and cross-platform integration line. Contains the expanded Android app, canonical shared content, additional migrations, and recent Play-score hardening. |

At the review snapshot on **18 December 2026**, GitHub reported the `android` branch as **12 commits ahead and 13 commits behind** `main`. The branches have not been merged. Re-check the comparison before integrating them.

- [Compare `main` and `android`](https://github.com/yashmagar01/The-Future-You/compare/main...android)
- [Open the `main` branch](https://github.com/yashmagar01/The-Future-You/tree/main)
- [Open the `android` branch](https://github.com/yashmagar01/The-Future-You/tree/android)

### Which Android folder is canonical?

Use **`future-you-android/`** for current native Android development.

The separate **`android/`** directory is an older ReGain-inspired prototype. It is retained for reference and is not the target for new Android implementation work.

At the review snapshot, `future-you-android/` contained:

| Branch | Production Kotlin files (`src/main`) | Kotlin test files (`src/test` and `src/androidTest`) |
|---|---:|---:|
| `main` | 36 | 2 |
| `android` | 78 | 11 |

These counts describe repository files, not a claim that every screen or workflow has passed device QA.

## Product capabilities

### Web application — `main`

- Record video reflections and review the resulting analysis.
- Inspect transcripts, speaking pace, filler-word patterns, delivery metrics, and session feedback.
- Review recordings and progress through dashboard and history views.
- Practise with Learn content and Play challenges.
- Use the AI Companion, habit endpoints, and saved reflection memories.

### Native Android — `android`

The current native target is a Kotlin + Jetpack Compose application with:

- Onboarding, Home, Learn, Play, Record, Analysis, Progress, Profile, and authentication flows.
- Native microphone capture to app-private `.m4a` files.
- Local Room persistence for recordings, profiles, lesson progress, and Play progress.
- WorkManager-backed upload and progress synchronization, with retryable pending work.
- Supabase authentication, including Google Credential Manager integration and encrypted token storage using Android Keystore.
- Play sessions, scoring, badges, progression, and leaderboard integration.

The Android branch's canonical content bundle currently defines **18 Learn lessons, 18 Play levels, 35 badges, and 10 progression ranks**. Web and Android adapters consume the same JSON contract on that branch.

> **Important:** Android's offline-first design means capture and local progress can be retained on the device while sync is pending. It does **not** mean that the complete AI analysis runs on-device or that every feature works without a network connection.

## Architecture

The system has two clients and a shared processing/data layer.

```mermaid
flowchart TB
    subgraph Clients["Client applications"]
        WEB["Web app<br/>React · TypeScript · Vite"]
        AND["Android app<br/>Kotlin · Jetpack Compose"]
        ROOM[("Android local store<br/>Room + DataStore")]
    end

    subgraph Cloud["Identity and data"]
        AUTH["Supabase Auth"]
        DB[("Supabase PostgreSQL<br/>Row Level Security")]
        STORAGE[("Supabase Storage<br/>recordings bucket")]
        EDGE["Supabase Edge Functions"]
    end

    subgraph Processor["Processing services"]
        API["Node.js / Express API<br/>JWT verification · upload · scoring"]
        QUEUE["Recording worker queue"]
        WHISPER["faster-whisper<br/>transcription + timeline"]
        PY["Python AI engine<br/>audio · vision · text · fusion"]
        COMPANION["AI Companion<br/>Gemini when configured"]
    end

    WEB --> AUTH
    WEB --> DB
    WEB --> STORAGE
    WEB --> EDGE
    WEB --> API

    AND <--> ROOM
    AND --> AUTH
    AND --> API

    API --> STORAGE
    API --> DB
    API --> QUEUE
    QUEUE --> WHISPER
    QUEUE --> PY
    PY --> DB
    API --> COMPANION
```

### Processing flow

1. **Capture:** the web client records video; the Android app records audio locally.
2. **Authenticated upload:** Android sends a bearer-token-authenticated multipart upload to `POST /api/recordings/upload`. The processor validates the Supabase user, stores the media in the `recordings` bucket, and creates a recording row.
3. **Transcription and signals:** the Python worker uses FFmpeg and faster-whisper. MediaPipe/OpenCV are used where video frames are available.
4. **Additional analysis:** the Python AI engine contains audio, video, semantic-text, and cross-signal fusion modules.
5. **Scoring and persistence:** the Node processor calculates and stores feedback in Supabase; clients retrieve the report and synchronize local state.
6. **Coaching:** the Companion uses Gemini when configured and retains a local-context fallback path.

The queue is enabled by configuration (`ENABLE_QUEUE=true` in the supplied Render worker descriptor). Local development and deployment must provide the matching backend environment.

### AI and analysis components

| Component | Current implementation |
|---|---|
| Speech-to-text | `faster-whisper` (CTranslate2), configured by `WHISPER_MODEL` and local model cache |
| Audio preparation | FFmpeg, 16 kHz mono extraction |
| Posture / visual signals | MediaPipe and OpenCV when a video stream is present |
| Voice analysis | Parselmouth (Praat), Librosa, NumPy |
| Semantic analysis | Sentence-Transformers |
| Cross-signal analysis | `backend/ai_engine/fusion.py` |
| API orchestration and score persistence | Node.js / Express, `backend/local-processor/` |
| Conversational companion | Gemini API when configured; fallback path otherwise |

Model inference runs in the processor environment (a local machine or configured worker service), not wholly inside the Android handset. Gemini is a cloud API when enabled.

## Technology stack

| Layer | Technologies |
|---|---|
| Web client | React 18, TypeScript, Vite 8, Tailwind CSS, shadcn/ui, React Router, TanStack Query |
| Android client | Kotlin 1.9.23, Jetpack Compose, Material 3, Hilt, Room, DataStore, WorkManager |
| Android networking and identity | Retrofit, OkHttp, Supabase Auth, Google Credential Manager, Android Keystore |
| Backend API | Node.js, Express 4, Supabase JavaScript client |
| AI processing | Python, faster-whisper, MediaPipe, OpenCV, Librosa, Parselmouth, Sentence-Transformers |
| Data and storage | Supabase PostgreSQL, Row Level Security, Supabase Storage, Edge Functions |
| Web hosting / worker descriptor | Vercel, Render |

For the Android build configuration, the current `android` branch uses Android Gradle Plugin 8.5.2, Java 17, `compileSdk 34`, `minSdk 24`, and `targetSdk 34`.

## Getting started

The web app and backend can be run from the repository root. The native Android app is developed from the `android` branch.

### 1. Clone and install JavaScript dependencies

```bash
git clone https://github.com/yashmagar01/The-Future-You.git
cd The-Future-You

npm install
npm install --prefix frontend
npm install --prefix backend/local-processor
```

### 2. Install Python dependencies

Use Python 3 and FFmpeg. Install the two processor requirement sets:

```bash
python -m pip install -r backend/local-processor/requirements.txt
python -m pip install -r backend/ai_engine/requirements.txt
```

The first model run may need to download model weights unless the required models are already cached. `WHISPER_OFFLINE=true` makes the Whisper loader fail explicitly when its configured model is not cached.

### 3. Configure local environment

Copy the example files:

```bash
cp frontend/.env.example frontend/.env
cp backend/local-processor/.env.example backend/local-processor/.env
```

Set the values required by the examples. In particular:

- Web client: `VITE_SUPABASE_URL`, `VITE_SUPABASE_PUBLISHABLE_KEY`, and `VITE_LOCAL_PROCESSOR_URL`.
- Processor: `SUPABASE_URL` and `SUPABASE_SERVICE_ROLE_KEY`.
- Optional Companion: `GEMINI_API_KEY`.
- Queue worker: set `ENABLE_QUEUE=true` when running the queue processor.

Keep real credentials in local environment files or your secret manager. Never commit service-role keys, access tokens, signing keys, or populated `local.properties`.

### 4. Run the web app and processor

Run these in separate terminals from the repository root:

```bash
npm run dev
```

```bash
npm run backend:dev
```

Default local URLs:

- Web app: `http://localhost:8080` (confirm the Vite config if you have changed the port).
- Processor API: `http://localhost:3001`.

### 5. Build and test the web app

```bash
npm run build
npm --prefix frontend run test -- --run
npm run lint
```

### 6. Build the Android app

Fetch and switch to the Android integration branch:

```bash
git fetch origin
git switch android
cd future-you-android

./gradlew testDebugUnitTest
./gradlew assembleDebug
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Android build values can be supplied through `local.properties` or environment variables. The Gradle configuration recognizes:

- `supabase.url` / `SUPABASE_URL`
- `supabase.anon.key` / `SUPABASE_ANON_KEY`
- `google.web.client.id` / `GOOGLE_WEB_CLIENT_ID`
- `emulator.api.base.url` / `EMULATOR_API_BASE_URL`
- `device.api.base.url` / `DEVICE_API_BASE_URL`
- `api.base.url` / `API_BASE_URL`

For the Android branch, run the canonical content and asset checks from the repository root:

```bash
npm run content:check
```

This validates the shared JSON schemas and references, runs the content regression tests, and checks that Android's packaged shared-content assets are synchronized.

## Verification status and known boundaries

The latest full Stage 2.1 acceptance report on the `android` branch is anchored at commit `6db21347ae7b02155ce1f58cd3a77db4f5ac8e4e`. It records:

- Android unit tests: **40 passed**.
- Web tests: **74 passed** across 9 files.
- Shared-content validation tests: **4 passed**.
- Android debug APK build and packaged content assets: **passed**.
- Instrumentation-test Kotlin compilation: **passed**.
- Physical-device QA: **pending** because no device or emulator was connected during that acceptance run.

The current Android branch head reviewed for this README is `b0ed0f5150dbf0398b3e8085fb6853cc806b7138`. That later commit adds server-derived Play XP, session deduplication, XP-event synchronization, and a Karaoke timer correction, along with tests and a database migration. The acceptance report above predates that commit; re-run the relevant backend, web, Android, and migration checks against the current head before treating the entire branch as freshly verified.

Scores are coaching signals, not clinical measurements or objective judgments of a person's worth. They are most useful as directional feedback across repeated sessions.

## Repository map

```text
The-Future-You/
├── frontend/                    # React web application
├── backend/
│   ├── local-processor/          # Express API, upload handling, worker queue, scoring
│   └── ai_engine/                # Python audio, video, text and fusion modules
├── supabase-organized/
│   └── supabase/
│       ├── functions/            # Supabase Edge Functions
│       └── migrations/           # Database schema history
├── future-you-android/           # Canonical native Android app (android branch)
├── android/                      # Legacy Android prototype; reference only
├── shared-content/               # Canonical Learn/Play contracts (android branch)
├── docs/
│   ├── architecture/             # Cross-platform architecture and acceptance reports
│   ├── android/reference/        # Android research and audit evidence
│   └── MEMORY_SYSTEM.md          # Memory-system design notes
├── DESIGN.md                     # Calm editorial product design direction
├── render.yaml                   # Background processor worker descriptor
└── README.md
```

### Useful engineering references

- [Cross-platform architecture](https://github.com/yashmagar01/The-Future-You/blob/android/docs/architecture/ARCHITECTURE.md)
- [Shared content contracts](https://github.com/yashmagar01/The-Future-You/blob/android/docs/architecture/CONTENT_CONTRACTS.md)
- [Stage 2.1 verification report](https://github.com/yashmagar01/The-Future-You/blob/android/docs/architecture/STAGE2_1_VERIFICATION_REPORT.md)
- [Stage 2.1 final acceptance report](https://github.com/yashmagar01/The-Future-You/blob/android/docs/architecture/STAGE2_1_FINAL_ACCEPTANCE_REPORT.md)
- [Android architecture baseline](https://github.com/yashmagar01/The-Future-You/blob/android/docs/android/reference/gate3/GATE3_CURRENT_ARCHITECTURE_BASELINE.md)

## Live demo

[the-future-you.vercel.app](https://the-future-you.vercel.app/)

## Security and privacy notes

- The Node API protects `/api` routes with Supabase bearer-token verification and checks that client-supplied user IDs match the authenticated user.
- Supabase Row Level Security remains a required data boundary; do not expose the service-role key to either client.
- Android stores recording files in app-private storage before upload. Uploaded media is sent to the configured processor and Supabase Storage for analysis.
- Review the repository's [privacy policy](https://github.com/yashmagar01/The-Future-You/blob/android/docs/policies/privacy-policy.html) for current retention and deletion language. Do not infer a retention guarantee from this README.

## License

No repository-level `LICENSE` file was present in the reviewed branch snapshots. Until a license is added, do not assume that the source is licensed for unrestricted reuse.
