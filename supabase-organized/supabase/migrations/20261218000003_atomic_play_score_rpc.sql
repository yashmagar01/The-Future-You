-- Atomic database-level play score submission, session claim, and tamper-resistant server reward ledger.
-- Ensures session claim and score/reward persistence commit or roll back together across multiple backend instances.
-- Existing public.play_user_state remains client-writable (owner-only RLS) for offline sync, while
-- public.server_reward_ledger is strictly service_role-writable so clients cannot forge server-derived rewards.
-- Created: 2026-12-18

CREATE TABLE IF NOT EXISTS public.server_reward_ledger (
  user_id uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  session_id text NOT NULL,
  source text NOT NULL DEFAULT 'play_score_canonical',
  level_id text NOT NULL,
  reward_xp int NOT NULL DEFAULT 0 CHECK (reward_xp >= 0),
  verified boolean NOT NULL DEFAULT false,
  created_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (user_id, session_id)
);

CREATE INDEX IF NOT EXISTS idx_server_reward_ledger_user_level
  ON public.server_reward_ledger (user_id, level_id, created_at DESC);

ALTER TABLE public.server_reward_ledger ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users can view own server reward ledger" ON public.server_reward_ledger;
CREATE POLICY "Users can view own server reward ledger"
  ON public.server_reward_ledger FOR SELECT
  USING (auth.uid() = user_id);

-- Only trusted server credentials (service_role) may insert/update/delete server reward ledger entries.
REVOKE INSERT, UPDATE, DELETE ON TABLE public.server_reward_ledger FROM anon, authenticated;
GRANT SELECT ON TABLE public.server_reward_ledger TO authenticated;
GRANT ALL ON TABLE public.server_reward_ledger TO service_role;

