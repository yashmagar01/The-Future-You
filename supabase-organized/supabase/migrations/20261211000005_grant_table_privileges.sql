-- Restore missing table-level DML privileges for service_role and authenticated roles.
-- Live schema inspection showed newer tables inherited only REFERENCES/TRIGGER/TRUNCATE/MAINTAIN
-- from default privileges, causing PostgreSQL 42501 permission denied errors on PostgREST calls.
-- Created: 2026-12-11

-- Server-side backend (service_role) access across all application tables
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE
  public.companion_messages,
  public.events_analytics,
  public.feedback,
  public.habit_logs,
  public.habits,
  public.play_scores,
  public.profiles,
  public.progress,
  public.promotions,
  public.prompts,
  public.recordings,
  public.reflections_memories,
  public.transcripts,
  public.waitlist_entries,
  public.worker_runs
TO service_role;

GRANT SELECT ON TABLE
  public.recordings_queue,
  public.cron_job_status
TO service_role;

-- Authenticated client access (strictly enforced by per-table RLS policies)
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE
  public.companion_messages,
  public.habit_logs,
  public.habits,
  public.play_scores,
  public.promotions,
  public.prompts,
  public.reflections_memories,
  public.transcripts,
  public.waitlist_entries
TO authenticated;

GRANT SELECT, INSERT ON TABLE public.events_analytics TO authenticated;

-- Public waitlist signup and prompt reads for unauthenticated visitors (gated by RLS)
GRANT INSERT ON TABLE public.waitlist_entries TO anon;
GRANT SELECT ON TABLE public.prompts TO anon;

-- Keep internal worker_runs telemetry private to service_role only
REVOKE ALL ON TABLE public.worker_runs FROM anon, authenticated;
ALTER TABLE public.worker_runs ENABLE ROW LEVEL SECURITY;
