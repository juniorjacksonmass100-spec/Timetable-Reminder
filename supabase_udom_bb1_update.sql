-- ============================================================================
-- UDOM BB1 Live Cloud Timetable Update (ALL Stream — No Tutorial Groups)
-- Bachelor of Science in Biotechnology / Biology (BB) — Year 1 Semester 1
-- College of Natural and Mathematical Sciences (CNMS)
-- Inserts/updates the 13 verified sessions from BB1 Teaching Timetable PDF
-- and bumps timetable_versions for 'BB1' so existing users auto-sync.
-- ============================================================================

BEGIN;

INSERT INTO public.programs (
    stream,
    university,
    campus,
    course,
    course_name,
    year_level,
    stream_label,
    available_groups,
    is_active
)
VALUES (
    'BB1',
    'UDOM',
    'College of Natural and Mathematical Sciences',
    'BB',
    'Bachelor of Science in Biotechnology / Biology (BB)',
    1,
    'Year 1',
    ARRAY['ALL']::TEXT[],
    TRUE
)
ON CONFLICT (stream) DO UPDATE SET
    university = EXCLUDED.university,
    campus = EXCLUDED.campus,
    course = EXCLUDED.course,
    course_name = EXCLUDED.course_name,
    year_level = EXCLUDED.year_level,
    stream_label = EXCLUDED.stream_label,
    available_groups = EXCLUDED.available_groups,
    is_active = TRUE,
    updated_at = NOW();

UPDATE public.profiles
SET group_name = 'ALL',
    updated_at = NOW()
WHERE stream = 'BB1'
  AND group_name <> 'ALL';

DELETE FROM public.timetables
WHERE stream = 'BB1';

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
    color_hex
)
VALUES
    ('BB1', 'ALL', 1, '09:30', '11:30', 'Lecture',  'BB 1102',        'Introductory Zoology',                  'CNMS_AB1_LR101',  '',                                       '#6C5CE7'),
    ('BB1', 'ALL', 1, '14:30', '17:30', 'Lecture',  'BB 1101',        'Introductory Cell Biology and Genetics','CNMS_AB1_LR103',  'Dr. Julius Misanga',                     '#00B894'),
    ('BB1', 'ALL', 2, '07:30', '10:30', 'Lecture',  'BB 1104',        'Introduction to Biotechnology',         'CHSS_AB3_LR104',  'Dr. Janeth Mbuma',                       '#E17055'),
    ('BB1', 'ALL', 2, '11:00', '12:00', 'Seminar',  'BB 1102',        'Introductory Zoology',                  'CNMS_AB1_LR102',  '',                                       '#6C5CE7'),
    ('BB1', 'ALL', 2, '13:30', '15:30', 'Lecture',  'IT 111',         'IT 111',                                'CIVE-AUDITORIUM', 'Mr. Abdurahaman Salama',                 '#0984E3'),
    ('BB1', 'ALL', 3, '11:30', '13:30', 'Tutorial', 'BB 1105/BI 115', 'Biochemistry',                          'CHSS_AB3_LR04',   'Dr. Jackson Katonge',                    '#F39C12'),
    ('BB1', 'ALL', 3, '14:30', '16:30', 'Tutorial', 'BB 1102',        'Introductory Zoology',                  'CNMS_AB1_LR103',  'Dr. Faith Mpondo',                       '#6C5CE7'),
    ('BB1', 'ALL', 3, '17:00', '20:00', 'Lecture',  'BB 1103',        'Introductory Botany',                   'CNMS_AB1_LR106',  'Dr. Mhuji Kilonzo',                      '#2ECC71'),
    ('BB1', 'ALL', 4, '09:30', '11:30', 'Lecture',  'BB 1102',        'Introductory Zoology',                  'CNMS_AB1_LR102',  'Dr. Faith Mpondo',                       '#6C5CE7'),
    ('BB1', 'ALL', 4, '14:00', '16:00', 'Lecture',  'BB 1105/BI 115', 'Biochemistry',                          'CHSS_AB2_LR103',  'Dr. Jackson Katonge',                    '#F39C12'),
    ('BB1', 'ALL', 4, '17:00', '20:00', 'Lecture',  'LG 102',         'Communication Skills',                  'CIVE-AUDITORIUM', 'Dr. Augustino Elia Kessy',               '#E84393'),
    ('BB1', 'ALL', 5, '07:30', '09:30', 'Tutorial', 'BB 1101',        'Introductory Cell Biology and Genetics','CHSS_AB2_LR04',   'Dr. Julius Misanga',                     '#00B894'),
    ('BB1', 'ALL', 5, '17:00', '20:00', 'Lecture',  'DS 102',         'Development Perspectives',              'CIVE-AUDITORIUM', 'Dr. Emiliana Assenga, Dr. Deborah Ngusa','#9B59B6');

INSERT INTO public.timetable_versions (stream, version, change_summary, min_app_version, latest_app_version, update_url)
VALUES (
    'BB1',
    1,
    'Added UDOM BB1 Year 1 Semester 1 timetable (13 sessions, ALL stream)',
    COALESCE((SELECT MAX(min_app_version) FROM public.timetable_versions), 20),
    COALESCE((SELECT MAX(latest_app_version) FROM public.timetable_versions), 23),
    COALESCE((SELECT NULLIF(MAX(update_url), '') FROM public.timetable_versions), 'https://play.google.com/store/apps/details?id=com.timetable.reminder')
)
ON CONFLICT (stream) DO UPDATE SET
    version = public.timetable_versions.version + 1,
    change_summary = 'Updated UDOM BB1 Year 1 Semester 1 timetable (13 sessions, ALL stream)',
    updated_at = NOW();

COMMIT;
