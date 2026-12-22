-- ============================================================================
-- Timetable Reminder — IFM-Only Exam Wipe & Holiday Break Mode
-- Scope: STRICTLY IFM streams only (all other 13 universities remain untouched).
--
-- Safety guarantees:
--   1. Preserves public.timetables_ifm_lecture_backup (ONLY backs up regular
--      lectures if the backup table is currently empty — never overwrites with
--      Test/Exam/SUSPENDED rows).
--   2. Wipes all current IFM exam/test rows from public.timetables so IFM
--      students see a clean Holiday Break slate.
--   3. Deactivates old IFM test/technical-issue banners and pushes an IFM-only
--      Holiday Break announcement.
--   4. Bumps timetable_versions for IFM streams only so connected apps sync.
--
-- To restore IFM regular lectures when the holidays end:
--   Run supabase_ifm_restore_lectures_from_backup.sql in the SQL Editor.
-- ============================================================================

BEGIN;

-- 1. Ensure IFM lecture backup table exists (strictly admin-only RLS)
CREATE TABLE IF NOT EXISTS public.timetables_ifm_lecture_backup (
    LIKE public.timetables INCLUDING DEFAULTS INCLUDING IDENTITY
);

ALTER TABLE public.timetables_ifm_lecture_backup ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Admin manage IFM lecture backup" ON public.timetables_ifm_lecture_backup;
CREATE POLICY "Admin manage IFM lecture backup" ON public.timetables_ifm_lecture_backup FOR ALL
    USING (EXISTS (SELECT 1 FROM public.profiles WHERE profiles.id = auth.uid() AND profiles.role = 'admin'))
    WITH CHECK (EXISTS (SELECT 1 FROM public.profiles WHERE profiles.id = auth.uid() AND profiles.role = 'admin'));

-- Snapshot regular IFM lectures ONLY if backup table is currently empty
INSERT INTO public.timetables_ifm_lecture_backup (
    stream, group_name, day_of_week, start_time, end_time, type,
    course_code, course_name, room, lecturer, color_hex, updated_at
)
SELECT
    t.stream, t.group_name, t.day_of_week, t.start_time, t.end_time, t.type,
    t.course_code, t.course_name, t.room, t.lecturer, t.color_hex, t.updated_at
FROM public.timetables t
JOIN public.programs p ON p.stream = t.stream
WHERE p.university = 'IFM'
  AND LOWER(COALESCE(t.type, '')) NOT IN ('test', 'exam', 'midterm')
  AND COALESCE(t.course_code, '') <> 'SUSPENDED'
  AND t.day_of_week BETWEEN 1 AND 7
  AND NOT EXISTS (SELECT 1 FROM public.timetables_ifm_lecture_backup LIMIT 1);

-- 2. Wipe current IFM rows from public.timetables (strictly IFM only!)
DELETE FROM public.timetables
WHERE stream IN (SELECT stream FROM public.programs WHERE university = 'IFM');

-- 3. Deactivate older IFM test/exam/technical notices
UPDATE public.announcements
SET is_active = FALSE
WHERE id IN (
    'ifm_exam_timetable_live_dec_2026',
    'ifm_technical_issue_notice_dec_2026',
    'ifm_sem1_test_timetable_dec_2026'
);

-- 4. Publish IFM-only Holiday Break banner
INSERT INTO public.announcements (
    id, title, message, priority, target_university, target_stream,
    created_at_millis, expires_at_millis, is_active
)
VALUES (
    'ifm_holiday_break_dec_2026',
    'Happy Holidays, IFM! 🎉',
    'Your Semester I test timetable has been cleared for the holiday break so your schedule stays calm and uncluttered.

• Your regular IFM lectures are safely backed up and will automatically return once classes resume.
• Enjoy the break, track your goals or GPA targets, and stay refreshed for the next session!',
    'NORMAL',
    'IFM',
    'ALL',
    (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT,
    (EXTRACT(EPOCH FROM TIMESTAMPTZ '2027-01-31 23:59:59+03:00') * 1000)::BIGINT,
    TRUE
)
ON CONFLICT (id) DO UPDATE SET
    title = EXCLUDED.title,
    message = EXCLUDED.message,
    priority = EXCLUDED.priority,
    target_university = EXCLUDED.target_university,
    target_stream = EXCLUDED.target_stream,
    created_at_millis = EXCLUDED.created_at_millis,
    expires_at_millis = EXCLUDED.expires_at_millis,
    is_active = TRUE;

-- 5. Bump timetable_versions for IFM streams only so Android & PWA clear cached exams
INSERT INTO public.timetable_versions (
    stream, version, change_summary, min_app_version, latest_app_version, update_url
)
SELECT
    p.stream,
    2,
    'IFM Exam Timetable Cleared — Holiday Break',
    COALESCE((SELECT MAX(min_app_version) FROM public.timetable_versions), 20),
    COALESCE((SELECT MAX(latest_app_version) FROM public.timetable_versions), 23),
    COALESCE((SELECT NULLIF(MAX(update_url), '') FROM public.timetable_versions), '')
FROM public.programs p
WHERE p.university = 'IFM'
ON CONFLICT (stream) DO UPDATE SET
    version = public.timetable_versions.version + 1,
    change_summary = 'IFM Exam Timetable Cleared — Holiday Break',
    updated_at = NOW();

COMMIT;

-- Sanity check output:
SELECT COUNT(*) AS remaining_ifm_live_rows
FROM public.timetables
WHERE stream IN (SELECT stream FROM public.programs WHERE university = 'IFM');

SELECT COUNT(*) AS backed_up_ifm_lecture_rows
FROM public.timetables_ifm_lecture_backup;
