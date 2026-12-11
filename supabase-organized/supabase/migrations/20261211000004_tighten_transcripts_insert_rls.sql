-- Tighten public.transcripts INSERT RLS policy: service_role already bypasses RLS,
-- so remove the permissive WITH CHECK (true) policy that allowed arbitrary client inserts.
-- Created: 2026-12-11

DROP POLICY IF EXISTS "Service role can insert transcripts" ON public.transcripts;

DROP POLICY IF EXISTS "Users can insert transcripts for own recordings" ON public.transcripts;
CREATE POLICY "Users can insert transcripts for own recordings"
  ON public.transcripts FOR INSERT
  TO authenticated
  WITH CHECK (
    EXISTS (
      SELECT 1 FROM public.recordings
      WHERE recordings.id = transcripts.recording_id
      AND recordings.user_id = auth.uid()
    )
  );
