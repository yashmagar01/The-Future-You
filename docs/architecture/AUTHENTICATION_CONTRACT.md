# Authentication & Security Contract (Stage 6)

> Authoritative authentication, session lifecycle, token storage, and client security boundary contract for *The Future You* across Website (`frontend/`), Native Android (`future-you-android/`), Backend (`backend/local-processor/`), and Supabase Auth (`lgfrnuzuyammbqxcqgyo`).
>
> Related docs: [ARCHITECTURE.md](./ARCHITECTURE.md), [SUPABASE_DATA_CONTRACT.md](./SUPABASE_DATA_CONTRACT.md), [SYNC_STRATEGY.md](./SYNC_STRATEGY.md).

---

## 1. Shared Identity Principle

Both Website and Native Android authenticate against the same Supabase project (`lgfrnuzuyammbqxcqgyo`), so the same person resolves to the identical `auth.users.id` UUID across platforms. All user-owned tables enforce `auth.uid() = user_id` under Row Level Security (RLS), and backend endpoints scope reads/writes strictly by `req.user.id` derived from a verified Bearer JWT.

---

## 2. Website Authentication (`frontend/`)

- **Single GoTrue client:** `frontend/src/integrations/supabase/client.ts` configured with `storage: localStorage`, `persistSession: true`, `autoRefreshToken: true`.
- **Single-client rule:** `frontend/src/lib/api.ts` re-exports `supabase` from `@/integrations/supabase/client` (Stage 5 fix), ensuring `AuthContext.tsx`, `api.ts`, `analytics.ts`, and `cloudProgress.ts` share one GoTrue instance with zero refresh/lock races.
- **Session & sign-out behavior:** `AuthContext.tsx` drives user state from Supabase Auth; Play/Learn pending queues and reward summary state isolate strictly by `userId`.
- **Secret boundary:** Only `VITE_SUPABASE_URL`, `VITE_SUPABASE_PUBLISHABLE_KEY`, `VITE_SUPABASE_PROJECT_ID`, `VITE_LOCAL_PROCESSOR_URL`, `VITE_APP_BASE_URL`, and public client config may exist in client builds. `SUPABASE_SERVICE_ROLE_KEY` must never be present in Vercel or client bundles.

---

## 3. Native Android Authentication (`future-you-android/`)

- **Google Sign-In:** Credential Manager (`GoogleCredentialSignInManager.kt`) retrieves a Google ID token using the Web Client ID.
- **Cryptographic nonce protection (`AuthNonce.kt`):**
  - Generates a fresh cryptographic raw nonce per sign-in attempt.
  - Passes the SHA-256 hashed nonce to Google Credential Manager.
  - Sends both the raw nonce and Google ID token to Supabase `/auth/v1/token?grant_type=id_token`.
  - Nonce validation is **never** disabled.
- **Encrypted local token storage (`AuthTokenCipher.kt`, `AuthSessionManager.kt`):**
  - Tokens stored in DataStore (`datastore/future_you_auth.preferences_pb`), encrypted with Android Keystore AES-GCM.
  - Legacy plaintext tokens are transparently migrated to AES-GCM on first read.
  - Keystore key invalidation/deletion triggers safe session clearing and `AuthExpiredException` (`AUTH_REQUIRED` state), never silent plaintext fallback.
- **Backup exclusion (Stage 6 fix):**
  - `res/xml/backup_rules.xml` explicitly excludes `file/datastore/future_you_auth.preferences_pb` (protects Android <= 11 Auto Backup).
  - `res/xml/data_extraction_rules.xml` explicitly excludes `file/datastore/future_you_auth.preferences_pb` from both `<cloud-backup>` and `<device-transfer>` (Keystore-bound ciphertexts cannot decrypt on a different device).
- **Network security:** Release builds use `app/src/main/res/xml/network_security_config.xml` (no cleartext HTTP). Debug cleartext config lives strictly under `app/src/debug/`.
- **Account switching & logout:** `logout()` calls Supabase sign-out and clears local auth tokens; `ProgressSyncRepository` scopes Room reads/writes, `conflictScores`, and `serverRewardSummary` by `userId` (`LOCAL_SCOPE` when signed out), and clears migrated `LOCAL_SCOPE` rows on sign-in.

---

## 4. Backend API Authentication (`backend/local-processor/`)

- `requireAuth` validates `Authorization: Bearer <jwt>` against Supabase Auth (`supabase.auth.getUser(token)`).
- `resolveUserId` rejects any request whose body `userId` disagrees with `req.user.id` with HTTP `403`.
- Backend holds `SUPABASE_SERVICE_ROLE_KEY` exclusively server-side to invoke `public.submit_play_score` and manage recording worker leases.
- Error responses sanitize internal details and never expose stack traces or secret values.

---

## 5. Verification Status

- `PhaseARuntimeAcceptanceTest.androidKeyStorePersistsKeyMigratesPlaintextAndHandlesInvalidatedKey` — **PASS** on physical device `CPH2751` (Android 17 / API 37).
- `PhaseARuntimeAcceptanceTest.workManagerSchedulesUniqueWorkWithConnectedConstraintAndDeduplicates` — **PASS** on `CPH2751`.
- `PhaseARuntimeAcceptanceTest.audioRecorderManagerEnforcesOwnershipAndReleasesOnStopAndCancel` — **PASS** on `CPH2751` (after guarding redundant `uiAutomation.grantRuntimePermission` when `RECORD_AUDIO` is already granted).
- `AuthNonceTest` & `AuthSessionManagerTest` — verified via `testDebugUnitTest`.
- **Requires operator verification (external):** Google Cloud Console OAuth SHA-1 allowlist for release Play Signing key and live backend host `SUPABASE_SERVICE_ROLE_KEY` presence.
