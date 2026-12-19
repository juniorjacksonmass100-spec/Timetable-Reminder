-- =============================================================================
-- Timetable Reminder — Hybrid Student Library Submissions & Admin Review Queue
-- Migration: supabase_v1_40_library_submissions.sql
-- Safe to run multiple times (idempotent).
--
-- Keeps private student PDFs offline on-device while allowing optional
-- contributions (max 10 MB PDF) to a private staging bucket for Admin review.
-- =============================================================================

BEGIN;

-- 1. Staging table for student-submitted PDFs awaiting Admin review
CREATE TABLE IF NOT EXISTS public.library_submissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    submitter_name TEXT NOT NULL DEFAULT '',
    title TEXT NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    category TEXT NOT NULL DEFAULT 'NOTES' CHECK (category IN ('EXAM', 'ASSIGNMENT', 'NOTES', 'GUIDE', 'BOOK')),
    university TEXT NOT NULL DEFAULT 'ALL',
    course TEXT NOT NULL DEFAULT 'ALL',
    year_level INTEGER NOT NULL DEFAULT 0,
    course_code TEXT NOT NULL DEFAULT '',
    storage_path TEXT NOT NULL UNIQUE,
    file_size_bytes BIGINT NOT NULL CHECK (file_size_bytes > 0 AND file_size_bytes <= 10485760),
    status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    admin_note TEXT NOT NULL DEFAULT '',
    copyright_confirmed BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    reviewed_at TIMESTAMPTZ,
    reviewed_by UUID REFERENCES auth.users(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_library_submissions_status_created
    ON public.library_submissions (status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_library_submissions_user_created
    ON public.library_submissions (user_id, created_at DESC);

ALTER TABLE public.library_submissions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS library_submissions_select_own_or_admin ON public.library_submissions;
CREATE POLICY library_submissions_select_own_or_admin
    ON public.library_submissions
    FOR SELECT
    TO authenticated
    USING (
        auth.uid() = user_id
        OR EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    );

DROP POLICY IF EXISTS library_submissions_insert_own ON public.library_submissions;
CREATE POLICY library_submissions_insert_own
    ON public.library_submissions
    FOR INSERT
    TO authenticated
    WITH CHECK (
        auth.uid() = user_id
        AND status = 'PENDING'
        AND copyright_confirmed = TRUE
        AND file_size_bytes > 0
        AND file_size_bytes <= 10485760
    );

DROP POLICY IF EXISTS library_submissions_admin_update ON public.library_submissions;
CREATE POLICY library_submissions_admin_update
    ON public.library_submissions
    FOR UPDATE
    TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    )
    WITH CHECK (
        EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    );

DROP POLICY IF EXISTS library_submissions_delete_own_pending_or_admin ON public.library_submissions;
CREATE POLICY library_submissions_delete_own_pending_or_admin
    ON public.library_submissions
    FOR DELETE
    TO authenticated
    USING (
        (auth.uid() = user_id AND status = 'PENDING')
        OR EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    );

-- 2. Private Supabase Storage staging bucket (max 10 MB, PDF only)
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
    'library-submissions',
    'library-submissions',
    FALSE,
    10485760,
    ARRAY['application/pdf']
)
ON CONFLICT (id) DO UPDATE SET
    public = EXCLUDED.public,
    file_size_limit = EXCLUDED.file_size_limit,
    allowed_mime_types = EXCLUDED.allowed_mime_types;

DROP POLICY IF EXISTS library_submissions_storage_insert_own ON storage.objects;
CREATE POLICY library_submissions_storage_insert_own
    ON storage.objects
    FOR INSERT
    TO authenticated
    WITH CHECK (
        bucket_id = 'library-submissions'
        AND (storage.foldername(name))[1] = auth.uid()::text
    );

DROP POLICY IF EXISTS library_submissions_storage_select_own_or_admin ON storage.objects;
CREATE POLICY library_submissions_storage_select_own_or_admin
    ON storage.objects
    FOR SELECT
    TO authenticated
    USING (
        bucket_id = 'library-submissions'
        AND (
            (storage.foldername(name))[1] = auth.uid()::text
            OR EXISTS (
                SELECT 1 FROM public.profiles p
                WHERE p.id = auth.uid() AND p.role = 'admin'
            )
        )
    );

DROP POLICY IF EXISTS library_submissions_storage_delete_own_or_admin ON storage.objects;
CREATE POLICY library_submissions_storage_delete_own_or_admin
    ON storage.objects
    FOR DELETE
    TO authenticated
    USING (
        bucket_id = 'library-submissions'
        AND (
            (storage.foldername(name))[1] = auth.uid()::text
            OR EXISTS (
                SELECT 1 FROM public.profiles p
                WHERE p.id = auth.uid() AND p.role = 'admin'
            )
        )
    );

-- 3. Keep delete_my_account() cascading cleanly through submissions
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

    DELETE FROM public.library_submissions WHERE user_id = v_uid;
    DELETE FROM public.study_notes WHERE user_id = v_uid;
    DELETE FROM public.user_routines WHERE user_id = v_uid;
    DELETE FROM public.lecture_checkins WHERE user_id = v_uid;
    DELETE FROM public.profiles WHERE id = v_uid;
    DELETE FROM auth.users WHERE id = v_uid;
END;
$$;

REVOKE ALL ON FUNCTION public.delete_my_account() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.delete_my_account() TO authenticated, service_role;

COMMIT;
