-- Shared Learn & Play user progress tables (cross-device sync with owner-only RLS)
-- Reuses auth.users(id) and public.handle_updated_at() from 001_initial_schema.sql.
-- Keeps existing public.play_scores intact for backend-validated leaderboards.
-- Created: 2026-12-18

CREATE TABLE IF NOT EXISTS public.learn_progress (
  user_id uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  lesson_id text NOT NULL,
  done boolean NOT NULL DEFAULT false,
  stars int NOT NULL DEFAULT 0 CHECK (stars >= 0 AND stars <= 3),
  xp int NOT NULL DEFAULT 0 CHECK (xp >= 0),
  current_card_index int NOT NULL DEFAULT 0 CHECK (current_card_index >= 0),
  completed_at timestamptz,
  updated_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (user_id, lesson_id)
);

CREATE INDEX IF NOT EXISTS idx_learn_progress_user_updated
  ON public.learn_progress (user_id, updated_at DESC);

ALTER TABLE public.learn_progress ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users can view own learn progress" ON public.learn_progress;
CREATE POLICY "Users can view own learn progress"
  ON public.learn_progress FOR SELECT
  USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can insert own learn progress" ON public.learn_progress;
CREATE POLICY "Users can insert own learn progress"
  ON public.learn_progress FOR INSERT
  WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can update own learn progress" ON public.learn_progress;
CREATE POLICY "Users can update own learn progress"
  ON public.learn_progress FOR UPDATE
  USING (auth.uid() = user_id)
  WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can delete own learn progress" ON public.learn_progress;
CREATE POLICY "Users can delete own learn progress"
  ON public.learn_progress FOR DELETE
  USING (auth.uid() = user_id);

CREATE TABLE IF NOT EXISTS public.play_level_progress (
  user_id uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  level_id text NOT NULL,
  best_score int NOT NULL DEFAULT 0 CHECK (best_score >= 0 AND best_score <= 100),
  stars int NOT NULL DEFAULT 0 CHECK (stars >= 0 AND stars <= 3),
  attempts int NOT NULL DEFAULT 0 CHECK (attempts >= 0),
  status text NOT NULL DEFAULT 'available' CHECK (status IN ('locked', 'available', 'completed')),
  completed_at timestamptz,
  updated_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (user_id, level_id)
);

CREATE INDEX IF NOT EXISTS idx_play_level_progress_user_status
  ON public.play_level_progress (user_id, status);

ALTER TABLE public.play_level_progress ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users can view own play level progress" ON public.play_level_progress;
CREATE POLICY "Users can view own play level progress"
  ON public.play_level_progress FOR SELECT
  USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can insert own play level progress" ON public.play_level_progress;
CREATE POLICY "Users can insert own play level progress"
  ON public.play_level_progress FOR INSERT
  WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can update own play level progress" ON public.play_level_progress;
CREATE POLICY "Users can update own play level progress"
  ON public.play_level_progress FOR UPDATE
  USING (auth.uid() = user_id)
  WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can delete own play level progress" ON public.play_level_progress;
CREATE POLICY "Users can delete own play level progress"
  ON public.play_level_progress FOR DELETE
  USING (auth.uid() = user_id);

CREATE TABLE IF NOT EXISTS public.play_user_state (
  user_id uuid PRIMARY KEY REFERENCES auth.users (id) ON DELETE CASCADE,
  xp int NOT NULL DEFAULT 0 CHECK (xp >= 0),
  legacy_base_xp int NOT NULL DEFAULT 0 CHECK (legacy_base_xp >= 0),
  xp_events jsonb NOT NULL DEFAULT '{}'::jsonb,
  badges jsonb NOT NULL DEFAULT '[]'::jsonb,
  badge_dates jsonb NOT NULL DEFAULT '{}'::jsonb,
  streak int NOT NULL DEFAULT 0 CHECK (streak >= 0),
  longest_streak int NOT NULL DEFAULT 0 CHECK (longest_streak >= 0),
  last_active_date text,
  claimed_sessions jsonb NOT NULL DEFAULT '[]'::jsonb,
  updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.play_user_state ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users can view own play user state" ON public.play_user_state;
CREATE POLICY "Users can view own play user state"
  ON public.play_user_state FOR SELECT
  USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can insert own play user state" ON public.play_user_state;
CREATE POLICY "Users can insert own play user state"
  ON public.play_user_state FOR INSERT
  WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can update own play user state" ON public.play_user_state;
CREATE POLICY "Users can update own play user state"
  ON public.play_user_state FOR UPDATE
  USING (auth.uid() = user_id)
  WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can delete own play user state" ON public.play_user_state;
CREATE POLICY "Users can delete own play user state"
  ON public.play_user_state FOR DELETE
  USING (auth.uid() = user_id);

-- Table-level DML privileges (matches 20261211000005_grant_table_privileges.sql)
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE
  public.learn_progress,
  public.play_level_progress,
  public.play_user_state
TO authenticated, service_role;

-- Keep updated_at current on updates
DROP TRIGGER IF EXISTS set_updated_at_learn_progress ON public.learn_progress;
CREATE TRIGGER set_updated_at_learn_progress
  BEFORE UPDATE ON public.learn_progress
  FOR EACH ROW EXECUTE FUNCTION public.handle_updated_at();

DROP TRIGGER IF EXISTS set_updated_at_play_level_progress ON public.play_level_progress;
CREATE TRIGGER set_updated_at_play_level_progress
  BEFORE UPDATE ON public.play_level_progress
  FOR EACH ROW EXECUTE FUNCTION public.handle_updated_at();

DROP TRIGGER IF EXISTS set_updated_at_play_user_state ON public.play_user_state;
CREATE TRIGGER set_updated_at_play_user_state
  BEFORE UPDATE ON public.play_user_state
  FOR EACH ROW EXECUTE FUNCTION public.handle_updated_at();
