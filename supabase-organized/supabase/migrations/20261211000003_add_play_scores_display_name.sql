-- Persist safe leaderboard display labels in Supabase play_scores so leaderboards survive restarts
-- Note: backend enforces authentication and strips email addresses from display names.
-- Created: 2026-12-11

ALTER TABLE public.play_scores
  ADD COLUMN IF NOT EXISTS display_name TEXT;

COMMENT ON COLUMN public.play_scores.display_name IS 'Optional public display label for Play level leaderboards (no emails/PII)';
