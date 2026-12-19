-- =============================================================================
-- Timetable Reminder Supabase Migration v1.39
-- Upgrades `public.study_notes` for Category -> Notebook -> Notes hierarchy,
-- tags, favourites, templates, cross-note links, and recently accessed tracking.
-- Safe to re-run multiple times (idempotent).
--
-- Privacy Note:
-- Personal Diary entries (`diary_entries`), user photos, and user attachments
-- remain STRICTLY device-local and are NOT synced to Supabase.
-- =============================================================================

BEGIN;

ALTER TABLE public.study_notes
    ADD COLUMN IF NOT EXISTS category_type TEXT NOT NULL DEFAULT 'ACADEMIC';

ALTER TABLE public.study_notes
    ADD COLUMN IF NOT EXISTS notebook_name TEXT NOT NULL DEFAULT '';

ALTER TABLE public.study_notes
    ADD COLUMN IF NOT EXISTS tags_csv TEXT NOT NULL DEFAULT '';

ALTER TABLE public.study_notes
    ADD COLUMN IF NOT EXISTS is_favorite BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE public.study_notes
    ADD COLUMN IF NOT EXISTS template_type TEXT NOT NULL DEFAULT 'BLANK';

ALTER TABLE public.study_notes
    ADD COLUMN IF NOT EXISTS linked_note_ids_csv TEXT NOT NULL DEFAULT '';

ALTER TABLE public.study_notes
    ADD COLUMN IF NOT EXISTS last_accessed_at_millis BIGINT NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_study_notes_user_notebook
    ON public.study_notes (user_id, is_deleted, category_type, notebook_name);

COMMIT;
