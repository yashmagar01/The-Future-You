-- Remote dashboard migration recorded in supabase_migrations (2026-09-25)
ALTER TABLE public.feedback ADD COLUMN IF NOT EXISTS advanced_metrics JSONB;
