-- ============================================================================
-- Timetable Reminder — Post-Launch Legacy APK Discontinuation Script
-- ============================================================================
-- ⚠️ IMPORTANT: RUN THIS ONLY *AFTER* GOOGLE PLAY STORE v1.22 (versionCode 23)
-- IS APPROVED AND LIVE FOR EVERYONE ON GOOGLE PLAY STORE!
--
-- What this does once executed in Supabase SQL Editor:
--   1. Adds `is_legacy_notice` column to `public.timetables` (default FALSE).
--   2. Inserts weekday (Mon–Fri) "APK Discontinued — Download on Google Play
--      Store" replacement slots (`is_legacy_notice = TRUE`) for every stream.
--   3. Updates Row-Level Security on `public.timetables` so:
--        - Official Play Store apps (sending X-App-Version >= 23) see ONLY
--          real university timetables (`is_legacy_notice = FALSE`).
--        - Old sideloaded APKs (v1.21 / versionCode <= 22, which send NO
--          X-App-Version header) see ONLY the "APK Discontinued" notice rows.
--   4. Bumps `timetable_versions.version`, sets `min_app_version = 23`, and
--      routes all `update_url` & `app_releases` links to Google Play Store.
--      Every online old APK syncs, wipes its old cached lectures & alarms,
--      and shows the Google Play Store migration notice instead.
--   5. Broadcasts an URGENT Admin News announcement & phone notification.
-- ============================================================================

BEGIN;

-- 1. Tag real timetables vs legacy-APK discontinuation notices
ALTER TABLE public.timetables
    ADD COLUMN IF NOT EXISTS is_legacy_notice BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE public.timetables
SET is_legacy_notice = FALSE
WHERE is_legacy_notice IS DISTINCT FROM FALSE;

-- 2. Upsert Mon–Fri replacement notice rows for every active/user stream
INSERT INTO public.timetables (
    stream,
    group_name,
    day_of_week,
    start_time,
    end_time,
    type,
    course_code,
    course_name,
    room,
    lecturer,
    color_hex,
    is_legacy_notice
)
SELECT
    s.stream,
    'ALL',
    d.day_of_week,
    '08:00',
    '09:00',
    'Lecture',
    'UPDATE APP',
    'APK Discontinued — Download Timetable Reminder on Google Play Store',
    'Google Play Store',
    'Official Release Only',
    '#E17055',
    TRUE
FROM (
    SELECT DISTINCT stream FROM public.programs WHERE COALESCE(TRIM(stream), '') <> ''
    UNION
    SELECT DISTINCT stream FROM public.profiles WHERE COALESCE(TRIM(stream), '') <> ''
    UNION
    SELECT DISTINCT stream FROM public.timetable_versions WHERE COALESCE(TRIM(stream), '') <> ''
) AS s
CROSS JOIN (VALUES (1), (2), (3), (4), (5)) AS d(day_of_week)
ON CONFLICT (stream, group_name, day_of_week, start_time, end_time, course_code) DO UPDATE SET
    type             = EXCLUDED.type,
    course_name      = EXCLUDED.course_name,
    room             = EXCLUDED.room,
    lecturer         = EXCLUDED.lecturer,
    color_hex        = EXCLUDED.color_hex,
    is_legacy_notice = TRUE,
    updated_at       = NOW();

-- 3. Enforce version-gated RLS on public.timetables
--    - X-App-Version >= 23 (Play Store v1.22+) -> sees real timetables only
--    - Missing or < 23 (old APKs)              -> sees discontinuation notice only
DROP POLICY IF EXISTS "Public read timetables" ON public.timetables;
CREATE POLICY "Public read timetables" ON public.timetables
    FOR SELECT
    USING (
        CASE
            WHEN COALESCE(
                NULLIF(current_setting('request.headers', true)::jsonb ->> 'x-app-version', ''),
                '0'
            ) ~ '^[0-9]+$'
            AND (current_setting('request.headers', true)::jsonb ->> 'x-app-version')::INT >= 23
            THEN is_legacy_notice = FALSE
            ELSE is_legacy_notice = TRUE
        END
    );

