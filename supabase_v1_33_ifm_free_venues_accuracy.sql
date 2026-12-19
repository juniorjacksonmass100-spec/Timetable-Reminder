-- ============================================================================
-- Timetable Reminder — v1.33 IFM Free Venues Accuracy Migration
-- Scope:
--   1. Creates public.ifm_venues allowlist (48 active IFM Main Campus study
--      spaces + 7 computer labs stored inactive by default) with RLS.
--      All off-campus halls (IAE / Utalii) are excluded automatically.
--   2. Adds nullable session_date (DATE) to public.timetables (and the IFM
--      lecture backup table if present) so one-off test/exam sessions match
--      an exact calendar date instead of colliding across weeks.
--   3. Backfills session_date for any already-loaded Test rows whose
--      course_name starts with "[Day DDth Mon]" (e.g. "[Sat 19th Dec] ...").
--   4. Bumps timetable_versions for active IFM Main Campus streams so apps
--      detect the new release fingerprint and refresh their cached snapshot.
-- Safe to re-run (idempotent; preserves manual is_active venue toggles).
-- ============================================================================

BEGIN;

-- 1. Strict IFM Main Campus venue allowlist
CREATE TABLE IF NOT EXISTS public.ifm_venues (
    code       TEXT PRIMARY KEY,
    category   TEXT NOT NULL CHECK (category IN ('ROOM', 'HALL', 'THEATRE', 'LAB')),
    is_active  BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.ifm_venues ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Public read ifm_venues" ON public.ifm_venues;
DROP POLICY IF EXISTS "Admin manage ifm_venues" ON public.ifm_venues;

CREATE POLICY "Public read ifm_venues"
    ON public.ifm_venues
    FOR SELECT
    USING (true);

CREATE POLICY "Admin manage ifm_venues"
    ON public.ifm_venues
    FOR ALL
    USING (EXISTS (SELECT 1 FROM public.profiles WHERE profiles.id = auth.uid() AND profiles.role = 'admin'))
    WITH CHECK (EXISTS (SELECT 1 FROM public.profiles WHERE profiles.id = auth.uid() AND profiles.role = 'admin'));

-- Seed 27 classrooms (active), 9 Maktaba halls (active), 12 theatres/F/H (active),
-- and 7 computer labs (inactive by default so locked labs are hidden).
INSERT INTO public.ifm_venues (code, category, is_active) VALUES
    -- Classrooms (27)
    ('110', 'ROOM', TRUE),
    ('111', 'ROOM', TRUE),
    ('112', 'ROOM', TRUE),
    ('113', 'ROOM', TRUE),
    ('115', 'ROOM', TRUE),
    ('116', 'ROOM', TRUE),
    ('117', 'ROOM', TRUE),
    ('119', 'ROOM', TRUE),
    ('120', 'ROOM', TRUE),
    ('210', 'ROOM', TRUE),
    ('211', 'ROOM', TRUE),
    ('212', 'ROOM', TRUE),
    ('213', 'ROOM', TRUE),
    ('214', 'ROOM', TRUE),
    ('215', 'ROOM', TRUE),
    ('216', 'ROOM', TRUE),
    ('217', 'ROOM', TRUE),
    ('219', 'ROOM', TRUE),
    ('220', 'ROOM', TRUE),
    ('336', 'ROOM', TRUE),
    ('337', 'ROOM', TRUE),
    ('338', 'ROOM', TRUE),
    ('341', 'ROOM', TRUE),
    ('342', 'ROOM', TRUE),
    ('343', 'ROOM', TRUE),
    ('345', 'ROOM', TRUE),
    ('346', 'ROOM', TRUE),
    -- Maktaba Halls (9)
    ('IFM_MK1', 'HALL', TRUE),
    ('IFM_MK2', 'HALL', TRUE),
    ('IFM_MK3', 'HALL', TRUE),
    ('IFM_MK4', 'HALL', TRUE),
    ('IFM_MK5', 'HALL', TRUE),
    ('IFM_MK6', 'HALL', TRUE),
    ('IFM_MK7', 'HALL', TRUE),
    ('IFM_MK8', 'HALL', TRUE),
    ('IFM_MK9', 'HALL', TRUE),
    -- Theatres & Function Hall (12)
    ('F/H', 'THEATRE', TRUE),
    ('TH_A', 'THEATRE', TRUE),
    ('TH_B', 'THEATRE', TRUE),
    ('TH_C', 'THEATRE', TRUE),
    ('TH_D', 'THEATRE', TRUE),
    ('TH_E', 'THEATRE', TRUE),
    ('TH_F', 'THEATRE', TRUE),
    ('TH_G', 'THEATRE', TRUE),
    ('TH_H', 'THEATRE', TRUE),
    ('TH_J', 'THEATRE', TRUE),
    ('TH_K', 'THEATRE', TRUE),
    ('TH_L', 'THEATRE', TRUE),
    -- Computer Labs (7 — inactive by default; toggle is_active = TRUE to show)
    ('LAB_1', 'LAB', FALSE),
    ('LAB_2', 'LAB', FALSE),
    ('LAB_3', 'LAB', FALSE),
    ('LAB_4', 'LAB', FALSE),
    ('LAB_5', 'LAB', FALSE),
    ('LAB_7', 'LAB', FALSE),
    ('LAB_8', 'LAB', FALSE)
ON CONFLICT (code) DO UPDATE SET
    category   = EXCLUDED.category,
    updated_at = NOW();

-- 2. Optional exact date column for one-off test/exam sessions (NULL = weekly)
ALTER TABLE public.timetables
    ADD COLUMN IF NOT EXISTS session_date DATE;

CREATE INDEX IF NOT EXISTS idx_timetables_session_date
    ON public.timetables (session_date)
    WHERE session_date IS NOT NULL;

DO $$
BEGIN
    IF to_regclass('public.timetables_ifm_lecture_backup') IS NOT NULL THEN
        EXECUTE 'ALTER TABLE public.timetables_ifm_lecture_backup ADD COLUMN IF NOT EXISTS session_date DATE';
    END IF;
END $$;

-- 3. Backfill session_date on existing Test rows tagged like "[Sat 19th Dec] ..."
UPDATE public.timetables t
SET session_date = TO_DATE(
        LPAD(m[1], 2, '0') || ' ' || INITCAP(m[2]) || ' ' ||
        EXTRACT(YEAR FROM COALESCE(t.updated_at, NOW()))::INT::TEXT,
        'DD Mon YYYY'
    ),
    updated_at = NOW()
FROM (
    SELECT
        id,
        regexp_match(
            course_name,
            '^\[[A-Za-z]{3}\s+([0-9]{1,2})(?:st|nd|rd|th)?\s+(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\]',
            'i'
        ) AS m
    FROM public.timetables
    WHERE session_date IS NULL
      AND LOWER(COALESCE(type, '')) = 'test'
) parsed
WHERE t.id = parsed.id
  AND parsed.m IS NOT NULL
  AND parsed.m[1]::INT BETWEEN 1 AND 31
  AND NOT (LOWER(parsed.m[2]) = 'feb' AND parsed.m[1]::INT > 29)
  AND NOT (LOWER(parsed.m[2]) IN ('apr', 'jun', 'sep', 'nov') AND parsed.m[1]::INT > 30);

-- 4. Bump active IFM Main Campus timetable_versions so apps refresh immediately
UPDATE public.timetable_versions
SET version    = version + 1,
    updated_at = NOW()
WHERE stream IN (
    SELECT stream
    FROM public.programs
    WHERE university = 'IFM'
      AND campus = 'Main Campus'
      AND is_active = TRUE
);

COMMIT;

-- Helpful examples for future updates:
-- Enable a computer lab:
--   UPDATE public.ifm_venues SET is_active = TRUE, updated_at = NOW() WHERE code = 'LAB_1';
-- Add a new room (e.g. LAB_6 or a new classroom):
--   INSERT INTO public.ifm_venues (code, category, is_active) VALUES ('LAB_6', 'LAB', FALSE)
--   ON CONFLICT (code) DO UPDATE SET category = EXCLUDED.category, is_active = EXCLUDED.is_active, updated_at = NOW();
