-- Canonical Consolidation Migration: Feedback Columns, Worker Leases & Legacy Cron Retirement
-- Created: 2026-12-11
-- Reconciles supabase-organized/migrations/ drift into supabase/migrations/ (canonical CLI history)

-- =====================================================
-- 1. Reconcile profiles columns
-- =====================================================
ALTER TABLE public.profiles
  ADD COLUMN IF NOT EXISTS onboarding_data JSONB DEFAULT '{}'::jsonb,
  ADD COLUMN IF NOT EXISTS beta_consent BOOLEAN DEFAULT false;

-- =====================================================
-- 2. Reconcile feedback columns used by Node/Python worker & frontend
-- =====================================================
ALTER TABLE public.feedback
  ADD COLUMN IF NOT EXISTS energy_score INTEGER DEFAULT 0 CHECK (energy_score >= 0 AND energy_score <= 100),
  ADD COLUMN IF NOT EXISTS stutter_count INTEGER DEFAULT 0,
  ADD COLUMN IF NOT EXISTS structure_score INTEGER CHECK (structure_score >= 0 AND structure_score <= 100),
  ADD COLUMN IF NOT EXISTS advanced_metrics JSONB;

COMMENT ON COLUMN public.feedback.energy_score IS 'Vocal energy/volume dynamics score (0-100) from normalized audio RMS';
COMMENT ON COLUMN public.feedback.stutter_count IS 'Count of detected disfluencies/stutters';
COMMENT ON COLUMN public.feedback.structure_score IS 'Thought coherence score (0-100), NULL when unavailable';
COMMENT ON COLUMN public.feedback.advanced_metrics IS 'Phase 2 multimodal analytics: {vocal, kinematic, coherence, fusion}';

CREATE INDEX IF NOT EXISTS idx_feedback_advanced_metrics
  ON public.feedback USING GIN (advanced_metrics);

-- =====================================================
-- 3. Add worker lease & retention tracking columns on recordings
-- =====================================================
ALTER TABLE public.recordings
  ADD COLUMN IF NOT EXISTS processing_worker_id TEXT,
  ADD COLUMN IF NOT EXISTS processing_started_at TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS processing_lease_until TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS source_deleted_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_recordings_status_created_at
  ON public.recordings (status, created_at);

CREATE INDEX IF NOT EXISTS idx_recordings_lease_until
  ON public.recordings (processing_lease_until)
  WHERE status = 'processing';

COMMENT ON COLUMN public.recordings.processing_worker_id IS 'Identifier of the worker instance holding the processing lease';
COMMENT ON COLUMN public.recordings.processing_lease_until IS 'Lease expiration timestamp for stale-job recovery';
COMMENT ON COLUMN public.recordings.source_deleted_at IS 'Timestamp when the raw video object was removed from private Storage per retention policy';

-- =====================================================
-- 4. Retire legacy pg_cron job calling deprecated process-recordings Edge Function
-- =====================================================
DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'pg_cron') THEN
    PERFORM cron.unschedule('process-recordings-worker')
    WHERE EXISTS (
      SELECT 1 FROM cron.job WHERE jobname = 'process-recordings-worker'
    );
  END IF;
EXCEPTION WHEN OTHERS THEN
  RAISE NOTICE 'Skipping legacy cron cleanup: %', SQLERRM;
END $$;
