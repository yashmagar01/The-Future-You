-- Reproducible Stage 3 schema, constraint, trigger, RLS, grant, and RPC inspection queries.
-- Usage (local):
--   docker exec -i supabase_db_lgfrnuzuyammbqxcqgyo psql -U postgres -d postgres -P pager=off < supabase-organized/tests/inspect_stage3_schema.sql

SELECT version() AS postgres_version;

-- 1. Applied migrations check
SELECT version, name
FROM supabase_migrations.schema_migrations
ORDER BY version;

-- 2. Stage 3 tables + RLS enabled flag
SELECT tablename, rowsecurity
FROM pg_tables
WHERE schemaname = 'public'
  AND tablename IN (
    'learn_progress',
    'play_level_progress',
    'play_user_state',
    'play_scores',
    'play_score_sessions',
    'server_reward_ledger'
  )
ORDER BY tablename;

-- 3. Primary keys, unique indexes, and CHECK / FK constraints
SELECT c.relname AS table_name, con.conname AS constraint_name, con.contype, pg_get_constraintdef(con.oid) AS definition
FROM pg_constraint con
JOIN pg_class c ON c.oid = con.conrelid
JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE n.nspname = 'public'
  AND c.relname IN (
    'learn_progress',
    'play_level_progress',
    'play_user_state',
    'play_scores',
    'play_score_sessions',
    'server_reward_ledger'
  )
ORDER BY c.relname, con.contype, con.conname;

-- 4. Triggers (updated_at automation)
SELECT event_object_table AS table_name, trigger_name, action_timing, event_manipulation
FROM information_schema.triggers
WHERE trigger_schema = 'public'
  AND event_object_table IN (
    'learn_progress',
    'play_level_progress',
    'play_user_state',
    'play_scores'
  )
ORDER BY event_object_table, trigger_name;

-- 5. RLS Policies
SELECT c.relname AS table_name, p.polname AS policy_name, p.polcmd,
       pg_get_expr(p.polqual, p.polrelid) AS using_expr,
       pg_get_expr(p.polwithcheck, p.polrelid) AS check_expr
FROM pg_policy p
JOIN pg_class c ON c.oid = p.polrelid
JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE n.nspname = 'public'
  AND c.relname IN (
    'learn_progress',
    'play_level_progress',
    'play_user_state',
    'play_scores',
    'play_score_sessions',
    'server_reward_ledger'
  )
ORDER BY c.relname, p.polname;

-- 6. Effective SQL table grants per role
SELECT table_name, grantee, string_agg(privilege_type, ',' ORDER BY privilege_type) AS privileges
FROM information_schema.role_table_grants
WHERE table_schema = 'public'
  AND table_name IN (
    'learn_progress',
    'play_level_progress',
    'play_user_state',
    'play_scores',
    'play_score_sessions',
    'server_reward_ledger'
  )
  AND grantee IN ('PUBLIC', 'anon', 'authenticated', 'service_role')
GROUP BY table_name, grantee
ORDER BY table_name, grantee;

-- 7. submit_play_score security configuration & execution grants
SELECT p.proname, p.prosecdef AS security_definer, p.proconfig AS function_config,
       pg_get_function_identity_arguments(p.oid) AS args
FROM pg_proc p
JOIN pg_namespace n ON n.oid = p.pronamespace
WHERE n.nspname = 'public' AND p.proname = 'submit_play_score';

SELECT r.rolname AS role_name,
       has_function_privilege(
         r.rolname,
         'public.submit_play_score(uuid,text,integer,integer,integer,integer,integer,numeric,numeric,text,text)',
         'EXECUTE'
       ) AS can_execute_rpc
FROM pg_roles r
WHERE r.rolname IN ('anon', 'authenticated', 'service_role')
ORDER BY r.rolname;
