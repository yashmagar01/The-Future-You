-- Enforce 1:1 feedback row per recording to prevent duplicate rows on worker races/retries
-- Created: 2026-12-11

DO $$
BEGIN
  -- Keep the most recent feedback row if historical duplicates exist before adding unique index
  DELETE FROM public.feedback a
  USING public.feedback b
  WHERE a.recording_id = b.recording_id
    AND (
      a.created_at < b.created_at
      OR (a.created_at = b.created_at AND a.id < b.id)
    );
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS idx_feedback_unique_recording_id
  ON public.feedback (recording_id);
