-- Additive, backward-compatible integrity hardening for play_scores and server-side session deduplication.
-- Preserves all existing rows and policies; backend gracefully falls back if this migration is not yet applied.
-- Created: 2026-12-18

ALTER TABLE public.play_scores
  ADD COLUMN IF NOT EXISTS score_verified boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS xp_verified boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS last_session_id text;

COMMENT ON COLUMN public.play_scores.score_verified IS 'True only when score was independently computed/verified server-side.';
COMMENT ON COLUMN public.play_scores.xp_verified IS 'True only when XP award was independently verified server-side.';
COMMENT ON COLUMN public.play_scores.last_session_id IS 'Most recent client sessionId accepted for this best-score row.';

CREATE TABLE IF NOT EXISTS public.play_score_sessions (
  user_id uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  session_id text NOT NULL,
  level_id text NOT NULL,
  score int NOT NULL CHECK (score >= 0 AND score <= 100),
  reward_xp int NOT NULL DEFAULT 0 CHECK (reward_xp >= 0),
  score_verified boolean NOT NULL DEFAULT false,
  xp_verified boolean NOT NULL DEFAULT false,
  created_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (user_id, session_id)
);

CREATE INDEX IF NOT EXISTS idx_play_score_sessions_user_level
  ON public.play_score_sessions (user_id, level_id, created_at DESC);

ALTER TABLE public.play_score_sessions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users can view own play score sessions" ON public.play_score_sessions;
CREATE POLICY "Users can view own play score sessions"
  ON public.play_score_sessions FOR SELECT
  USING (auth.uid() = user_id);

-- Only trusted server credentials (service_role) may write session claims.
GRANT SELECT ON TABLE public.play_score_sessions TO authenticated;
GRANT ALL ON TABLE public.play_score_sessions TO service_role;
