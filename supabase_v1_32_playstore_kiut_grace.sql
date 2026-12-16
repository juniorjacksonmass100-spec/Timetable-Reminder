-- ============================================================================
-- Timetable Reminder v1.23 (versionCode = 24)
-- Play Store Package Migration, KIUT BCS 2.1 & 60-Day Grace Period Tracker
-- Run in your Supabase SQL Editor. Safe & idempotent on any live database.
--
-- What this applies:
--   1. Adds/updates KIUT (Main Campus) BCS 2.1 (Bachelor of Computer Science,
--      Year 2 Semester I) with all 12 verified weekly sessions (Mo–Fr).
--      Leaves KIUT BIT 1.1 and all other university streams untouched.
--   2. Adds server-authoritative `grace_ends_at_millis` and `plan_tier` on
--      `public.profiles` (60-day grace period from signup) plus insert/update
--      triggers so clients cannot extend their own grace window or tier.
--   3. Adds `billing_enabled` (default FALSE) to `public.timetable_versions`
--      so the 60-day tracker runs now while billing remains off until Google
--      Play Console products are configured in a later release.
--   4. Routes all `timetable_versions.update_url` and `app_releases.download_url`
--      links to `com.juniormassawe.timetablereminder` and publishes v1.23 (24).
-- ============================================================================

BEGIN;

-- 1. Upsert KIUT BCS 2.1 programme
INSERT INTO public.programs (
    stream, university, campus, course, course_name,
    year_level, stream_label, available_groups, is_active
)
VALUES (
    'BCS 2.1', 'KIUT', 'Main Campus', 'BCS', 'Bachelor of Computer Science',
    2, 'BCS 2.1', ARRAY['ALL']::TEXT[], TRUE
)
ON CONFLICT (stream) DO UPDATE SET
    university       = EXCLUDED.university,
    campus           = EXCLUDED.campus,
    course           = EXCLUDED.course,
    course_name      = EXCLUDED.course_name,
    year_level       = EXCLUDED.year_level,
    stream_label     = EXCLUDED.stream_label,
    available_groups = EXCLUDED.available_groups,
    is_active        = TRUE,
    updated_at       = NOW();

-- 2. Replace timetable rows ONLY for KIUT BCS 2.1 (12 verified Semester I sessions)
DELETE FROM public.timetables WHERE stream = 'BCS 2.1';

INSERT INTO public.timetables (
    stream, group_name, day_of_week, start_time, end_time,
    type, course_code, course_name, room, lecturer, color_hex
)
VALUES
    -- Monday (1)
    ('BCS 2.1', 'ALL', 1, '13:15', '16:15', 'Practical Lab', 'CS 2104', 'Computer Hardware', 'CL 2', 'Mr. Seth', '#00B894'),
    ('BCS 2.1', 'ALL', 1, '17:30', '18:30', 'Tutorial',      'CS 2102', 'Software Engineering', 'H08', 'Mr. Benard', '#00CEC9'),
    -- Tuesday (2)
    ('BCS 2.1', 'ALL', 2, '15:15', '18:30', 'Practical Lab', 'CS 2101', 'Object Oriented Programming C++', 'CL 4', 'Mr. Araka', '#0984E3'),
    -- Wednesday (3)
    ('BCS 2.1', 'ALL', 3, '08:00', '10:00', 'Lecture',       'CS 2102', 'Software Engineering', 'H08', 'Mr. Benard', '#00CEC9'),
    ('BCS 2.1', 'ALL', 3, '14:15', '16:15', 'Lecture',       'IT 2103', 'Introduction to Scripting Concepts', 'H08', 'Mr. Araka', '#2563EB'),
    ('BCS 2.1', 'ALL', 3, '16:15', '18:30', 'Lecture',       'IT 2101', 'Database Planning, Design and Management', 'H08', 'Mr. Adum', '#64748B'),
    -- Thursday (4)
    ('BCS 2.1', 'ALL', 4, '08:00', '10:00', 'Lecture',       'CS 2103', 'Introduction to Linux/Unix Systems', 'H08', 'Dr. Titus', '#65A30D'),
    ('BCS 2.1', 'ALL', 4, '10:15', '12:15', 'Practical Lab', 'IT 2101', 'Database Planning, Design and Management', 'CL 4', 'Mr. Adum', '#64748B'),
    ('BCS 2.1', 'ALL', 4, '13:15', '16:15', 'Practical Lab', 'IT 2103', 'Introduction to Scripting Concepts', 'CL 5', 'Mr. Araka', '#2563EB'),
    -- Friday (5)
    ('BCS 2.1', 'ALL', 5, '10:15', '12:15', 'Lecture',       'CS 2104', 'Computer Hardware', 'H08', 'Mr. Seth', '#00B894'),
    ('BCS 2.1', 'ALL', 5, '13:15', '15:15', 'Lecture',       'CS 2101', 'Object Oriented Programming C++', 'H08', 'Mr. Araka', '#0984E3'),
    ('BCS 2.1', 'ALL', 5, '15:15', '18:30', 'Practical Lab', 'CS 2103', 'Introduction to Linux/Unix Systems', 'CL 6', 'Dr. Titus', '#65A30D');

