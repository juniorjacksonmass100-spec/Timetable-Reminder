-- =============================================================================
-- Timetable Reminder — Phase 2: Personal Library & Synced Academic Notes
-- Migration: supabase_v1_34_library_and_notes.sql
-- Safe to run multiple times (idempotent).
--
-- Copyright & Academic Integrity Note:
-- Only upload materials you own or have permission to share (e.g., original
-- notes, guides, sample exercises, or authorized past papers).
-- =============================================================================

BEGIN;

-- 1. Admin-curated study library catalog (metadata for PDFs stored in Storage)
CREATE TABLE IF NOT EXISTS public.library_documents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title TEXT NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    category TEXT NOT NULL DEFAULT 'NOTES' CHECK (category IN ('EXAM', 'ASSIGNMENT', 'NOTES', 'GUIDE', 'BOOK')),
    university TEXT NOT NULL DEFAULT 'ALL',
    campus TEXT NOT NULL DEFAULT 'ALL',
    course TEXT NOT NULL DEFAULT 'ALL',
    year_level INTEGER NOT NULL DEFAULT 0,
    course_code TEXT NOT NULL DEFAULT '',
    storage_path TEXT NOT NULL UNIQUE,
    file_size_bytes BIGINT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    uploaded_by UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_library_documents_active_uni
    ON public.library_documents (is_active, university, course, year_level);

ALTER TABLE public.library_documents ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS library_documents_select_active ON public.library_documents;
CREATE POLICY library_documents_select_active
    ON public.library_documents
    FOR SELECT
    TO anon, authenticated
    USING (
        is_active = TRUE
        OR EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    );

DROP POLICY IF EXISTS library_documents_admin_insert ON public.library_documents;
CREATE POLICY library_documents_admin_insert
    ON public.library_documents
    FOR INSERT
    TO authenticated
    WITH CHECK (
        EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    );

DROP POLICY IF EXISTS library_documents_admin_update ON public.library_documents;
CREATE POLICY library_documents_admin_update
    ON public.library_documents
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

DROP POLICY IF EXISTS library_documents_admin_delete ON public.library_documents;
CREATE POLICY library_documents_admin_delete
    ON public.library_documents
    FOR DELETE
    TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    );

-- 2. Private per-user synced academic notes (supports checklists & PDF links)
CREATE TABLE IF NOT EXISTS public.study_notes (
    id TEXT PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    title TEXT NOT NULL DEFAULT '',
    body TEXT NOT NULL DEFAULT '',
    checklist_json TEXT NOT NULL DEFAULT '[]',
    color_tag TEXT NOT NULL DEFAULT 'DEFAULT',
    course_code TEXT NOT NULL DEFAULT '',
    linked_doc_id TEXT NOT NULL DEFAULT '',
    is_pinned BOOLEAN NOT NULL DEFAULT FALSE,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at_millis BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_study_notes_user_updated
    ON public.study_notes (user_id, is_deleted, updated_at_millis DESC);

ALTER TABLE public.study_notes ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS study_notes_owner_select ON public.study_notes;
CREATE POLICY study_notes_owner_select
    ON public.study_notes
    FOR SELECT
    TO authenticated
    USING (auth.uid() = user_id);

DROP POLICY IF EXISTS study_notes_owner_insert ON public.study_notes;
CREATE POLICY study_notes_owner_insert
    ON public.study_notes
    FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS study_notes_owner_update ON public.study_notes;
CREATE POLICY study_notes_owner_update
    ON public.study_notes
    FOR UPDATE
    TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS study_notes_owner_delete ON public.study_notes;
CREATE POLICY study_notes_owner_delete
    ON public.study_notes
    FOR DELETE
    TO authenticated
    USING (auth.uid() = user_id);

-- 3. Supabase Storage bucket for admin-curated PDFs (max 50 MB per PDF)
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
    'library-pdfs',
    'library-pdfs',
    TRUE,
    52428800,
    ARRAY['application/pdf']
)
ON CONFLICT (id) DO UPDATE SET
    public = EXCLUDED.public,
    file_size_limit = EXCLUDED.file_size_limit,
    allowed_mime_types = EXCLUDED.allowed_mime_types;

DROP POLICY IF EXISTS library_pdfs_public_read ON storage.objects;
CREATE POLICY library_pdfs_public_read
    ON storage.objects
    FOR SELECT
    TO anon, authenticated
    USING (bucket_id = 'library-pdfs');

DROP POLICY IF EXISTS library_pdfs_admin_insert ON storage.objects;
CREATE POLICY library_pdfs_admin_insert
    ON storage.objects
    FOR INSERT
    TO authenticated
    WITH CHECK (
        bucket_id = 'library-pdfs'
        AND EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    );

DROP POLICY IF EXISTS library_pdfs_admin_update ON storage.objects;
CREATE POLICY library_pdfs_admin_update
    ON storage.objects
    FOR UPDATE
    TO authenticated
    USING (
        bucket_id = 'library-pdfs'
        AND EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    )
    WITH CHECK (
        bucket_id = 'library-pdfs'
        AND EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    );

DROP POLICY IF EXISTS library_pdfs_admin_delete ON storage.objects;
CREATE POLICY library_pdfs_admin_delete
    ON storage.objects
    FOR DELETE
    TO authenticated
    USING (
        bucket_id = 'library-pdfs'
        AND EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    );

-- 4. Update account deletion RPC to cascade-remove study_notes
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
    DELETE FROM public.study_notes WHERE user_id = v_uid;
    DELETE FROM public.user_routines WHERE user_id = v_uid;
    DELETE FROM public.lecture_checkins WHERE user_id = v_uid;
    DELETE FROM public.profiles WHERE id = v_uid;

    -- Remove Supabase Auth user record
    DELETE FROM auth.users WHERE id = v_uid;
END;
$$;

REVOKE ALL ON FUNCTION public.delete_my_account() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.delete_my_account() TO authenticated, service_role;

COMMIT;
