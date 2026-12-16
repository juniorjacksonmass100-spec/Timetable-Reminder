-- ============================================================================
-- Timetable Reminder v1.22 (versionCode = 23) — Google Play Compliance Migration
-- Run this in your Supabase SQL Editor. Safe & idempotent on any live database.
--
-- What this applies:
--   1. Adds self-service `public.delete_my_account()` RPC so any signed-in user
--      can permanently delete their auth user, profile, synced routines, and
--      check-ins directly from Settings > Delete Account & Data.
--   2. Routes `timetable_versions.update_url` strictly to the Google Play Store
--      listing (removing any sideload / .apk download URLs per Play Policy).
--   3. Publishes release note v1.22 (versionCode 23) into `public.app_releases`.
-- ============================================================================

BEGIN;

-- 1. Self-Service Account & Data Deletion RPC (Google Play Account Deletion Policy)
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
    DELETE FROM public.user_routines WHERE user_id = v_uid;
    DELETE FROM public.lecture_checkins WHERE user_id = v_uid;
    DELETE FROM public.profiles WHERE id = v_uid;

    -- Remove Supabase Auth user record
    DELETE FROM auth.users WHERE id = v_uid;
END;
$$;

REVOKE ALL ON FUNCTION public.delete_my_account() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.delete_my_account() TO authenticated, service_role;

-- 2. Route all update URLs strictly to Google Play Store listing & set clean summary
UPDATE public.timetable_versions
SET change_summary     = 'Update available',
    latest_app_version = GREATEST(latest_app_version, 23),
    update_url         = 'https://play.google.com/store/apps/details?id=com.juniormassawe.timetablereminder',
    updated_at         = NOW();

-- 3. Upsert v1.22 (versionCode 23) release note
INSERT INTO public.app_releases (
    version_code,
    version_name,
    title,
    changes_summary,
    released_at,
    download_url
)
VALUES (
    23,
    '1.22',
    'Google Play Compliance, Account Deletion & Android Photo Picker',
    'Added in-app Account & Data Deletion in Settings, switched image selection to the zero-permission Android Photo Picker, routed app updates strictly through Google Play, added independent student companion disclaimers, and removed placeholder tiles.',
    '04 Dec 2026',
    'https://play.google.com/store/apps/details?id=com.juniormassawe.timetablereminder'
)
ON CONFLICT (version_code) DO UPDATE SET
    version_name    = EXCLUDED.version_name,
    title           = EXCLUDED.title,
    changes_summary = EXCLUDED.changes_summary,
    released_at     = EXCLUDED.released_at,
    download_url    = EXCLUDED.download_url;

COMMIT;
