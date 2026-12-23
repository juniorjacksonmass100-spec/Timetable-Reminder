-- ============================================================================
-- Timetable Reminder — Restore Regular IFM Lectures After Holidays
-- Run this once after holidays finish to remove SUSPENDED placeholders,
-- restore backed-up IFM lectures from public.timetables_ifm_lecture_backup,
-- reset is_suspended = FALSE / official_tests_enabled = TRUE, and auto-sync
-- both older and newer IFM app versions.
-- Safe: aborts if backup table is missing or empty.
-- ============================================================================

BEGIN;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.tables
        WHERE table_schema = 'public' AND table_name = 'timetables_ifm_lecture_backup'
    ) OR NOT EXISTS (SELECT 1 FROM public.timetables_ifm_lecture_backup LIMIT 1) THEN
        RAISE EXCEPTION 'Backup table public.timetables_ifm_lecture_backup is missing or empty. Run supabase_restore_all_timetables.sql instead.';
    END IF;
END $$;

-- 1. Remove temporary IFM test/SUSPENDED placeholder rows
DELETE FROM public.timetables
WHERE stream IN (SELECT stream FROM public.programs WHERE university = 'IFM');

-- 2. Restore regular IFM lecture rows from backup
INSERT INTO public.timetables (
    stream, group_name, day_of_week, start_time, end_time, type,
    course_code, course_name, room, lecturer, color_hex, updated_at
)
SELECT
    stream, group_name, day_of_week, start_time, end_time, type,
    course_code, course_name, room, lecturer, color_hex, NOW()
FROM public.timetables_ifm_lecture_backup
ON CONFLICT (stream, group_name, day_of_week, start_time, end_time, course_code) DO UPDATE SET
    type = EXCLUDED.type,
    course_name = EXCLUDED.course_name,
    room = EXCLUDED.room,
    lecturer = EXCLUDED.lecturer,
    color_hex = EXCLUDED.color_hex,
    updated_at = NOW();

-- 3. Deactivate temporary IFM holiday/test announcements
UPDATE public.announcements
SET is_active = FALSE
WHERE id IN (
    'ifm_sem1_test_timetable_dec_2026',
    'ifm_holiday_break_dec_2026'
);

-- 4. Clear backup snapshot so next backup cycle starts fresh
DELETE FROM public.timetables_ifm_lecture_backup;

-- 5. Unsuspend IFM streams and bump timetable_versions so all versions restore automatically
INSERT INTO public.timetable_versions (
    stream, version, change_summary, min_app_version, latest_app_version, update_url,
    is_suspended, suspension_message, official_tests_enabled
)
SELECT
    p.stream,
    2,
    'IFM Regular Lecture Timetable Restored',
    COALESCE((SELECT MAX(min_app_version) FROM public.timetable_versions), 20),
    COALESCE((SELECT MAX(latest_app_version) FROM public.timetable_versions), 23),
    COALESCE((SELECT NULLIF(MAX(update_url), '') FROM public.timetable_versions), ''),
    FALSE,
    '',
    TRUE
FROM public.programs p
WHERE p.university = 'IFM'
ON CONFLICT (stream) DO UPDATE SET
    version = public.timetable_versions.version + 1,
    change_summary = 'IFM Regular Lecture Timetable Restored',
    is_suspended = FALSE,
    suspension_message = '',
    official_tests_enabled = TRUE,
    updated_at = NOW();

COMMIT;
