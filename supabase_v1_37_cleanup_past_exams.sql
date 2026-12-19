-- ============================================================================
-- Migration v1.37: Auto-Cleanup Past Exams & Harden Admin Timetable RLS
-- Run once in the Supabase SQL Editor.
-- ============================================================================

-- 0. Ensure required columns exist (safe/idempotent for older live databases).
ALTER TABLE public.timetables
    ADD COLUMN IF NOT EXISTS is_legacy_notice BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE public.timetables
    ADD COLUMN IF NOT EXISTS session_date DATE;
ALTER TABLE public.timetables
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();

-- 1. Harden Admin UPDATE / DELETE RLS policies so NULL is_legacy_notice
--    can never silently block admin edits or deletions.
DROP POLICY IF EXISTS "Admin update timetables" ON public.timetables;
DROP POLICY IF EXISTS "Admin delete timetables" ON public.timetables;

CREATE POLICY "Admin update timetables" ON public.timetables
    FOR UPDATE
    USING (
        COALESCE(is_legacy_notice, FALSE) = FALSE
        AND EXISTS (
            SELECT 1 FROM public.profiles
            WHERE profiles.id = auth.uid() AND profiles.role = 'admin'
        )
    )
    WITH CHECK (
        COALESCE(is_legacy_notice, FALSE) = FALSE
        AND EXISTS (
            SELECT 1 FROM public.profiles
            WHERE profiles.id = auth.uid() AND profiles.role = 'admin'
        )
    );

CREATE POLICY "Admin delete timetables" ON public.timetables
    FOR DELETE
    USING (
        COALESCE(is_legacy_notice, FALSE) = FALSE
        AND EXISTS (
            SELECT 1 FROM public.profiles
            WHERE profiles.id = auth.uid() AND profiles.role = 'admin'
        )
    );

-- 2. Normalize NULL is_legacy_notice values on existing rows to FALSE.
UPDATE public.timetables
SET is_legacy_notice = FALSE
WHERE is_legacy_notice IS NULL;

-- 3. Create reusable function to backfill bracketed exam dates, wipe past exams,
--    and bump timetable_versions for affected streams so all apps sync automatically.
CREATE OR REPLACE FUNCTION public.cleanup_past_exams()
RETURNS INTEGER
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_today DATE := (NOW() AT TIME ZONE 'Africa/Dar_es_Salaam')::DATE;
    v_deleted_count INTEGER := 0;
    v_affected_streams TEXT[];
BEGIN
    -- Backfill session_date on dated Test/Exam rows such as "[Sat 12th Dec] ..."
    -- when session_date is currently NULL.
    WITH parsed AS (
        SELECT
            id,
            substring(course_name FROM '\[[A-Za-z]{3,9}\s+([0-9]{1,2})(?:st|nd|rd|th)?\s+([A-Za-z]{3,9})\]') AS day_txt,
            substring(course_name FROM '\[[A-Za-z]{3,9}\s+[0-9]{1,2}(?:st|nd|rd|th)?\s+([A-Za-z]{3,9})\]') AS mon_txt
        FROM public.timetables
        WHERE COALESCE(is_legacy_notice, FALSE) = FALSE
          AND LOWER(type) IN ('test', 'exam', 'midterm')
          AND session_date IS NULL
          AND course_name ~ '\[[A-Za-z]{3,9}\s+[0-9]{1,2}(?:st|nd|rd|th)?\s+[A-Za-z]{3,9}\]'
    ),
    resolved AS (
        SELECT
            id,
            CASE
                WHEN month_num IS NULL OR day_num IS NULL THEN NULL
                -- Handle year boundary safely (Dec seen in Jan -> previous year; Jan seen in Dec -> next year)
                WHEN (month_num - EXTRACT(MONTH FROM v_today)::INT) > 6
                    THEN make_date(EXTRACT(YEAR FROM v_today)::INT - 1, month_num, LEAST(day_num, 28))
                WHEN (EXTRACT(MONTH FROM v_today)::INT - month_num) > 6
                    THEN make_date(EXTRACT(YEAR FROM v_today)::INT + 1, month_num, LEAST(day_num, 28))
                ELSE
                    (date_trunc('month', make_date(EXTRACT(YEAR FROM v_today)::INT, month_num, 1))
                     + ((LEAST(day_num, EXTRACT(DAY FROM (date_trunc('month', make_date(EXTRACT(YEAR FROM v_today)::INT, month_num, 1)) + INTERVAL '1 month - 1 day'))::INT) - 1) || ' days')::INTERVAL)::DATE
            END AS inferred_date
        FROM (
            SELECT
                id,
                NULLIF(regexp_replace(day_txt, '[^0-9]', '', 'g'), '')::INT AS day_num,
                CASE LOWER(LEFT(mon_txt, 3))
                    WHEN 'jan' THEN 1  WHEN 'feb' THEN 2  WHEN 'mar' THEN 3
                    WHEN 'apr' THEN 4  WHEN 'may' THEN 5  WHEN 'jun' THEN 6
                    WHEN 'jul' THEN 7  WHEN 'aug' THEN 8  WHEN 'sep' THEN 9
                    WHEN 'oct' THEN 10 WHEN 'nov' THEN 11 WHEN 'dec' THEN 12
                    ELSE NULL
                END AS month_num
            FROM parsed
        ) sub
    )
    UPDATE public.timetables t
    SET session_date = r.inferred_date,
        updated_at   = NOW()
    FROM resolved r
    WHERE t.id = r.id
      AND r.inferred_date IS NOT NULL;

    -- Delete past Test/Exam rows and collect impacted streams.
    WITH deleted AS (
        DELETE FROM public.timetables
        WHERE COALESCE(is_legacy_notice, FALSE) = FALSE
          AND LOWER(type) IN ('test', 'exam', 'midterm')
          AND session_date IS NOT NULL
          AND session_date < v_today
        RETURNING stream
    )
    SELECT
        COUNT(*)::INT,
        ARRAY_AGG(DISTINCT stream)
    INTO v_deleted_count, v_affected_streams
    FROM deleted;

    -- Bump versions for every affected stream so connected student devices refresh.
    IF v_deleted_count > 0 AND v_affected_streams IS NOT NULL THEN
        UPDATE public.timetable_versions tv
        SET version        = tv.version + 1,
            change_summary = 'Removed completed past tests & exams automatically',
            updated_at     = NOW()
        WHERE tv.stream = ANY(v_affected_streams);
    END IF;

    RETURN v_deleted_count;
END;
$$;

-- 4. Execute cleanup immediately right now.
SELECT public.cleanup_past_exams() AS deleted_past_exams_count;

-- 5. OPTIONAL: Automatic nightly cleanup via pg_cron (uncomment if pg_cron is enabled
--    in your Supabase project under Database -> Extensions -> pg_cron).
-- Runs daily at 00:05 EAT (21:05 UTC).
--
-- CREATE EXTENSION IF NOT EXISTS pg_cron;
-- SELECT cron.schedule(
--     'cleanup-past-exams-nightly',
--     '5 21 * * *',
--     $$SELECT public.cleanup_past_exams();$$
-- );
