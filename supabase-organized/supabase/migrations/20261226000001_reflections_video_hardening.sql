-- Reflections Video Upload, Queue Reliability, RLS & Atomic Completion Hardening
-- Created: 2026-12-26
--
-- Status: AUTHORED ONLY — NO production migration or deployment has been executed.
--
-- Reason:
--   1. Add idempotency, MIME tracking, retry/dead-letter counters, failure codes, and
--      analysis version metadata to public.recordings.
--   2. Allow 'pending_upload' status for direct signed-upload preparation without
--      exposing unvalidated objects to the background worker queue.
--   3. Prevent authenticated clients from mutating server-managed columns on
--      public.recordings (status, worker leases, attempts, failure codes, analysis_version,
--      video_url, etc.) or inserting spoofed recording paths/statuses.
--   4. Fix public.recordings_queue privacy exposure (recreate with security_invoker = true,
--      correct priority ordering, restrict SELECT to service_role).
--   5. Restrict public.transcripts writes strictly to service_role (verified AI pipeline).
--   6. Provide atomic public.complete_recording_analysis(...) RPC to commit feedback and
--      completed status together under worker-lease ownership in one transaction.
--   7. Align storage.buckets 'recordings' size limit (50 MiB) and allowed MIME types.
--
-- Backward-compatibility impact on frontend/:
--   - frontend/src/pages/Record.tsx uploads directly to '<auth.uid()>/<ts>.webm' in the
--     'recordings' bucket and inserts status='uploaded'. Both remain explicitly allowed.
--   - frontend/src/hooks/useRecordings.ts reads recordings/feedback and deletes own rows;
--     updates to title, description, and notified remain allowed for authenticated owners.
--   - All new columns on public.recordings are nullable or carry safe defaults.
--
-- Rollback plan:
--   1. DROP FUNCTION IF EXISTS public.complete_recording_analysis(uuid, text, jsonb, text);
--   2. DROP TRIGGER IF EXISTS enforce_recordings_authenticated_update_trigger ON public.recordings;
--   3. DROP FUNCTION IF EXISTS public.enforce_recordings_authenticated_update();
--   4. Restore previous RLS policies on public.recordings and public.transcripts if needed.
--   5. DROP INDEX IF EXISTS public.idx_recordings_user_client_id;
--   6. Restore recordings_status_check to ('uploaded', 'processing', 'completed', 'failed')
--      after migrating any 'pending_upload' rows.
--   7. Optionally drop the added columns if reverting completely.

-- =====================================================
-- 1. Extend public.recordings with hardening columns
-- =====================================================
ALTER TABLE public.recordings
  ADD COLUMN IF NOT EXISTS client_recording_id TEXT,
  ADD COLUMN IF NOT EXISTS media_mime_type TEXT,
  ADD COLUMN IF NOT EXISTS processing_attempts INTEGER NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS max_processing_attempts INTEGER NOT NULL DEFAULT 3,
  ADD COLUMN IF NOT EXISTS failure_code TEXT,
  ADD COLUMN IF NOT EXISTS analysis_version TEXT;

COMMENT ON COLUMN public.recordings.client_recording_id IS 'Optional client-supplied idempotency key scoped per user_id';
COMMENT ON COLUMN public.recordings.media_mime_type IS 'Validated MIME type of the uploaded audio/video media';
COMMENT ON COLUMN public.recordings.processing_attempts IS 'Number of lease-recovery / retry attempts recorded for this job';
COMMENT ON COLUMN public.recordings.max_processing_attempts IS 'Maximum processing attempts before transitioning to failed (MAX_RETRIES_EXCEEDED)';
COMMENT ON COLUMN public.recordings.failure_code IS 'Structured machine-readable failure code when status = failed';
COMMENT ON COLUMN public.recordings.analysis_version IS 'Canonical analysis schema/pipeline version committed for this recording';

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint
    WHERE conname = 'recordings_processing_attempts_check'
      AND conrelid = 'public.recordings'::regclass
  ) THEN
    ALTER TABLE public.recordings
      ADD CONSTRAINT recordings_processing_attempts_check
      CHECK (processing_attempts >= 0);
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint
    WHERE conname = 'recordings_max_processing_attempts_check'
      AND conrelid = 'public.recordings'::regclass
  ) THEN
    ALTER TABLE public.recordings
      ADD CONSTRAINT recordings_max_processing_attempts_check
      CHECK (max_processing_attempts >= 1);
  END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS idx_recordings_user_client_id
  ON public.recordings (user_id, client_recording_id)
  WHERE client_recording_id IS NOT NULL;

