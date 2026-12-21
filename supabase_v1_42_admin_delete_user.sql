-- Timetable Reminder — v1.42 Migration: Admin Delete User RPC
-- Run this once in the Supabase SQL Editor to enable server-verified student deletion
-- from the Admin Console's Users & Duplicates tabs.
--
-- Security guarantees:
--   1. SECURITY DEFINER with fixed search_path = public, auth.
--   2. Requires caller to be authenticated AND have public.profiles.role = 'admin'.
--   3. Blocks an admin from deleting their own account or another admin account.
--   4. Hard-deletes from auth.users so existing ON DELETE CASCADE foreign keys wipe
--      all student-owned cloud rows (profiles, timetables, reminders, routines,
--      assignments, notes, goals, habits, achievements, progress, review outreach,
--      and library submissions), while ON DELETE SET NULL keeps shared library docs
--      and audit history intact.
--   5. Reloads PostgREST schema cache immediately.

CREATE OR REPLACE FUNCTION public.admin_delete_user(
    target_user_id UUID
)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
DECLARE
    v_caller_id UUID := auth.uid();
    v_target_role TEXT;
BEGIN
    IF v_caller_id IS NULL OR NOT EXISTS (
        SELECT 1
        FROM public.profiles admin_check
        WHERE admin_check.id = v_caller_id
          AND LOWER(admin_check.role) = 'admin'
    ) THEN
        RAISE EXCEPTION 'Unauthorized: Administrator privileges required.'
            USING ERRCODE = '42501';
    END IF;

    IF target_user_id IS NULL THEN
        RAISE EXCEPTION 'Invalid target_user_id.'
            USING ERRCODE = '22023';
    END IF;

    IF target_user_id = v_caller_id THEN
        RAISE EXCEPTION 'Admins cannot delete their own account from the Admin Console.'
            USING ERRCODE = '42501';
    END IF;

    SELECT role INTO v_target_role
    FROM public.profiles
    WHERE id = target_user_id;

    IF LOWER(COALESCE(v_target_role, '')) = 'admin' THEN
        RAISE EXCEPTION 'Cannot delete another administrator account.'
            USING ERRCODE = '42501';
    END IF;

    IF NOT EXISTS (SELECT 1 FROM auth.users WHERE id = target_user_id) THEN
        RAISE EXCEPTION 'User account not found.'
            USING ERRCODE = 'P0002';
    END IF;

    DELETE FROM auth.users WHERE id = target_user_id;
END;
$$;

REVOKE ALL ON FUNCTION public.admin_delete_user(UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.admin_delete_user(UUID) TO authenticated;

-- Immediately refresh PostgREST schema cache so /rest/v1/rpc/admin_delete_user resolves
NOTIFY pgrst, 'reload schema';
