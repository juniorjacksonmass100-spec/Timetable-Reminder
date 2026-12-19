-- =============================================================================
-- Timetable Reminder — Phase 3: Personal Goals & Habit Tracker
-- Migration: supabase_v1_35_goals_and_habits.sql
-- Safe to run multiple times (idempotent).
--
-- Privacy Note:
-- Personal Diary entries are intentionally NOT stored in Supabase.
-- They remain strictly device-only inside the app's local storage.
-- =============================================================================

BEGIN;

-- 1. Personal Goals (with milestones JSON, category, target & current progress)
CREATE TABLE IF NOT EXISTS public.personal_goals (
    id TEXT PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    category TEXT NOT NULL DEFAULT 'ACADEMIC', -- ACADEMIC, PERSONAL, FITNESS, SKILL, FINANCE
    target_value DOUBLE PRECISION NOT NULL DEFAULT 100,
    current_value DOUBLE PRECISION NOT NULL DEFAULT 0,
    unit_label TEXT NOT NULL DEFAULT '%',
    milestones_json TEXT NOT NULL DEFAULT '[]',
    deadline_millis BIGINT NOT NULL DEFAULT 0,
    is_completed BOOLEAN NOT NULL DEFAULT FALSE,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at_millis BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_personal_goals_user_updated
    ON public.personal_goals (user_id, is_deleted, updated_at_millis DESC);

ALTER TABLE public.personal_goals ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS personal_goals_owner_select ON public.personal_goals;
CREATE POLICY personal_goals_owner_select
    ON public.personal_goals
    FOR SELECT
    TO authenticated
    USING (auth.uid() = user_id);

DROP POLICY IF EXISTS personal_goals_owner_insert ON public.personal_goals;
CREATE POLICY personal_goals_owner_insert
    ON public.personal_goals
    FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS personal_goals_owner_update ON public.personal_goals;
CREATE POLICY personal_goals_owner_update
    ON public.personal_goals
    FOR UPDATE
    TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS personal_goals_owner_delete ON public.personal_goals;
CREATE POLICY personal_goals_owner_delete
    ON public.personal_goals
    FOR DELETE
    TO authenticated
    USING (auth.uid() = user_id);

-- 2. Habit Definitions (scheduled days + preferred time-of-day for smart learning)
CREATE TABLE IF NOT EXISTS public.habit_items (
    id TEXT PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    category TEXT NOT NULL DEFAULT 'STUDY', -- STUDY, HEALTH, MINDSET, ROUTINE, SOCIAL
    days_csv TEXT NOT NULL DEFAULT '1,2,3,4,5,6,7',
    preferred_time TEXT NOT NULL DEFAULT '07:00',
    target_per_week INTEGER NOT NULL DEFAULT 7,
    reminder_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    is_archived BOOLEAN NOT NULL DEFAULT FALSE,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at_millis BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_habit_items_user_updated
    ON public.habit_items (user_id, is_deleted, updated_at_millis DESC);

ALTER TABLE public.habit_items ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS habit_items_owner_select ON public.habit_items;
CREATE POLICY habit_items_owner_select
    ON public.habit_items
    FOR SELECT
    TO authenticated
    USING (auth.uid() = user_id);

DROP POLICY IF EXISTS habit_items_owner_insert ON public.habit_items;
CREATE POLICY habit_items_owner_insert
    ON public.habit_items
    FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS habit_items_owner_update ON public.habit_items;
CREATE POLICY habit_items_owner_update
    ON public.habit_items
    FOR UPDATE
    TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS habit_items_owner_delete ON public.habit_items;
CREATE POLICY habit_items_owner_delete
    ON public.habit_items
    FOR DELETE
    TO authenticated
    USING (auth.uid() = user_id);

-- 3. Habit Completion Logs (captures weekday & exact completion timestamp for Phase 4 Smart Engine)
CREATE TABLE IF NOT EXISTS public.habit_logs (
    id TEXT PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    habit_id TEXT NOT NULL,
    date_key TEXT NOT NULL, -- yyyy-MM-dd
    completed_at_millis BIGINT NOT NULL,
    day_of_week INTEGER NOT NULL, -- 1 = Monday .. 7 = Sunday
    hour_of_day INTEGER NOT NULL, -- 0..23
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at_millis BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_habit_logs_user_habit_date
    ON public.habit_logs (user_id, habit_id, date_key);

ALTER TABLE public.habit_logs ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS habit_logs_owner_select ON public.habit_logs;
CREATE POLICY habit_logs_owner_select
    ON public.habit_logs
    FOR SELECT
    TO authenticated
    USING (auth.uid() = user_id);

DROP POLICY IF EXISTS habit_logs_owner_insert ON public.habit_logs;
CREATE POLICY habit_logs_owner_insert
    ON public.habit_logs
    FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS habit_logs_owner_update ON public.habit_logs;
CREATE POLICY habit_logs_owner_update
    ON public.habit_logs
    FOR UPDATE
    TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS habit_logs_owner_delete ON public.habit_logs;
CREATE POLICY habit_logs_owner_delete
    ON public.habit_logs
    FOR DELETE
    TO authenticated
    USING (auth.uid() = user_id);

-- 4. Update account deletion RPC to cascade-remove goals, habits, and habit logs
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

    -- Explicitly remove user-owned cloud rows first
    DELETE FROM public.habit_logs WHERE user_id = v_uid;
    DELETE FROM public.habit_items WHERE user_id = v_uid;
    DELETE FROM public.personal_goals WHERE user_id = v_uid;
    DELETE FROM public.study_notes WHERE user_id = v_uid;
    DELETE FROM public.user_routines WHERE user_id = v_uid;
    DELETE FROM public.lecture_checkins WHERE user_id = v_uid;
    DELETE FROM public.profiles WHERE id = v_uid;

    -- Remove Supabase Auth user record
    DELETE FROM auth.users WHERE id = v_uid;
END;
$$;

REVOKE ALL ON FUNCTION public.delete_my_account() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.delete_my_account() TO authenticated, service_role;

COMMIT;