-- =====================================================
-- 2. Expand recordings status check constraint
-- =====================================================
ALTER TABLE public.recordings DROP CONSTRAINT IF EXISTS recordings_status_check;

ALTER TABLE public.recordings
  ADD CONSTRAINT recordings_status_check
  CHECK (status IN ('pending_upload', 'uploaded', 'processing', 'completed', 'failed'));

COMMENT ON COLUMN public.recordings.status IS 'Status: pending_upload (signed upload prepared), uploaded (queued for worker), processing (active), completed (done), failed (error)';

-- =====================================================
-- 3. Tighten public.recordings INSERT & UPDATE policies
-- =====================================================
DROP POLICY IF EXISTS "Users can insert their own recordings" ON public.recordings;
CREATE POLICY "Users can insert their own recordings"
  ON public.recordings FOR INSERT
  TO authenticated
  WITH CHECK (
    auth.uid() = user_id
    AND status IN ('uploaded', 'pending_upload')
    AND video_url LIKE (auth.uid()::text || '/%')
    AND strpos(video_url, '..') = 0
    AND strpos(video_url, E'\\') = 0
    AND strpos(lower(video_url), '%2e') = 0
    AND strpos(lower(video_url), '%5c') = 0
  );

-- Force server-managed columns to safe defaults on direct client inserts.
CREATE OR REPLACE FUNCTION public.enforce_recordings_authenticated_insert()
RETURNS TRIGGER
LANGUAGE plpgsql
SET search_path = public, pg_temp
AS $$
BEGIN
  IF current_user = 'authenticated'
     OR (
       current_setting('role', true) = 'authenticated'
       AND current_user NOT IN ('postgres', 'service_role', 'supabase_admin')
     ) THEN
    NEW.processing_worker_id := NULL;
    NEW.processing_started_at := NULL;
    NEW.processing_lease_until := NULL;
    NEW.source_deleted_at := NULL;
    NEW.result_url := NULL;
    NEW.analysis_version := NULL;
    NEW.failure_code := NULL;
    NEW.processing_attempts := 0;
    NEW.max_processing_attempts := 3;
    NEW.notified := false;
  END IF;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS enforce_recordings_authenticated_insert_trigger ON public.recordings;
CREATE TRIGGER enforce_recordings_authenticated_insert_trigger
  BEFORE INSERT ON public.recordings
  FOR EACH ROW
  EXECUTE FUNCTION public.enforce_recordings_authenticated_insert();

DROP POLICY IF EXISTS "Users can update their own recordings" ON public.recordings;
DROP POLICY IF EXISTS "Users can mark their recordings as notified" ON public.recordings;
CREATE POLICY "Users can update their own recordings"
  ON public.recordings FOR UPDATE
  TO authenticated
  USING (auth.uid() = user_id)
  WITH CHECK (auth.uid() = user_id);