-- 3. Server-authoritative 60-day grace period columns on public.profiles
ALTER TABLE public.profiles
    ADD COLUMN IF NOT EXISTS grace_ends_at_millis BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS plan_tier TEXT NOT NULL DEFAULT 'GRACE';

UPDATE public.profiles p
SET grace_ends_at_millis = (
    EXTRACT(EPOCH FROM (
        COALESCE(
            (SELECT u.created_at FROM auth.users u WHERE u.id = p.id),
            p.updated_at,
            NOW()
        ) + INTERVAL '60 days'
    ))::BIGINT * 1000
)
WHERE p.grace_ends_at_millis IS NULL OR p.grace_ends_at_millis <= 0;

CREATE OR REPLACE FUNCTION public.enforce_profile_grace_period()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
DECLARE
    v_role TEXT := COALESCE(current_setting('request.jwt.claim.role', TRUE), '');
    v_signup_at TIMESTAMPTZ;
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.grace_ends_at_millis IS NULL OR NEW.grace_ends_at_millis <= 0 OR v_role NOT IN ('service_role', '') THEN
            SELECT u.created_at INTO v_signup_at FROM auth.users u WHERE u.id = NEW.id;
            NEW.grace_ends_at_millis := (EXTRACT(EPOCH FROM (COALESCE(v_signup_at, NEW.updated_at, NOW()) + INTERVAL '60 days'))::BIGINT * 1000);
        END IF;
        IF v_role NOT IN ('service_role', '') THEN
            NEW.plan_tier := 'GRACE';
        ELSE
            NEW.plan_tier := COALESCE(NULLIF(TRIM(NEW.plan_tier), ''), 'GRACE');
        END IF;
        RETURN NEW;
    END IF;

    IF v_role NOT IN ('service_role', '') THEN
        NEW.grace_ends_at_millis := OLD.grace_ends_at_millis;
        NEW.plan_tier := OLD.plan_tier;
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_enforce_profile_grace_period ON public.profiles;
CREATE TRIGGER trg_enforce_profile_grace_period
    BEFORE INSERT OR UPDATE ON public.profiles
    FOR EACH ROW
    EXECUTE FUNCTION public.enforce_profile_grace_period();

-- 4. Remote billing switch on public.timetable_versions (stays FALSE until Play Billing ships)
ALTER TABLE public.timetable_versions
    ADD COLUMN IF NOT EXISTS billing_enabled BOOLEAN NOT NULL DEFAULT FALSE;

-- 5. Upsert/bump timetable_versions for KIUT BCS 2.1
INSERT INTO public.timetable_versions (
    stream, version, change_summary, min_app_version, latest_app_version, update_url, billing_enabled
)
VALUES (
    'BCS 2.1',
    1,
    'Added KIUT BCS 2.1 Semester I timetable (12 weekly sessions)',
    COALESCE((SELECT MAX(min_app_version) FROM public.timetable_versions), 20),
    GREATEST(COALESCE((SELECT MAX(latest_app_version) FROM public.timetable_versions), 24), 24),
    'https://play.google.com/store/apps/details?id=com.juniormassawe.timetablereminder',
    FALSE
)
ON CONFLICT (stream) DO UPDATE SET
    version            = public.timetable_versions.version + 1,
    change_summary     = EXCLUDED.change_summary,
    latest_app_version = GREATEST(public.timetable_versions.latest_app_version, 24),
    update_url         = EXCLUDED.update_url,
    updated_at         = NOW();

-- 6. Point every stream's update URL to the new Google Play package ID
UPDATE public.timetable_versions
SET update_url         = 'https://play.google.com/store/apps/details?id=com.juniormassawe.timetablereminder',
    latest_app_version = GREATEST(latest_app_version, 24),
    updated_at         = NOW();

UPDATE public.app_releases
SET download_url = 'https://play.google.com/store/apps/details?id=com.juniormassawe.timetablereminder'
WHERE download_url LIKE '%com.aistudio.studysync.kpmxra%' OR download_url = '';

-- 7. Publish v1.23 (versionCode 24) release note
INSERT INTO public.app_releases (
    version_code, version_name, title, changes_summary, released_at, download_url
)
VALUES (
    24,
    '1.23',
    'KIUT BCS 2.1, Play Store Release & Visual Upgrade',
    'Added KIUT Bachelor of Computer Science Year 2 (BCS 2.1) Semester I timetable, updated the app package ID and invite sharing links for Google Play, fixed profile display name editing overlap, removed the unused offline import button, labeled IFM Free Venues clearly, added a 60-day early-access grace period tracker, and sharpened icons, typography, and card styling.',
    '15 Dec 2026',
    'https://play.google.com/store/apps/details?id=com.juniormassawe.timetablereminder'
)
ON CONFLICT (version_code) DO UPDATE SET
    version_name    = EXCLUDED.version_name,
    title           = EXCLUDED.title,
    changes_summary = EXCLUDED.changes_summary,
    released_at     = EXCLUDED.released_at,
    download_url    = EXCLUDED.download_url;

COMMIT;
