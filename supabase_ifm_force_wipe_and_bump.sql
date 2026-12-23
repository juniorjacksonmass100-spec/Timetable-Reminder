-- ============================================================================
-- Timetable Reminder — Force Wipe IFM Cache & Bump IFM Sync Versions
-- Scope: STRICTLY IFM ONLY (all 13 non-IFM universities remain 100% untouched).
--
-- Why this clears cached IFM timetables cleanly:
--   1. Matches IFM case-insensitively on UPPER(TRIM(university)) so no stray
--      IFM programme variant is missed.
--   2. Preserves public.timetables_ifm_lecture_backup (only snapshots regular
--      lectures if the backup table is currently empty).
--   3. Deletes every live IFM row from public.timetables and writes one hidden
--      SUSPENDED notice row (day_of_week = 0) per IFM stream so both older and
--      newer APKs wipe cached classes instead of falling back to bundled JSON.
--   4. Sets is_suspended = TRUE, official_tests_enabled = FALSE, and bumps
--      timetable_versions.version on IFM streams ONLY so connected devices
--      auto-purge local Room schedules, official tests, alarms & venue cache.
-- ============================================================================

BEGIN;

ALTER TABLE public.timetable_versions
    ADD COLUMN IF NOT EXISTS is_suspended BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS suspension_message TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS official_tests_enabled BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE IF NOT EXISTS public.timetables_ifm_lecture_backup (
    LIKE public.timetables INCLUDING DEFAULTS INCLUDING IDENTITY
);

ALTER TABLE public.timetables_ifm_lecture_backup ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Admin manage IFM lecture backup" ON public.timetables_ifm_lecture_backup;
CREATE POLICY "Admin manage IFM lecture backup" ON public.timetables_ifm_lecture_backup FOR ALL
    USING (EXISTS (SELECT 1 FROM public.profiles WHERE profiles.id = auth.uid() AND profiles.role = 'admin'))
    WITH CHECK (EXISTS (SELECT 1 FROM public.profiles WHERE profiles.id = auth.uid() AND profiles.role = 'admin'));

-- 1. Preserve regular IFM lectures in backup ONLY if backup is currently empty
INSERT INTO public.timetables_ifm_lecture_backup (
    stream, group_name, day_of_week, start_time, end_time, type,
    course_code, course_name, room, lecturer, color_hex, updated_at
)
SELECT
    t.stream, t.group_name, t.day_of_week, t.start_time, t.end_time, t.type,
    t.course_code, t.course_name, t.room, t.lecturer, t.color_hex, t.updated_at
FROM public.timetables t
JOIN public.programs p ON p.stream = t.stream
WHERE UPPER(TRIM(p.university)) IN ('IFM', 'INSTITUTE OF FINANCE MANAGEMENT')
  AND LOWER(COALESCE(t.type, '')) NOT IN ('test', 'exam', 'midterm', 'notice')
  AND COALESCE(t.course_code, '') <> 'SUSPENDED'
  AND t.day_of_week BETWEEN 1 AND 7
  AND NOT EXISTS (SELECT 1 FROM public.timetables_ifm_lecture_backup LIMIT 1);

-- 2. Delete ALL live rows for IFM streams ONLY
DELETE FROM public.timetables
WHERE stream IN (
    SELECT p.stream
    FROM public.programs p
    WHERE UPPER(TRIM(p.university)) IN ('IFM', 'INSTITUTE OF FINANCE MANAGEMENT')
);

-- 3. Insert 1 hidden SUSPENDED sentinel row per IFM stream (day_of_week = 0)
INSERT INTO public.timetables (
    stream, group_name, day_of_week, start_time, end_time, type,
    course_code, course_name, room, lecturer, color_hex
)
SELECT
    p.stream,
    'ALL',
    0,
    '23:59',
    '23:59',
    'Notice',
    'SUSPENDED',
    'Holiday Break — Regular IFM lectures return after the holidays.',
    '',
    'IFM Administration',
    '#6C5CE7'
FROM public.programs p
WHERE UPPER(TRIM(p.university)) IN ('IFM', 'INSTITUTE OF FINANCE MANAGEMENT')
ON CONFLICT (stream, group_name, day_of_week, start_time, end_time, course_code) DO UPDATE SET
    course_name = EXCLUDED.course_name,
    lecturer = EXCLUDED.lecturer,
    updated_at = NOW();

-- 4. Force-mark IFM streams suspended & bump version so every client purges its cache
INSERT INTO public.timetable_versions (
    stream, version, change_summary, min_app_version, latest_app_version, update_url,
    is_suspended, suspension_message, official_tests_enabled
)
SELECT
    p.stream,
    2,
    'IFM Timetable Cleared — Cache Purge',
    COALESCE((SELECT MAX(min_app_version) FROM public.timetable_versions), 20),
    COALESCE((SELECT MAX(latest_app_version) FROM public.timetable_versions), 24),
    COALESCE((SELECT NULLIF(MAX(update_url), '') FROM public.timetable_versions), 'https://play.google.com/store/apps/details?id=com.juniormassawe.timetablereminder'),
    TRUE,
    'Holiday Break — Your Semester I tests are complete and regular IFM lectures are safely backed up until classes resume.',
    FALSE
FROM public.programs p
WHERE UPPER(TRIM(p.university)) IN ('IFM', 'INSTITUTE OF FINANCE MANAGEMENT')
ON CONFLICT (stream) DO UPDATE SET
    version = public.timetable_versions.version + 1,
    change_summary = 'IFM Timetable Cleared — Cache Purge',
    is_suspended = TRUE,
    suspension_message = 'Holiday Break — Your Semester I tests are complete and regular IFM lectures are safely backed up until classes resume.',
    official_tests_enabled = FALSE,
    updated_at = NOW();

COMMIT;

-- 5. Post-run verification: confirms IFM = 0 active sessions while all other universities stay active
SELECT
    p.university,
    COUNT(DISTINCT p.stream) AS programmes,
    COUNT(t.id) FILTER (WHERE t.day_of_week BETWEEN 1 AND 7 AND COALESCE(t.course_code, '') <> 'SUSPENDED') AS active_sessions,
    COUNT(t.id) FILTER (WHERE t.course_code = 'SUSPENDED' AND t.day_of_week = 0) AS suspended_sentinels,
    COUNT(DISTINCT tv.stream) FILTER (WHERE tv.is_suspended) AS suspended_streams,
    MAX(tv.version) AS max_version
FROM public.programs p
LEFT JOIN public.timetables t ON t.stream = p.stream
LEFT JOIN public.timetable_versions tv ON tv.stream = p.stream
GROUP BY p.university
ORDER BY p.university;