DROP POLICY IF EXISTS "Admin manage timetables" ON public.timetables;
DROP POLICY IF EXISTS "Admin insert timetables" ON public.timetables;
DROP POLICY IF EXISTS "Admin update timetables" ON public.timetables;
DROP POLICY IF EXISTS "Admin delete timetables" ON public.timetables;

CREATE POLICY "Admin insert timetables" ON public.timetables
    FOR INSERT
    WITH CHECK (
        EXISTS (SELECT 1 FROM public.profiles WHERE profiles.id = auth.uid() AND profiles.role = 'admin')
    );

CREATE POLICY "Admin update timetables" ON public.timetables
    FOR UPDATE
    USING (
        is_legacy_notice = FALSE
        AND EXISTS (SELECT 1 FROM public.profiles WHERE profiles.id = auth.uid() AND profiles.role = 'admin')
    )
    WITH CHECK (
        is_legacy_notice = FALSE
        AND EXISTS (SELECT 1 FROM public.profiles WHERE profiles.id = auth.uid() AND profiles.role = 'admin')
    );

CREATE POLICY "Admin delete timetables" ON public.timetables
    FOR DELETE
    USING (
        is_legacy_notice = FALSE
        AND EXISTS (SELECT 1 FROM public.profiles WHERE profiles.id = auth.uid() AND profiles.role = 'admin')
    );

-- 4. Ensure every stream in timetable_versions exists, bump version so all old APKs auto-sync,
--    and lock min_app_version = 23 pointing strictly to Google Play Store
INSERT INTO public.timetable_versions (
    stream,
    version,
    change_summary,
    min_app_version,
    latest_app_version,
    update_url
)
SELECT
    s.stream,
    100,
    'Official Google Play Store release is now required.',
    23,
    23,
    'https://play.google.com/store/apps/details?id=com.juniormassawe.timetablereminder'
FROM (
    SELECT DISTINCT stream FROM public.programs WHERE COALESCE(TRIM(stream), '') <> ''
    UNION
    SELECT DISTINCT stream FROM public.profiles WHERE COALESCE(TRIM(stream), '') <> ''
) AS s
ON CONFLICT (stream) DO NOTHING;

UPDATE public.timetable_versions
SET version            = GREATEST(version, 100) + 1,
    min_app_version    = 23,
    latest_app_version = GREATEST(latest_app_version, 23),
    change_summary     = 'Official Google Play Store release is now required.',
    update_url         = 'https://play.google.com/store/apps/details?id=com.juniormassawe.timetablereminder',
    updated_at         = NOW();

-- 5. Clean any legacy APK URLs in app_releases
UPDATE public.app_releases
SET download_url = 'https://play.google.com/store/apps/details?id=com.juniormassawe.timetablereminder'
WHERE download_url IS DISTINCT FROM 'https://play.google.com/store/apps/details?id=com.juniormassawe.timetablereminder';

-- 6. Broadcast urgent notice to all students
INSERT INTO public.announcements (
    id,
    title,
    message,
    priority,
    target_university,
    target_stream,
    created_at_millis,
    expires_at_millis,
    is_active
)
VALUES (
    'legacy_apk_discontinued_playstore',
    'Update Required: Moved to Google Play Store 🚀',
    'Old APKs are discontinued and no longer receive timetables. Please update via Google Play Store. If you get an install error, uninstall the old app first and install fresh from Google Play—your account and streak remain safe!',
    'URGENT',
    'ALL',
    'ALL',
    (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT,
    ((EXTRACT(EPOCH FROM NOW()) + 30 * 86400) * 1000)::BIGINT,
    TRUE
)
ON CONFLICT (id) DO UPDATE SET
    title             = EXCLUDED.title,
    message           = EXCLUDED.message,
    priority          = EXCLUDED.priority,
    target_university = EXCLUDED.target_university,
    target_stream     = EXCLUDED.target_stream,
    created_at_millis = EXCLUDED.created_at_millis,
    expires_at_millis = EXCLUDED.expires_at_millis,
    is_active         = TRUE;

COMMIT;