-- Enforce column-level immutability for authenticated clients while allowing
-- service_role, postgres, and SECURITY DEFINER RPCs to update pipeline state.
CREATE OR REPLACE FUNCTION public.enforce_recordings_authenticated_update()
RETURNS TRIGGER
LANGUAGE plpgsql
SET search_path = public, pg_temp
AS $$
BEGIN
  IF current_user = 'authenticated'
     OR (
       current_setting('role', true) = 'authenticated'
       AND current_user NOT IN ('postgres', 'service_role', 'supabase_admin')
     ) THEN
    IF NEW.id IS DISTINCT FROM OLD.id
       OR NEW.user_id IS DISTINCT FROM OLD.user_id
       OR NEW.video_url IS DISTINCT FROM OLD.video_url
       OR NEW.thumbnail_url IS DISTINCT FROM OLD.thumbnail_url
       OR NEW.duration_seconds IS DISTINCT FROM OLD.duration_seconds
       OR NEW.file_size_bytes IS DISTINCT FROM OLD.file_size_bytes
       OR NEW.status IS DISTINCT FROM OLD.status
       OR NEW.priority IS DISTINCT FROM OLD.priority
       OR NEW.result_url IS DISTINCT FROM OLD.result_url
       OR NEW.metadata IS DISTINCT FROM OLD.metadata
       OR NEW.processing_worker_id IS DISTINCT FROM OLD.processing_worker_id
       OR NEW.processing_started_at IS DISTINCT FROM OLD.processing_started_at
       OR NEW.processing_lease_until IS DISTINCT FROM OLD.processing_lease_until
       OR NEW.source_deleted_at IS DISTINCT FROM OLD.source_deleted_at
       OR NEW.client_recording_id IS DISTINCT FROM OLD.client_recording_id
       OR NEW.media_mime_type IS DISTINCT FROM OLD.media_mime_type
       OR NEW.processing_attempts IS DISTINCT FROM OLD.processing_attempts
       OR NEW.max_processing_attempts IS DISTINCT FROM OLD.max_processing_attempts
       OR NEW.failure_code IS DISTINCT FROM OLD.failure_code
       OR NEW.analysis_version IS DISTINCT FROM OLD.analysis_version
       OR NEW.created_at IS DISTINCT FROM OLD.created_at THEN
      RAISE EXCEPTION 'Authenticated users may only update title, description, or notified on recordings'
        USING ERRCODE = '42501';
    END IF;
  END IF;

  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS enforce_recordings_authenticated_update_trigger ON public.recordings;
CREATE TRIGGER enforce_recordings_authenticated_update_trigger
  BEFORE UPDATE ON public.recordings
  FOR EACH ROW
  EXECUTE FUNCTION public.enforce_recordings_authenticated_update();

-- =====================================================
-- 4. Fix public.recordings_queue privacy exposure
-- =====================================================
DROP VIEW IF EXISTS public.recordings_queue;
CREATE VIEW public.recordings_queue
WITH (security_invoker = true) AS
SELECT
  r.id,
  r.user_id,
  r.title,
  r.status,
  r.priority,
  r.notified,
  r.processing_attempts,
  r.max_processing_attempts,
  r.failure_code,
  r.analysis_version,
  r.created_at,
  p.email AS user_email,
  p.full_name AS user_name,
  p.role AS user_role
FROM public.recordings r
JOIN public.profiles p ON r.user_id = p.id
ORDER BY
  CASE WHEN r.priority = 'high' THEN 0 ELSE 1 END ASC,
  r.created_at ASC;

REVOKE ALL ON TABLE public.recordings_queue FROM PUBLIC, anon, authenticated;
GRANT SELECT ON TABLE public.recordings_queue TO service_role;

COMMENT ON VIEW public.recordings_queue IS 'Service-role view of recordings processing queue ordered by priority (high before low) then created_at ASC';

-- =====================================================
-- 5. Restrict public.transcripts writes to service_role
-- =====================================================
DROP POLICY IF EXISTS "Service role can insert transcripts" ON public.transcripts;
DROP POLICY IF EXISTS "Users can insert transcripts for own recordings" ON public.transcripts;

REVOKE INSERT, UPDATE, DELETE ON TABLE public.transcripts FROM PUBLIC, anon, authenticated;
GRANT SELECT ON TABLE public.transcripts TO authenticated;
GRANT ALL ON TABLE public.transcripts TO service_role;

