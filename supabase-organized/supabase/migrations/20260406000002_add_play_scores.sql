-- Play Mode Scorecards (community leaderboard support)
-- Stores best score attempts per user per play level so the leaderboard
-- can rank players after each level is cleared.

CREATE TABLE IF NOT EXISTS public.play_scores (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  level_id text NOT NULL,
  level_number int NOT NULL DEFAULT 0,
  score numeric NOT NULL DEFAULT 0,
  stars int NOT NULL DEFAULT 0,
  xp int NOT NULL DEFAULT 0,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_play_scores_user_level
  ON public.play_scores (user_id, level_id, created_at);

CREATE INDEX IF NOT EXISTS idx_play_scores_level_score
  ON public.play_scores (level_id, score DESC);

ALTER TABLE public.play_scores ENABLE ROW LEVEL SECURITY;

-- Users can insert their own play scores (PostgreSQL lacks CREATE POLICY IF NOT EXISTS)
DROP POLICY IF EXISTS "Users can insert own play scores" ON public.play_scores;
CREATE POLICY "Users can insert own play scores"
  ON public.play_scores FOR INSERT WITH CHECK (auth.uid() = user_id);

-- Users can view their own play scores
DROP POLICY IF EXISTS "Users can view own play scores" ON public.play_scores;
CREATE POLICY "Users can view own play scores"
  ON public.play_scores FOR SELECT USING (auth.uid() = user_id);
