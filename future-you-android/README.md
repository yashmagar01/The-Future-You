# The Future You — Native Android

Kotlin + Jetpack Compose app using Room (`version = 4`, shared production builder with explicit `1 -> 2 -> 3 -> 4` migrations and no destructive fallback), Hilt, WorkManager, and Keystore-backed token storage. It shares Supabase identity, progress tables, and canonical content with the web app.

## Stack and Structure

- `presentation/` — Compose screens and ViewModels for home, recording, analysis, companion, Learn, Play, progress, profile, onboarding, auth, and the design system/theme.
- `domain/` — models, repository interfaces, use cases, and utilities (e.g. scoring/streak calculations).
- `data/` — Room database/entities/DAOs, remote Supabase/Retrofit APIs (`SupabaseProgressApi`, `AuthSessionManager`), repositories (`ProgressSyncRepository`, `ProgressMerger`), DataStore preferences, and `sharedcontent/SharedContentAdapter`.
- `di/` — Hilt modules.
- Supported capabilities: Google Credential Manager sign-in with nonce verification, encrypted session storage, offline-first Learn/Play, recording upload and progress sync via WorkManager. Android Learn uses the rich course from `course-blocks.json`; the legacy `lessons.json` catalog remains packaged for existing lesson IDs and progress compatibility.

## Build and Configuration

Requirements: JDK 17 and an Android SDK. Do not commit `local.properties` or signing credentials.

Build-time properties are read from Gradle project properties (`-P...`), `local.properties`, environment variables, then defaults (`app/build.gradle.kts`):

| Property | Environment variable | Default | Purpose |
|---|---|---|---|
| `supabase.url` | `SUPABASE_URL` | empty | Supabase project URL for auth/progress sync |
| `supabase.anon.key` | `SUPABASE_ANON_KEY` | empty | Public/anon key; never a service-role key |
| `google.web.client.id` | `GOOGLE_WEB_CLIENT_ID` | empty | Google OAuth web client ID for sign-in |
| `api.base.url` | `API_BASE_URL` | emulator URL | Debug default API base URL |
| `emulator.api.base.url` | `EMULATOR_API_BASE_URL` | `http://10.0.2.2:3001/` | Debug "Emulator" endpoint mode |
| `device.api.base.url` | `DEVICE_API_BASE_URL` | `http://127.0.0.1:3001/` | Debug "Device" endpoint mode |
| `release.api.base.url` | `RELEASE_API_BASE_URL` | `https://api.thefutureyou.app/` | Release API base URL |

The emulator reaches the host backend at `http://10.0.2.2:3001/`. For USB devices, use `adb reverse tcp:3001 tcp:3001` with the default `http://127.0.0.1:3001/`; debug cleartext HTTP is only permitted for `10.0.2.2`, `127.0.0.1`, and `localhost`, so a LAN target needs an HTTPS URL (and backend `HOST=0.0.0.0` plus firewall access). Release signing uses `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` environment variables; the release OAuth SHA-1 allowlist is configured in Google Cloud Console by the operator. See [docs/development/SETUP.md](../docs/development/SETUP.md) for the full setup steps.

```bash
cd future-you-android
./gradlew assembleDebug                      # Windows: .\gradlew.bat assembleDebug
./gradlew testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin --console=plain
```

## Shared Content

Offline catalogs are packaged from the repository root canonical source into `app/src/main/assets/shared-content/`:

- `version.json`
- `learn/lessons.json` (18 lessons, preserved 7-card contract)
- `learn/course-blocks.json` (18 rich course lessons used by Android Learn)
- `play/levels.json` (18 levels, 35 badges)
- `scoring/play-scoring.json`
- `scoring/progression.json`

Edit these only under root `shared-content/` and sync them with:

```bash
node shared-content/scripts/validate.mjs
node shared-content/scripts/sync-android-assets.mjs
node shared-content/scripts/sync-android-assets.mjs --check
```

Both Learn catalogs are sourced from root `shared-content/` and synchronized to Android assets with the script above. Do not edit the generated Android assets directly.

## Offline and Account Safety Rules

- Never add `.fallbackToDestructiveMigration()` to Room; the Hilt production provider uses `FutureYouDatabase.getInstance` / `ALL_MIGRATIONS` so every builder shares the complete migration chain and unsupported versions fail instead of wiping data.
- Exclude `datastore/future_you_auth.preferences_pb` from backup/transfer rules.
- On sign-in, merge `LOCAL_SCOPE` rows into the Supabase UUID and clear migrated `LOCAL_SCOPE` rows so accounts stay isolated.
- Never trust client-supplied XP as authoritative; scoring sync uses `sessionId` idempotency and quarantines permanent `409` conflicts.
- Release network config disallows cleartext HTTP; debug cleartext config stays under `app/src/debug/`.

## Tests

- Unit tests (`app/src/test`) cover shared-content loading, Room migration SQL and production Hilt builder migration-chain guards, progress merging/sync/timestamps, auth nonce/session, and Play scoring. 12 test classes are configured to run on the JVM.
- Instrumentation tests (`app/src/androidTest`) cover Keystore migration, WorkManager scheduling, recording ownership, Room v3 -> v4 data preservation, and unsupported future-version fail-safe behavior; CI compiles them with `compileDebugAndroidTestKotlin` but does not run them on a device.

## Related Docs

- [Root README](../README.md)
- [Architecture](../docs/architecture/ARCHITECTURE.md) · [Authentication contract](../docs/architecture/AUTHENTICATION_CONTRACT.md) · [Sync strategy](../docs/architecture/SYNC_STRATEGY.md) · [Scoring contract](../docs/architecture/SCORING_AND_PROGRESSION_CONTRACT.md)
- [Setup](../docs/development/SETUP.md) · [Testing](../docs/development/TESTING.md)