-- =====================================================
-- 6. Atomic worker completion RPC (service_role only)
-- =====================================================
CREATE OR REPLACE FUNCTION public.complete_recording_analysis(
  p_recording_id uuid,
  p_worker_id text,
  p_feedback jsonb,
  p_analysis_version text DEFAULT '3.0'
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
  v_locked_id uuid;
  v_strengths text[] := '{}'::text[];
  v_improvements text[] := '{}'::text[];
  v_version text := COALESCE(NULLIF(btrim(COALESCE(p_analysis_version, '')), ''), '3.0');
BEGIN
  IF p_recording_id IS NULL THEN
    RAISE EXCEPTION 'p_recording_id is required';
  END IF;
  IF NULLIF(btrim(COALESCE(p_worker_id, '')), '') IS NULL THEN
    RAISE EXCEPTION 'p_worker_id is required';
  END IF;
  IF p_feedback IS NULL OR jsonb_typeof(p_feedback) <> 'object' THEN
    RAISE EXCEPTION 'p_feedback must be a JSON object';
  END IF;

  -- Lock the recording row only if this worker still holds the processing lease.
  SELECT id
    INTO v_locked_id
    FROM public.recordings
   WHERE id = p_recording_id
     AND status = 'processing'
     AND processing_worker_id = p_worker_id
   FOR UPDATE;

  IF NOT FOUND THEN
    RETURN false;
  END IF;

  IF jsonb_typeof(p_feedback->'strengths') = 'array' THEN
    SELECT COALESCE(array_agg(value), '{}'::text[])
      INTO v_strengths
      FROM jsonb_array_elements_text(p_feedback->'strengths') AS value;
  END IF;

  IF jsonb_typeof(p_feedback->'improvements') = 'array' THEN
    SELECT COALESCE(array_agg(value), '{}'::text[])
      INTO v_improvements
      FROM jsonb_array_elements_text(p_feedback->'improvements') AS value;
  END IF;

  INSERT INTO public.feedback (
    recording_id,
    overall_score,
    clarity_score,
    pace_score,
    tone_score,
    confidence_score,
    energy_score,
    structure_score,
    advanced_metrics,
    filler_words_count,
    stutter_count,
    strengths,
    improvements,
    key_insights
  )
  VALUES (
    p_recording_id,
    NULLIF(p_feedback->>'overall_score', '')::integer,
    NULLIF(p_feedback->>'clarity_score', '')::integer,
    NULLIF(p_feedback->>'pace_score', '')::integer,
    NULLIF(p_feedback->>'tone_score', '')::integer,
    NULLIF(p_feedback->>'confidence_score', '')::integer,
    NULLIF(p_feedback->>'energy_score', '')::integer,
    NULLIF(p_feedback->>'structure_score', '')::integer,
    CASE WHEN jsonb_typeof(p_feedback->'advanced_metrics') = 'null' THEN NULL ELSE p_feedback->'advanced_metrics' END,
    COALESCE(NULLIF(p_feedback->>'filler_words_count', '')::integer, 0),
    COALESCE(NULLIF(p_feedback->>'stutter_count', '')::integer, 0),
    v_strengths,
    v_improvements,
    COALESCE(p_feedback->'key_insights', '{}'::jsonb)
  )
  ON CONFLICT (recording_id) DO UPDATE SET
    overall_score = EXCLUDED.overall_score,
    clarity_score = EXCLUDED.clarity_score,
    pace_score = EXCLUDED.pace_score,
    tone_score = EXCLUDED.tone_score,
    confidence_score = EXCLUDED.confidence_score,
    energy_score = EXCLUDED.energy_score,
    structure_score = EXCLUDED.structure_score,
    advanced_metrics = EXCLUDED.advanced_metrics,
    filler_words_count = EXCLUDED.filler_words_count,
    stutter_count = EXCLUDED.stutter_count,
    strengths = EXCLUDED.strengths,
    improvements = EXCLUDED.improvements,
    key_insights = EXCLUDED.key_insights;

  UPDATE public.recordings
     SET status = 'completed',
         processing_worker_id = NULL,
         processing_lease_until = NULL,
         failure_code = NULL,
         analysis_version = v_version,
         updated_at = now()
   WHERE id = p_recording_id
     AND status = 'processing'
     AND processing_worker_id = p_worker_id;

  RETURN FOUND;
END;
$$;

REVOKE ALL ON FUNCTION public.complete_recording_analysis(uuid, text, jsonb, text) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.complete_recording_analysis(uuid, text, jsonb, text) TO service_role;

-- =====================================================
-- 7. Align recordings storage bucket limits (guarded)
-- =====================================================
DO $$
BEGIN
  UPDATE storage.buckets
     SET file_size_limit = 52428800,
         allowed_mime_types = ARRAY[
           'video/mp4',
           'video/webm',
           'video/quicktime',
           'video/3gpp',
           'video/x-matroska',
           'audio/mp4',
           'audio/m4a',
           'audio/x-m4a',
           'audio/aac',
           'audio/wav',
           'audio/x-wav',
           'audio/wave',
           'audio/ogg',
           'audio/webm',
           'audio/3gpp'
         ]
   WHERE id = 'recordings';
EXCEPTION WHEN OTHERS THEN
  RAISE NOTICE 'Skipping storage.buckets recordings update: %', SQLERRM;
END $$;