CREATE OR REPLACE FUNCTION public.submit_play_score(
  p_user_id uuid,
  p_level_id text,
  p_level_number int,
  p_score int,
  p_stars int,
  p_unlock_threshold int,
  p_base_reward int,
  p_star_mult numeric,
  p_score_mult numeric,
  p_session_id text,
  p_display_name text DEFAULT NULL
)
RETURNS TABLE (
  already_claimed boolean,
  reward_xp int,
  score numeric,
  stars int,
  xp int,
  display_name text,
  score_verified boolean,
  xp_verified boolean,
  recorded_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
  v_now timestamptz := now();
  v_existing public.play_scores%ROWTYPE;
  v_has_existing boolean := false;
  v_prev_score numeric := -1;
  v_prev_stars int := 0;
  v_prev_xp int := 0;
  v_prev_cleared boolean := false;
  v_cleared boolean := p_score >= p_unlock_threshold;
  v_reward_xp int := 0;
  v_next_xp int := 0;
  v_next_stars int := p_stars;
  v_clean_name text := NULLIF(btrim(COALESCE(p_display_name, '')), '');
  v_clean_session text := NULLIF(btrim(COALESCE(p_session_id, '')), '');
BEGIN
  IF p_user_id IS NULL THEN
    RAISE EXCEPTION 'p_user_id is required';
  END IF;
  IF p_level_id IS NULL OR btrim(p_level_id) = '' THEN
    RAISE EXCEPTION 'p_level_id is required';
  END IF;
  IF p_level_number IS NULL OR p_level_number < 1 THEN
    RAISE EXCEPTION 'p_level_number must be >= 1';
  END IF;
  IF p_score IS NULL OR p_score < 0 OR p_score > 100 THEN
    RAISE EXCEPTION 'p_score must be between 0 and 100';
  END IF;
  IF p_stars IS NULL OR p_stars < 0 OR p_stars > 3 THEN
    RAISE EXCEPTION 'p_stars must be between 0 and 3';
  END IF;
  IF p_unlock_threshold IS NULL OR p_unlock_threshold < 0 OR p_unlock_threshold > 100 THEN
    RAISE EXCEPTION 'p_unlock_threshold must be between 0 and 100';
  END IF;
  IF p_base_reward IS NULL OR p_base_reward < 0 THEN
    RAISE EXCEPTION 'p_base_reward must be >= 0';
  END IF;
  IF p_star_mult IS NULL OR p_star_mult < 0 OR p_score_mult IS NULL OR p_score_mult < 0 THEN
    RAISE EXCEPTION 'multipliers must be >= 0';
  END IF;
  IF v_clean_session IS NULL OR char_length(v_clean_session) > 128 THEN
    RAISE EXCEPTION 'p_session_id must be a non-empty string up to 128 characters';
  END IF;

  -- Deterministic lock order prevents deadlocks and closes cross-level same-session races across all instances.
  PERFORM pg_advisory_xact_lock(hashtextextended(p_user_id::text || ':session:' || v_clean_session, 0));
  PERFORM pg_advisory_xact_lock(hashtextextended(p_user_id::text || ':level:' || p_level_id, 0));

  SELECT *
    INTO v_existing
    FROM public.play_scores ps
   WHERE ps.user_id = p_user_id
     AND ps.level_id = p_level_id
   ORDER BY ps.score DESC, ps.updated_at DESC
   LIMIT 1
   FOR UPDATE;
  v_has_existing := FOUND;

  -- Return original state without mutating rows or awarding XP if this session was already committed.
  IF EXISTS (
    SELECT 1
      FROM public.play_score_sessions s
     WHERE s.user_id = p_user_id
       AND s.session_id = v_clean_session
  ) THEN
    RETURN QUERY
    SELECT
      true,
      0,
      COALESCE(v_existing.score, 0::numeric),
      COALESCE(v_existing.stars, 0),
      COALESCE(v_existing.xp, 0),
      v_existing.display_name,
      COALESCE(v_existing.score_verified, false),
      COALESCE(v_existing.xp_verified, false),
      COALESCE(v_existing.updated_at, v_existing.created_at, v_now);
    RETURN;
  END IF;

  IF v_has_existing THEN
    v_prev_score := COALESCE(v_existing.score, 0);
    v_prev_stars := COALESCE(v_existing.stars, 0);
    v_prev_xp := GREATEST(0, COALESCE(v_existing.xp, 0));
    v_prev_cleared := v_prev_score >= p_unlock_threshold;
  END IF;

  IF NOT v_has_existing THEN
    v_reward_xp := CASE WHEN v_cleared THEN GREATEST(0, p_base_reward) ELSE 0 END;
    v_next_xp := v_reward_xp;
    INSERT INTO public.play_scores (
      user_id, level_id, level_number, score, stars, xp,
      display_name, score_verified, xp_verified, last_session_id,
      created_at, updated_at
    )
    VALUES (
      p_user_id, p_level_id, p_level_number, p_score, p_stars, v_next_xp,
      v_clean_name, false, false, v_clean_session,
      v_now, v_now
    )
    RETURNING * INTO v_existing;
  ELSIF p_score > v_prev_score THEN
    v_next_stars := GREATEST(v_prev_stars, p_stars);
    IF v_cleared THEN
      IF NOT v_prev_cleared THEN
        v_reward_xp := GREATEST(0, p_base_reward);
      ELSIF v_next_stars > v_prev_stars THEN
        v_reward_xp := GREATEST(0, ROUND(GREATEST(0, p_base_reward) * p_star_mult * (v_next_stars - v_prev_stars))::int);
      ELSE
        v_reward_xp := GREATEST(0, ROUND(GREATEST(0, p_base_reward) * p_score_mult)::int);
      END IF;
    ELSE
      v_reward_xp := 0;
    END IF;
    v_next_xp := v_prev_xp + v_reward_xp;

    UPDATE public.play_scores ps
       SET level_number = p_level_number,
           score = p_score,
           stars = v_next_stars,
           xp = v_next_xp,
           display_name = COALESCE(v_clean_name, ps.display_name),
           score_verified = false,
           xp_verified = false,
           last_session_id = COALESCE(v_clean_session, ps.last_session_id),
           updated_at = v_now
     WHERE ps.id = v_existing.id
     RETURNING * INTO v_existing;
  ELSIF v_clean_name IS NOT NULL AND v_clean_name IS DISTINCT FROM v_existing.display_name THEN
    UPDATE public.play_scores ps
       SET display_name = v_clean_name,
           updated_at = v_now
     WHERE ps.id = v_existing.id
     RETURNING * INTO v_existing;
  END IF;

  -- Claim the session and record the server-derived reward strictly inside the same transaction.
  -- If any write above or below fails, PostgreSQL rolls back all changes together.
  INSERT INTO public.play_score_sessions (
    user_id, session_id, level_id, score, reward_xp,
    score_verified, xp_verified, created_at
  )
  VALUES (
    p_user_id, v_clean_session, p_level_id, p_score, v_reward_xp,
    false, false, v_now
  );

  INSERT INTO public.server_reward_ledger (
    user_id, session_id, source, level_id, reward_xp, verified, created_at
  )
  VALUES (
    p_user_id, v_clean_session, 'play_score_canonical', p_level_id, v_reward_xp, false, v_now
  );

  RETURN QUERY
  SELECT
    false,
    v_reward_xp,
    v_existing.score,
    v_existing.stars,
    v_existing.xp,
    v_existing.display_name,
    COALESCE(v_existing.score_verified, false),
    COALESCE(v_existing.xp_verified, false),
    COALESCE(v_existing.updated_at, v_existing.created_at, v_now);
END;
$$;

REVOKE ALL ON FUNCTION public.submit_play_score(
  uuid, text, int, int, int, int, int, numeric, numeric, text, text
) FROM PUBLIC, anon, authenticated;

GRANT EXECUTE ON FUNCTION public.submit_play_score(
  uuid, text, int, int, int, int, int, numeric, numeric, text, text
) TO service_role;
