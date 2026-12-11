-- Remote dashboard migration recorded in supabase_migrations (2026-09-25)
ALTER TABLE public.feedback
ADD COLUMN IF NOT EXISTS overall_score FLOAT,
ADD COLUMN IF NOT EXISTS clarity_score FLOAT,
ADD COLUMN IF NOT EXISTS pace_score FLOAT,
ADD COLUMN IF NOT EXISTS tone_score FLOAT,
ADD COLUMN IF NOT EXISTS confidence_score FLOAT,
ADD COLUMN IF NOT EXISTS filler_words_count INT,
ADD COLUMN IF NOT EXISTS stutter_count INT,
ADD COLUMN IF NOT EXISTS strengths JSONB,
ADD COLUMN IF NOT EXISTS improvements JSONB,
ADD COLUMN IF NOT EXISTS key_insights JSONB;
