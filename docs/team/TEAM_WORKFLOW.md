# Team Workflow & Branch Governance (Stage 7)

> Safe collaboration workflow for *The Future You* across Website (`frontend/`), Native Android (`future-you-android/`), Shared Content (`shared-content/`), Backend (`backend/`), and Supabase (`supabase-organized/`).

---

## 1. Branch Topology (Current)

- **`main`**: Production website/backend branch (`origin/main` at `8f540f0f01038e3beab8ab5986dbd12d42068fa6`). Deployed to Vercel Production (`the-future-you.vercel.app`). **Do not merge directly or force-push.**
- **`android`**: Active cross-platform integration & native Android branch (`origin/android`). Contains Stages 0–9 architectural alignment, `shared-content/`, Stage 3 backend/DB migrations, and native Android client.
- **Historical note (`71dd413e`):** Commit `71dd413e` previously incorporated `origin/main` contents as a single-parent commit without recording a second merge parent. A naive `git merge main` or `git rebase main` will trigger false conflicts back to `5d705db`. Always perform future `android` -> `main` integration via a reviewed PR on a dedicated temporary integration branch (`git diff origin/main...origin/android` review first), never by force-pushing or rewriting history.

---

## 2. Canonical Editing Rules

1. **Shared curriculum/scoring changes:** Edit only under `shared-content/`, bump `version.json`, run `node shared-content/scripts/validate.mjs` and `node shared-content/scripts/sync-android-assets.mjs`, and commit both `shared-content/` and `future-you-android/app/src/main/assets/shared-content/` together.
2. **Database changes:** Add timestamped migrations only under `supabase-organized/supabase/migrations/`. Never use `supabase-organized/migrations/`. Never run production `db push` without explicit approval.
3. **Production cutover order:** Always apply backward-compatible DB migrations **before** deploying Stage 3 `backend/local-processor`, and promote the Stage 3 `frontend/` build immediately alongside the backend release (legacy `main` clients omit `sessionId` and would receive HTTP `400`).
4. **Secrets:** Never commit `.env*`, service-role keys, signing keystores, or OAuth secrets. Report secret presence/absence only.

---

## 3. Recommended GitHub Settings (Manual — Not Verified Enabled)

Configure manually in GitHub repository settings (cannot be asserted enabled from repo files alone):
- Enable branch protection on `main` requiring PR review and green CI checks (`shared-content`, `frontend`, `backend`, `android`).
- Disable force pushes and branch deletion on `main` and `android`.
- Review Vercel Preview deployment rules (currently `android` pushes trigger Preview deployments that show `Blocked` on unverified commit keys).

---

## 4. Supported vs Retired Dockerfiles
- **Supported (build from repo root):**
  - `Dockerfile.worker` — Render background worker (`render.yaml`, `backend/docker-compose.yml`), Node `22-slim`, `pnpm install --prod --frozen-lockfile`, copies `shared-content/` to `/shared-content/` and `ai_engine/` to `/ai_engine/`.
  - `backend/Dockerfile` — Combined Node `22` + Python `3.10` API container, `pnpm install --prod --frozen-lockfile`, copies `shared-content/`.
- **Retired (fail-fast `FROM scratch`):**
  - `backend/Dockerfile.hf` — Retired Node `18` / `backend/` context configuration.
  - `backend/local-processor/Dockerfile` — Retired Node `20` / invalid `COPY ../ai_engine` configuration.

---

## 5. Known Contributors (from Git History)
- `@yashmagar01`
- `@renukaSandbhor01`
- `@anjalikhonde`
- `@shamdadge2`
