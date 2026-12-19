-- =============================================================================
-- Timetable Reminder — Phase 4: Achievements, XP & Account Deletion Cascade
-- Migration: supabase_v1_36_achievements_progress.sql
-- Safe to run multiple times (idempotent).
--
-- Privacy Note:
-- On-device Smart Companion Engine learning preferences and cooldowns remain
-- local to each device. Personal Diary entries also remain strictly device-only.
-- =============================================================================

BEGIN;

-- 1. Unlocked Milestone Badges & Progress per user
CREATE TABLE IF NOT EXISTS public.user_achievements (
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    badge_id TEXT NOT NULL,
    unlocked_at_millis BIGINT NOT NULL DEFAULT 0,
    progress_value INTEGER NOT NULL DEFAULT 0,
    updated_at_millis BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, badge_id)
);

CREATE INDEX IF NOT EXISTS idx_user_achievements_user
    ON public.user_achievements (user_id, updated_at_millis DESC);

ALTER TABLE public.user_achievements ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS user_achievements_owner_select ON public.user_achievements;
CREATE POLICY user_achievements_owner_select
    ON public.user_achievements
    FOR SELECT
    TO authenticated
    USING (auth.uid() = user_id);

DROP POLICY IF EXISTS user_achievements_owner_insert ON public.user_achievements;
CREATE POLICY user_achievements_owner_insert
    ON public.user_achievements
    FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS user_achievements_owner_update ON public.user_achievements;
CREATE POLICY user_achievements_owner_update
    ON public.user_achievements
    FOR UPDATE
    TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS user_achievements_owner_delete ON public.user_achievements;
CREATE POLICY user_achievements_owner_delete
    ON public.user_achievements
    FOR DELETE
    TO authenticated
    USING (auth.uid() = user_id);

-- 2. XP Events ledger per user (idempotent by source_key)
CREATE TABLE IF NOT EXISTS public.user_xp_events (
    id TEXT PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    source_type TEXT NOT NULL,
    source_key TEXT NOT NULL,
    xp_amount INTEGER NOT NULL,
    date_key TEXT NOT NULL,
    created_at_millis BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_user_xp_events_user_date
    ON public.user_xp_events (user_id, date_key DESC);

ALTER TABLE public.user_xp_events ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS user_xp_events_owner_select ON public.user_xp_events;
CREATE POLICY user_xp_events_owner_select
    ON public.user_xp_events
    FOR SELECT
    TO authenticated
    USING (auth.uid() = user_id);

DROP POLICY IF EXISTS user_xp_events_owner_insert ON public.user_xp_events;
CREATE POLICY user_xp_events_owner_insert
    ON public.user_xp_events
    FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS user_xp_events_owner_delete ON public.user_xp_events;
CREATE POLICY user_xp_events_owner_delete
    ON public.user_xp_events
    FOR DELETE
    TO authenticated
    USING (auth.uid() = user_id);

-- 3. Update account deletion RPC to cascade-remove all synced user tables
CREATE OR REPLACE FUNCTION public.delete_my_account()
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
DECLARE
    v_uid UUID := auth.uid();
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required to delete account.';
    END IF;

    DELETE FROM public.user_xp_events WHERE user_id = v_uid;
    DELETE FROM public.user_achievements WHERE user_id = v_uid;
    DELETE FROM public.habit_logs WHERE user_id = v_uid;
    DELETE FROM public.habit_items WHERE user_id = v_uid;
    DELETE FROM public.personal_goals WHERE user_id = v_uid;
    DELETE FROM public.study_notes WHERE user_id = v_uid;
    DELETE FROM public.user_routines WHERE user_id = v_uid;
    DELETE FROM public.lecture_checkins WHERE user_id = v_uid;
    DELETE FROM public.profiles WHERE id = v_uid;

    DELETE FROM auth.users WHERE id = v_uid;
END;
$$;

REVOKE ALL ON FUNCTION public.delete_my_account() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.delete_my_account() TO authenticated, service_role;

COMMIT;
